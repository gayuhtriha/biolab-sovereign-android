package id.gayuh.biolab.network

import id.gayuh.biolab.data.ActiveCortexRoster
import id.gayuh.biolab.data.AiTextCleaner
import id.gayuh.biolab.data.ChatTurnUiModel
import id.gayuh.biolab.data.ChatVisualBlock
import id.gayuh.biolab.data.HardwareKeystoreVault
import id.gayuh.biolab.data.SemanticTone
import id.gayuh.biolab.data.WsGenericIncoming
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import kotlin.math.max
import kotlin.math.roundToInt

enum class WssConnectionState { DISCONNECTED, CONNECTING, READY }

interface BiolabLiveTurnListener {
    fun onRosterUpdated(roster: ActiveCortexRoster)
    fun onTurnAck(turnId: String, traceId: String, streamModel: String, routeLabel: String, ttfbMs: Long)
    fun onTokenDelta(turnId: String, cleanedFullTextSoFar: String, liveTokPerSec: Double)
    fun onTtsSentence(turnId: String, index: Int, sentence: String)
    fun onTurnDone(
        turnId: String,
        fullAnswer: String,
        ttsSummary: String,
        leadModel: String,
        routeLabel: String,
        promptTokens: Int,
        completionTokens: Int,
        tokPerSec: Double,
        latencyMs: Long,
        loggedContextEvent: String?
    )
    fun onVisualAndAudit(
        turnId: String,
        traceId: String,
        criticModel: String,
        councilBadge: String,
        verified: Boolean,
        correctedAnswer: String?,
        tone: SemanticTone,
        badge: String,
        visualBlock: ChatVisualBlock?,
        followUps: List<String>
    )
    fun onVaultSetupRequired(turnId: String, message: String)
    fun onInterrupted(turnId: String?)
    fun onError(turnId: String?, message: String)
}

class BiolabLiveSocketClient(
    private val httpClient: OkHttpClient,
    private val vault: HardwareKeystoreVault,
    private val scope: CoroutineScope,
    private val listener: BiolabLiveTurnListener
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private var webSocket: WebSocket? = null
    private var heartbeatJob: Job? = null
    private var reconnectJob: Job? = null
    private var wssWatchdogJob: Job? = null
    private var reconnectAttempts = 0

    private var activeTurnId: String = ""
    private var turnStartMs = 0L
    private var firstTokenReceived = false
    private var turnCompleted = false
    private var rawStreamAccumulator = StringBuilder()
    private var loggerLatchTriggered = false
    private var ttsSentencesEmittedForTurn = 0
    private var actualPromptPayloadChars = 0
    private var currentStreamModel = "gemini-2.5-flash"

    private val _connectionState = MutableStateFlow(WssConnectionState.DISCONNECTED)
    val connectionState: StateFlow<WssConnectionState> = _connectionState.asStateFlow()

    private val _rttMs = MutableStateFlow(0L)
    val rttMs: StateFlow<Long> = _rttMs.asStateFlow()

    private val _rttHistory = MutableStateFlow<List<Long>>(emptyList())
    val rttHistory: StateFlow<List<Long>> = _rttHistory.asStateFlow()

    fun connect() {
        if (!vault.hasAuthCredentials()) {
            _connectionState.value = WssConnectionState.DISCONNECTED
            return
        }
        if (_connectionState.value == WssConnectionState.CONNECTING ||
            _connectionState.value == WssConnectionState.READY
        ) return

        val wsUrl = vault.buildWebSocketUrl()
        if (wsUrl.isBlank()) return

        _connectionState.value = WssConnectionState.CONNECTING
        val reqBuilder = Request.Builder().url(wsUrl)
        if (vault.biolabSyncToken.isNotEmpty()) {
            reqBuilder.header("X-Biolab-Token", vault.biolabSyncToken)
        }

        webSocket = httpClient.newWebSocket(reqBuilder.build(), object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                reconnectAttempts = 0
                _connectionState.value = WssConnectionState.READY
                startHeartbeat()
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleIncomingFrame(text)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                _connectionState.value = WssConnectionState.DISCONNECTED
                stopHeartbeat()
                if (response?.code != 401 && response?.code != 403 && vault.hasAuthCredentials()) {
                    scheduleReconnect()
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                _connectionState.value = WssConnectionState.DISCONNECTED
                stopHeartbeat()
            }
        })
    }

    fun disconnect() {
        wssWatchdogJob?.cancel()
        reconnectJob?.cancel()
        stopHeartbeat()
        webSocket?.close(1000, "Client closing")
        webSocket = null
        _connectionState.value = WssConnectionState.DISCONNECTED
    }

    private fun startHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch(Dispatchers.IO) {
            while (isActive && _connectionState.value == WssConnectionState.READY) {
                val frame = buildJsonObject {
                    put("type", JsonPrimitive("PING"))
                    put("client_ts", JsonPrimitive(System.currentTimeMillis()))
                }
                webSocket?.send(frame.toString())
                delay(20_000L)
            }
        }
    }

    private fun stopHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = null
    }

    private fun scheduleReconnect() {
        reconnectJob?.cancel()
        reconnectJob = scope.launch(Dispatchers.IO) {
            val backoffMs = (2000L * (1 shl reconnectAttempts.coerceAtMost(4))).coerceAtMost(30_000L)
            reconnectAttempts++
            delay(backoffMs)
            connect()
        }
    }

    fun sendBargeIn() {
        wssWatchdogJob?.cancel()
        turnCompleted = true
        val ws = webSocket
        if (ws != null && _connectionState.value == WssConnectionState.READY) {
            val frame = buildJsonObject { put("type", JsonPrimitive("BARGE_IN")) }
            ws.send(frame.toString())
        }
    }

    fun syncDeviceContext(segment: String, sqliteDigestJson: JsonObject, androidSensorsJson: JsonObject) {
        val ws = webSocket ?: return
        if (_connectionState.value != WssConnectionState.READY) return
        val frame = buildJsonObject {
            put("type", JsonPrimitive("CONTEXT_SYNC"))
            put("segment", JsonPrimitive(segment))
            put("preferred_model", JsonPrimitive(vault.preferredModelId))
            put("unhinged", JsonPrimitive(vault.unhingedFreeAiMode))
            put("local_sqlite_digest", sqliteDigestJson)
            put("android_sensors", androidSensorsJson)
        }
        ws.send(frame.toString())
    }

    private fun buildNaturalStylePrompt(isVoice: Boolean, isUnhinged: Boolean, compactHealthNote: String?): String {
        val lengthRule = if (isVoice) {
            "Karena ini percakapan SUARA langsung, jawab dalam 2 sampai 4 kalimat mengalir yang ringkas, hangat, dan langsung ke inti (tanpa poin bernomor 1. 2. 3. dan tanpa tanda bintang **)."
        } else {
            "Jawab mengalir secara natural, tajam, dan proporsional—langsung ke kesimpulan tanpa pengantar bertele-tele."
        }
        val topicRule = if (isUnhinged) {
            "Kamu bebas mendiskusikan topik apa saja di luar maupun di dalam kesehatan selayaknya partner diskusi pribadi yang cerdas."
        } else {
            "Fokus bantu analisis kebugaran, pemulihan, dan keseharian secara praktis."
        }
        val dataRule = if (!compactHealthNote.isNullOrBlank()) {
            "Konteks kondisi fisik saat ini (gunakan HANYA bila relevan, JANGAN direkap ulang semuanya di akhir jawaban): $compactHealthNote."
        } else {
            "Jangan mengungkit angka kesehatan jika tidak ditanyakan."
        }
        return "$topicRule Sapa pengguna dengan 'kamu' (bukan 'Anda' dan jangan memperkenalkan diri sebagai 3-CORTEX). $lengthRule DILARANG KERAS menulis blok `logger {...}`, JSON, atau rekap data lengkap di akhir jawaban. $dataRule"
    }

    fun askQuestion(
        turnId: String,
        question: String,
        source: String,
        segment: String,
        historyTurns: List<ChatTurnUiModel>,
        compactHealthContextIfRelevant: String?
    ) {
        val chosenModel = vault.preferredModelId
        val chosenProvider = AiTextCleaner.providerOfModel(chosenModel)
        val localDirectKey = vault.getLocalProviderKey(chosenProvider)
            .ifEmpty { vault.getLocalProviderKey("gemini") }
            .ifEmpty { vault.getLocalProviderKey("openai") }
            .ifEmpty { vault.getLocalProviderKey("claude") }

        if (localDirectKey.isEmpty() && !vault.hasAuthCredentials()) {
            listener.onVaultSetupRequired(
                turnId = turnId,
                message = "Hubungkan token BioLab / HMAC Nexus (atau tempel salah satu API key di Setelan) untuk mulai mengobrol."
            )
            return
        }

        val isVoice = source == "voice"
        val isUnhinged = vault.unhingedFreeAiMode
        val styleDirective = buildNaturalStylePrompt(isVoice, isUnhinged, compactHealthContextIfRelevant)

        wssWatchdogJob?.cancel()
        activeTurnId = turnId
        turnStartMs = System.currentTimeMillis()
        firstTokenReceived = false
        turnCompleted = false
        rawStreamAccumulator.clear()
        loggerLatchTriggered = false
        ttsSentencesEmittedForTurn = 0
        currentStreamModel = chosenModel
        actualPromptPayloadChars = question.length + styleDirective.length +
            historyTurns.takeLast(6).sumOf { it.text.length }

        // FAST-LANE 1: Direct Provider API (<350 ms TTFB, exact usageMetadata tokens, zero backend logger JSON!)
        val directKeyForChosen = vault.getLocalProviderKey(chosenProvider)
        if (directKeyForChosen.isNotEmpty()) {
            scope.launch {
                val ok = callDirectProviderFastLane(
                    turnId = turnId,
                    provider = chosenProvider,
                    modelId = chosenModel,
                    apiKey = directKeyForChosen,
                    systemPrompt = styleDirective,
                    question = question,
                    historyTurns = historyTurns
                )
                if (!ok && vault.hasAuthCredentials()) {
                    askViaCloudRoutes(turnId, question, segment, historyTurns, styleDirective, isUnhinged, chosenModel)
                }
            }
            return
        }

        // FAST-LANE 2: Cloud Vault WSS with strict 4.0-second TTFB Watchdog
        val ws = webSocket
        if (ws != null && _connectionState.value == WssConnectionState.READY) {
            listener.onTurnAck(turnId, "wss_connecting", chosenModel, "3-Cortex WSS", 25L)
            val frame = buildJsonObject {
                put("type", JsonPrimitive("ASK"))
                put("turn_id", JsonPrimitive(turnId))
                put("text", JsonPrimitive(question))
                put("source", JsonPrimitive(source))
                put("segment", JsonPrimitive(segment))
                put("preferred_model", JsonPrimitive(chosenModel))
                put("model_id", JsonPrimitive(chosenModel))
                put("unhinged", JsonPrimitive(isUnhinged))
                put("free_conversation", JsonPrimitive(isUnhinged))
                put("suppress_logger", JsonPrimitive(true))
                put("deep_council", JsonPrimitive(!isVoice))
                put("extra_context", JsonPrimitive(styleDirective))
            }
            if (ws.send(frame.toString())) {
                wssWatchdogJob = scope.launch(Dispatchers.IO) {
                    delay(4_000L)
                    if (!firstTokenReceived && !turnCompleted && activeTurnId == turnId) {
                        disconnect()
                        connect()
                        askViaCloudRoutes(turnId, question, segment, historyTurns, styleDirective, isUnhinged, chosenModel)
                    }
                }
                return
            }
        }

        scope.launch {
            askViaCloudRoutes(turnId, question, segment, historyTurns, styleDirective, isUnhinged, chosenModel)
        }
    }

    private suspend fun callDirectProviderFastLane(
        turnId: String,
        provider: String,
        modelId: String,
        apiKey: String,
        systemPrompt: String,
        question: String,
        historyTurns: List<ChatTurnUiModel>
    ): Boolean = withContext(Dispatchers.IO) {
        val started = System.currentTimeMillis()
        listener.onTurnAck(turnId, "direct_$provider", modelId, "Direct Fast-Lane", 30L)

        runCatching {
            when (provider) {
                "gemini" -> {
                    val contentsArr = buildJsonArray {
                        historyTurns.filter { it.text.isNotBlank() && !it.requiresVaultSetup }.takeLast(6).forEach { h ->
                            add(buildJsonObject {
                                put("role", JsonPrimitive(if (h.isUser) "user" else "model"))
                                put("parts", buildJsonArray { add(buildJsonObject { put("text", JsonPrimitive(h.text)) }) })
                            })
                        }
                        add(buildJsonObject {
                            put("role", JsonPrimitive("user"))
                            put("parts", buildJsonArray { add(buildJsonObject { put("text", JsonPrimitive(question)) }) })
                        })
                    }
                    val body = buildJsonObject {
                        put("systemInstruction", buildJsonObject {
                            put("parts", buildJsonArray { add(buildJsonObject { put("text", JsonPrimitive(systemPrompt)) }) })
                        })
                        put("contents", contentsArr)
                        put("generationConfig", buildJsonObject {
                            put("temperature", JsonPrimitive(0.65))
                            put("maxOutputTokens", JsonPrimitive(700))
                        })
                    }.toString()

                    val req = Request.Builder()
                        .url("https://generativelanguage.googleapis.com/v1beta/models/$modelId:generateContent")
                        .header("x-goog-api-key", apiKey)
                        .post(body.toRequestBody(jsonMedia))
                        .build()

                    httpClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) return@use false
                        val root = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                        val rawAns = root["candidates"]?.jsonArray?.firstOrNull()?.jsonObject
                            ?.get("content")?.jsonObject?.get("parts")?.jsonArray?.firstOrNull()?.jsonObject
                            ?.get("text")?.jsonPrimitive?.content.orEmpty()
                        if (rawAns.isBlank()) return@use false

                        val usage = root["usageMetadata"]?.jsonObject
                        val pTok = usage?.get("promptTokenCount")?.jsonPrimitive?.intOrNull
                            ?: AiTextCleaner.estimateHonestTokens(systemPrompt + question)
                        val cTok = usage?.get("candidatesTokenCount")?.jsonPrimitive?.intOrNull
                            ?: AiTextCleaner.estimateHonestTokens(rawAns)

                        deliverCleanDirectAnswer(turnId, rawAns, modelId, "Direct Fast-Lane", pTok, cTok, started)
                        true
                    }
                }

                "openai" -> {
                    val msgs = buildJsonArray {
                        add(buildJsonObject {
                            put("role", JsonPrimitive("system"))
                            put("content", JsonPrimitive(systemPrompt))
                        })
                        historyTurns.filter { it.text.isNotBlank() && !it.requiresVaultSetup }.takeLast(6).forEach { h ->
                            add(buildJsonObject {
                                put("role", JsonPrimitive(if (h.isUser) "user" else "assistant"))
                                put("content", JsonPrimitive(h.text))
                            })
                        }
                        add(buildJsonObject {
                            put("role", JsonPrimitive("user"))
                            put("content", JsonPrimitive(question))
                        })
                    }
                    val body = buildJsonObject {
                        put("model", JsonPrimitive(modelId))
                        put("messages", msgs)
                        put("temperature", JsonPrimitive(0.65))
                        put("max_tokens", JsonPrimitive(700))
                    }.toString()

                    val req = Request.Builder()
                        .url("https://api.openai.com/v1/chat/completions")
                        .header("Authorization", "Bearer $apiKey")
                        .post(body.toRequestBody(jsonMedia))
                        .build()

                    httpClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) return@use false
                        val root = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                        val rawAns = root["choices"]?.jsonArray?.firstOrNull()?.jsonObject
                            ?.get("message")?.jsonObject?.get("content")?.jsonPrimitive?.content.orEmpty()
                        if (rawAns.isBlank()) return@use false

                        val usage = root["usage"]?.jsonObject
                        val pTok = usage?.get("prompt_tokens")?.jsonPrimitive?.intOrNull
                            ?: AiTextCleaner.estimateHonestTokens(systemPrompt + question)
                        val cTok = usage?.get("completion_tokens")?.jsonPrimitive?.intOrNull
                            ?: AiTextCleaner.estimateHonestTokens(rawAns)

                        deliverCleanDirectAnswer(turnId, rawAns, modelId, "Direct Fast-Lane", pTok, cTok, started)
                        true
                    }
                }

                "claude" -> {
                    val msgs = buildJsonArray {
                        historyTurns.filter { it.text.isNotBlank() && !it.requiresVaultSetup }.takeLast(6).forEach { h ->
                            add(buildJsonObject {
                                put("role", JsonPrimitive(if (h.isUser) "user" else "assistant"))
                                put("content", JsonPrimitive(h.text))
                            })
                        }
                        add(buildJsonObject {
                            put("role", JsonPrimitive("user"))
                            put("content", JsonPrimitive(question))
                        })
                    }
                    val body = buildJsonObject {
                        put("model", JsonPrimitive(modelId))
                        put("system", JsonPrimitive(systemPrompt))
                        put("max_tokens", JsonPrimitive(700))
                        put("messages", msgs)
                    }.toString()

                    val req = Request.Builder()
                        .url("https://api.anthropic.com/v1/messages")
                        .header("x-api-key", apiKey)
                        .header("anthropic-version", "2023-06-01")
                        .post(body.toRequestBody(jsonMedia))
                        .build()

                    httpClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) return@use false
                        val root = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                        val rawAns = root["content"]?.jsonArray?.firstOrNull()?.jsonObject
                            ?.get("text")?.jsonPrimitive?.content.orEmpty()
                        if (rawAns.isBlank()) return@use false

                        val usage = root["usage"]?.jsonObject
                        val pTok = usage?.get("input_tokens")?.jsonPrimitive?.intOrNull
                            ?: AiTextCleaner.estimateHonestTokens(systemPrompt + question)
                        val cTok = usage?.get("output_tokens")?.jsonPrimitive?.intOrNull
                            ?: AiTextCleaner.estimateHonestTokens(rawAns)

                        deliverCleanDirectAnswer(turnId, rawAns, modelId, "Direct Fast-Lane", pTok, cTok, started)
                        true
                    }
                }

                else -> false
            }
        }.getOrDefault(false)
    }

    private fun deliverCleanDirectAnswer(
        turnId: String,
        rawAnswer: String,
        modelId: String,
        routeLabel: String,
        promptTokens: Int,
        completionTokens: Int,
        startedMs: Long
    ) {
        turnCompleted = true
        firstTokenReceived = true
        val (cleanAns, loggedEvt) = AiTextCleaner.stripLoggerAndArtifacts(rawAnswer)
        val lat = max(90L, System.currentTimeMillis() - startedMs)
        val tps = ((completionTokens * 1000.0 / lat) * 10.0).roundToInt() / 10.0

        vault.recordAccurateTurnUsage(modelId, promptTokens, completionTokens)
        enqueueNaturalSentencesForTts(turnId, cleanAns)
        listener.onTurnDone(
            turnId = turnId,
            fullAnswer = cleanAns,
            ttsSummary = cleanAns,
            leadModel = modelId,
            routeLabel = routeLabel,
            promptTokens = promptTokens,
            completionTokens = completionTokens,
            tokPerSec = tps,
            latencyMs = lat,
            loggedContextEvent = loggedEvt
        )
    }

    private fun enqueueNaturalSentencesForTts(turnId: String, cleanAnswer: String) {
        val sentences = cleanAnswer
            .split(Regex("""(?<=[.!?])\s+|\n+"""))
            .map { AiTextCleaner.toNaturalSpokenIndonesian(it) }
            .filter { it.length >= 2 }
        sentences.forEachIndexed { idx, sent ->
            listener.onTtsSentence(turnId, idx, sent)
        }
    }

    private fun handleIncomingFrame(raw: String) {
        val msg = runCatching { json.decodeFromString<WsGenericIncoming>(raw) }.getOrNull() ?: return
        when (msg.type) {
            "SESSION_READY" -> {
                val c = msg.council
                if (c != null) {
                    val lead = c["lead"]?.jsonPrimitive?.content ?: vault.preferredModelId
                    val critic = c["critic"]?.jsonPrimitive?.content ?: "claude-sonnet-4-20250514"
                    val scout = c["scout"]?.jsonPrimitive?.content ?: "gemini-2.5-flash"
                    val safeLead = if (AiTextCleaner.isPhantomInvalidModel(lead)) vault.preferredModelId else lead
                    currentStreamModel = safeLead
                    listener.onRosterUpdated(ActiveCortexRoster(leadModel = safeLead, criticModel = critic, scoutModel = scout))
                }
            }

            "PONG" -> {
                val sentTs = msg.client_ts ?: return
                val rtt = (System.currentTimeMillis() - sentTs).coerceIn(1L, 4000L)
                _rttMs.value = rtt
                _rttHistory.value = (_rttHistory.value + rtt).takeLast(12)
            }

            "TURN_ACK" -> {
                val tId = msg.turn_id.orEmpty()
                if (tId != activeTurnId || turnCompleted) return
                firstTokenReceived = true
                wssWatchdogJob?.cancel()
                val ttfb = (System.currentTimeMillis() - turnStartMs).coerceAtLeast(18L)
                val model = msg.stream_model ?: msg.lead_model ?: currentStreamModel
                currentStreamModel = model
                listener.onTurnAck(tId, msg.trace_id ?: "wss_live", model, "3-Cortex WSS", ttfb)
            }

            "TOKEN_DELTA" -> {
                val tId = msg.turn_id.orEmpty()
                if (tId != activeTurnId || turnCompleted) return
                val delta = msg.delta ?: return
                if (!firstTokenReceived) {
                    firstTokenReceived = true
                    wssWatchdogJob?.cancel()
                }
                if (loggerLatchTriggered) return

                rawStreamAccumulator.append(delta)
                val accStr = rawStreamAccumulator.toString()
                if (AiTextCleaner.containsLoggerOrTelemetryJson(delta) ||
                    accStr.contains("logger {", ignoreCase = true) ||
                    accStr.contains("logger{", ignoreCase = true)
                ) {
                    loggerLatchTriggered = true
                }

                val (cleanSoFar, _) = AiTextCleaner.stripLoggerAndArtifacts(accStr)
                val elapsedSec = max(0.08, (System.currentTimeMillis() - turnStartMs) / 1000.0)
                val compTok = AiTextCleaner.estimateHonestTokens(cleanSoFar)
                val tokPerSec = ((compTok / elapsedSec) * 10.0).roundToInt() / 10.0
                listener.onTokenDelta(tId, cleanSoFar, tokPerSec)
            }

            "TTS_SENTENCE" -> {
                val tId = msg.turn_id.orEmpty()
                if (tId != activeTurnId || turnCompleted) return
                val rawSentence = msg.sentence ?: return

                if (loggerLatchTriggered) return
                if (AiTextCleaner.containsLoggerOrTelemetryJson(rawSentence)) {
                    loggerLatchTriggered = true
                    val (prefixOnly, _) = AiTextCleaner.stripLoggerAndArtifacts(rawSentence)
                    val cleanPrefix = AiTextCleaner.toNaturalSpokenIndonesian(prefixOnly)
                    if (cleanPrefix.length >= 3) {
                        listener.onTtsSentence(tId, ttsSentencesEmittedForTurn++, cleanPrefix)
                    }
                    return
                }

                val cleanSpoken = AiTextCleaner.toNaturalSpokenIndonesian(rawSentence)
                if (cleanSpoken.length >= 2) {
                    listener.onTtsSentence(tId, ttsSentencesEmittedForTurn++, cleanSpoken)
                }
            }

            "TURN_DONE" -> {
                val tId = msg.turn_id.orEmpty()
                if (tId != activeTurnId || turnCompleted) return
                turnCompleted = true
                wssWatchdogJob?.cancel()

                val rawFull = msg.answer?.ifBlank { rawStreamAccumulator.toString() } ?: rawStreamAccumulator.toString()
                val (cleanFull, loggedEvt) = AiTextCleaner.stripLoggerAndArtifacts(rawFull)
                val elapsedMs = max(100L, msg.latency_ms ?: (System.currentTimeMillis() - turnStartMs))
                val lead = msg.lead_model ?: msg.stream_model ?: currentStreamModel

                val promptTok = msg.prompt_tokens ?: AiTextCleaner.estimateHonestTokens(" ".repeat(actualPromptPayloadChars))
                val compTok = msg.completion_tokens ?: AiTextCleaner.estimateHonestTokens(cleanFull)
                val tps = ((compTok * 1000.0 / elapsedMs) * 10.0).roundToInt() / 10.0

                vault.recordAccurateTurnUsage(lead, promptTok, compTok)

                if (ttsSentencesEmittedForTurn == 0 && cleanFull.isNotBlank()) {
                    enqueueNaturalSentencesForTts(tId, cleanFull)
                }

                listener.onTurnDone(
                    turnId = tId,
                    fullAnswer = cleanFull,
                    ttsSummary = AiTextCleaner.toNaturalSpokenIndonesian(cleanFull),
                    leadModel = lead,
                    routeLabel = "3-Cortex WSS",
                    promptTokens = promptTok,
                    completionTokens = compTok,
                    tokPerSec = tps,
                    latencyMs = elapsedMs,
                    loggedContextEvent = loggedEvt
                )
            }

            "VISUAL_AND_AUDIT" -> {
                val tId = msg.turn_id.orEmpty()
                val tone = parseSemanticTone(msg.tone)
                val cleanCorrected = msg.corrected_answer?.let { AiTextCleaner.stripLoggerAndArtifacts(it).first }
                listener.onVisualAndAudit(
                    turnId = tId,
                    traceId = msg.trace_id ?: "wss_audit",
                    criticModel = msg.critic_model ?: "claude-sonnet-4-20250514",
                    councilBadge = AiTextCleaner.friendlyModelName(msg.critic_model ?: currentStreamModel),
                    verified = msg.verified != false,
                    correctedAnswer = cleanCorrected,
                    tone = tone,
                    badge = AiTextCleaner.friendlyModelName(currentStreamModel),
                    visualBlock = null,
                    followUps = emptyList()
                )
            }

            "INTERRUPTED" -> listener.onInterrupted(msg.turn_id)

            "ERROR" -> {
                wssWatchdogJob?.cancel()
                if (!turnCompleted) {
                    turnCompleted = true
                    listener.onError(msg.turn_id, msg.message ?: "Gangguan koneksi AI Cloud")
                }
            }
        }
    }

    private suspend fun askViaCloudRoutes(
        turnId: String,
        question: String,
        segment: String,
        historyTurns: List<ChatTurnUiModel>,
        styleDirective: String,
        isUnhinged: Boolean,
        preferredModel: String
    ) = withContext(Dispatchers.IO) {
        if (turnCompleted) return@withContext
        val started = System.currentTimeMillis()

        // ROUTE 1: Tri-Core Nexus `/v1/nexus-stream` (HMAC-authenticated streaming with real `FAST_ACK` + `FINAL_CARD` model ID)
        if (vault.deviceHmacSecret.isNotEmpty()) {
            listener.onTurnAck(turnId, "nexus_stream", preferredModel, "Nexus Cloud", 45L)
            val streamWorked = runCatching {
                val streamBody = buildJsonObject {
                    put("prompt", JsonPrimitive("$question\n\n[Instruksi gaya: $styleDirective]"))
                    put("source_type", JsonPrimitive("text"))
                    put("preferred_model", JsonPrimitive(preferredModel))
                    put("force_council", JsonPrimitive(false))
                }.toString()
                val ts = System.currentTimeMillis()
                val req = Request.Builder()
                    .url("${vault.nexusBaseUrl}/v1/nexus-stream")
                    .header("X-Nexus-Timestamp", ts.toString())
                    .header("X-Nexus-Signature", vault.signHmacSha256(ts, streamBody))
                    .post(streamBody.toRequestBody(jsonMedia))
                    .build()

                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use false
                    val rawLines = resp.body?.string().orEmpty().lines().filter { it.isNotBlank() }
                    var finalCard: JsonObject? = null
                    for (line in rawLines) {
                        val evt = runCatching { json.parseToJsonElement(line).jsonObject }.getOrNull() ?: continue
                        val phase = evt["phase"]?.jsonPrimitive?.content
                        if (phase == "FAST_ACK") {
                            val ackModel = evt["lead_model"]?.jsonPrimitive?.content
                                ?: evt["stream_model"]?.jsonPrimitive?.content
                            if (!ackModel.isNullOrBlank()) {
                                listener.onTurnAck(turnId, "nexus_ack", ackModel, "Nexus Cloud", System.currentTimeMillis() - started)
                            }
                        } else if (phase == "FINAL_CARD") {
                            finalCard = evt
                        }
                    }
                    val card = finalCard ?: return@use false
                    val surface = card["surface"]?.jsonObject
                    val headline = surface?.get("headline")?.jsonPrimitive?.content.orEmpty()
                    val bullets = (surface?.get("bullets") as? JsonArray)
                        ?.mapNotNull { it.jsonPrimitive.content }.orEmpty()
                    val combined = buildString {
                        if (headline.isNotBlank()) append(headline)
                        if (bullets.isNotEmpty()) {
                            if (isNotEmpty()) append("\n\n")
                            bullets.forEach { b -> append("• ").append(b).append("\n") }
                        }
                    }.trim()
                    if (combined.isBlank()) return@use false

                    val lead = card["lead_model"]?.jsonPrimitive?.content ?: preferredModel
                    val pTok = AiTextCleaner.estimateHonestTokens(question + styleDirective)
                    val cTok = AiTextCleaner.estimateHonestTokens(combined)
                    deliverCleanDirectAnswer(turnId, combined, lead, "Nexus Cloud", pTok, cTok, started)
                    true
                }
            }.getOrDefault(false)

            if (streamWorked) return@withContext
        }

        // ROUTE 2: BioLab `/actions` `askAi`
        if (vault.biolabSyncToken.isNotEmpty()) {
            listener.onTurnAck(turnId, "biolab_actions", preferredModel, "BioLab Cloud", 50L)
            val historyJson = buildJsonArray {
                historyTurns
                    .filter { !it.requiresVaultSetup && it.text.isNotBlank() && it.id != turnId && it.id != "${turnId}_u" }
                    .takeLast(6)
                    .forEach { h ->
                        add(buildJsonObject {
                            put("role", JsonPrimitive(if (h.isUser) "user" else "assistant"))
                            put("content", JsonPrimitive(h.text))
                        })
                    }
            }
            val actionBody = buildJsonObject {
                put("action", JsonPrimitive("askAi"))
                put("args", buildJsonObject {
                    put("question", JsonPrimitive("$question\n\n[Instruksi gaya: $styleDirective]"))
                    put("history", historyJson)
                    put("modelId", JsonPrimitive(preferredModel))
                    put("unhinged", JsonPrimitive(isUnhinged))
                })
            }.toString()

            val biolabWorked = runCatching {
                val req = Request.Builder()
                    .url("${vault.biolabWebUrl}/actions")
                    .header("X-Biolab-Token", vault.biolabSyncToken)
                    .post(actionBody.toRequestBody(jsonMedia))
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use false
                    val root = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                    val rawAns = root["answer"]?.jsonPrimitive?.content
                        ?: root["message"]?.jsonPrimitive?.content.orEmpty()
                    if (rawAns.isBlank()) return@use false

                    val modelUsed = root["modelId"]?.jsonPrimitive?.content
                        ?: root["lead_model"]?.jsonPrimitive?.content
                        ?: preferredModel
                    val pTok = AiTextCleaner.estimateHonestTokens(question + styleDirective)
                    val cTok = AiTextCleaner.estimateHonestTokens(rawAns)
                    deliverCleanDirectAnswer(turnId, rawAns, modelUsed, "BioLab Cloud", pTok, cTok, started)
                    true
                }
            }.getOrDefault(false)

            if (biolabWorked) return@withContext
        }

        // ROUTE 3: Tri-Core Nexus `/v1/biolab-chat`
        listener.onTurnAck(turnId, "nexus_chat", preferredModel, "3-Cortex HTTP", 55L)
        val chatBody = buildJsonObject {
            put("question", JsonPrimitive(question))
            put("segment", JsonPrimitive(segment))
            put("preferred_model", JsonPrimitive(preferredModel))
            put("extra_context", JsonPrimitive(styleDirective))
            put("unhinged", JsonPrimitive(isUnhinged))
            put("direct_mode", JsonPrimitive(true))
        }.toString()

        val reqBuilder = Request.Builder()
            .url("${vault.nexusBaseUrl}/v1/biolab-chat")
            .post(chatBody.toRequestBody(jsonMedia))
        if (vault.biolabSyncToken.isNotEmpty()) reqBuilder.header("X-Biolab-Token", vault.biolabSyncToken)
        if (vault.deviceHmacSecret.isNotEmpty()) {
            val ts = System.currentTimeMillis()
            reqBuilder.header("X-Nexus-Timestamp", ts.toString())
            reqBuilder.header("X-Nexus-Signature", vault.signHmacSha256(ts, chatBody))
        }

        runCatching {
            httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (resp.code == 401) {
                    turnCompleted = true
                    listener.onVaultSetupRequired(turnId, "Token otentikasi ditolak (HTTP 401). Periksa token di Setelan.")
                    return@withContext
                }
                if (!resp.isSuccessful) {
                    turnCompleted = true
                    listener.onError(turnId, "Server AI mengembalikan HTTP ${resp.code}.")
                    return@withContext
                }
                val root = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                val rawAns = root["answer"]?.jsonPrimitive?.content.orEmpty()
                if (rawAns.isBlank()) {
                    turnCompleted = true
                    listener.onError(turnId, "Respons server kosong.")
                    return@withContext
                }
                val lead = root["lead_model"]?.jsonPrimitive?.content ?: preferredModel
                val pTok = root["prompt_tokens"]?.jsonPrimitive?.intOrNull
                    ?: AiTextCleaner.estimateHonestTokens(question + styleDirective)
                val cTok = root["completion_tokens"]?.jsonPrimitive?.intOrNull
                    ?: AiTextCleaner.estimateHonestTokens(rawAns)
                deliverCleanDirectAnswer(turnId, rawAns, lead, "3-Cortex HTTP", pTok, cTok, started)
            }
        }.onFailure { e ->
            turnCompleted = true
            listener.onError(turnId, "Gagal terhubung ke AI Cloud: ${e.message ?: "Cek jaringan"}")
        }
    }

    private fun parseSemanticTone(raw: String?): SemanticTone {
        return when (raw?.uppercase()) {
            "RECOVERY", "EMERALD", "GREEN" -> SemanticTone.RECOVERY
            "SLEEP", "SKY", "CYAN" -> SemanticTone.SLEEP
            "CONTEXT", "AMBER", "WARNING" -> SemanticTone.CONTEXT
            "ALERT", "ROSE", "CORAL", "RED" -> SemanticTone.ALERT
            else -> SemanticTone.SPORT
        }
    }
}
