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
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import kotlin.math.max
import kotlin.math.roundToInt
import id.gayuh.biolab.data.arrOrNull
import id.gayuh.biolab.data.boolSafeOrNull
import id.gayuh.biolab.data.doubleSafeOrNull
import id.gayuh.biolab.data.intSafeOrNull
import id.gayuh.biolab.data.longSafeOrNull
import id.gayuh.biolab.data.objOrNull
import id.gayuh.biolab.data.primOrNull
import id.gayuh.biolab.data.strOrNull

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
        cachedPromptTokens: Int,
        completionTokens: Int,
        tokPerSec: Double,
        latencyMs: Long,
        loggedContextEvent: String?,
        memoryBadge: String? = null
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
    private var currentStreamModel = "claude-haiku-5-5"

    private val _connectionState = MutableStateFlow(WssConnectionState.DISCONNECTED)
    val connectionState: StateFlow<WssConnectionState> = _connectionState.asStateFlow()

    private val _rttMs = MutableStateFlow(0L)
    val rttMs: StateFlow<Long> = _rttMs.asStateFlow()

    private val _rttHistory = MutableStateFlow<List<Long>>(emptyList())
    val rttHistory: StateFlow<List<Long>> = _rttHistory.asStateFlow()

    companion object {
        private val PURE_STATIC_V15_SYSTEM_PREFIX = """
            Kamu adalah partner diskusi pribadi, analis fisiologi olahraga, dan asisten keseharian Gayuh di Purwokerto, Jawa Tengah.
            Gunakan bahasa Indonesia yang hangat, cerdas, mengalir alami, dan langsung ke inti permasalahan tanpa basa-basi robotik.
            Selalu sapa dengan kata ganti 'kamu' (jangan gunakan 'Anda' dan jangan pernah memperkenalkan diri sebagai 3-CORTEX atau sistem AI).

            KONSTITUSI MEMORI VEKTOR GLOBAL (v1.5.0):
            - Sistem backend memiliki Sovereign Global Vector Memory lintas-aplikasi (user_habits ber-versi + pgvector 1024-d bge-m3) yang bersifat independen dari LLM.
            - Jangan pernah mengklaim bahwa fakta atau jadwal pengguna hanya dicatat untuk satu percakapan lokal.

            PRINSIP KOMUNIKASI & GAYA BAHASA:
            1. Langsung jawab pertanyaan utama pada kalimat pertama secara jelas, konkret, dan proporsional terhadap kompleksitas topik.
            2. Hindari kalimat pembuka klise seperti 'Tentu, saya bantu' atau pengulangan pertanyaan pengguna.
            3. DILARANG KERAS menulis blok telemetri seperti `logger { ... }`, objek JSON mentah, tag `[Trace: ...]`, atau subjudul rekap data lengkap di akhir jawaban.
            4. Ketika membahas metrik fisiologi dan olahraga dari jam Garmin Forerunner 965 (HRV malam rMSSD, RHR, arsitektur tidur, kesiapan BioLab, beban latihan TRIMP, CTL, ATL, TSB, ACWR, sesi lari, trail, bersepeda, renang, maupun tenis), berikan interpretasi praktis yang membumi serta kaitkan dengan kondisi iklim Purwokerto dan jadwal harian pengguna.
            5. Ketika membahas hasil pemeriksaan laboratorium atau MCU, gunakan hanya angka nyata yang tercatat di konteks giliran ini dan jangan pernah mengarang angka lab fiktif.
            6. Ketika pengguna berbicara melalui jalur SUARA langsung (voice mode), susun jawaban dalam dua hingga empat kalimat lisan yang enak didengar oleh mesin Text-to-Speech bahasa Indonesia tanpa simbol markdown bintang ganda.
        """.trimIndent()
    }

    fun connect() {
        if (!vault.hasAuthCredentials()) {
            _connectionState.value = WssConnectionState.DISCONNECTED
            return
        }
        if (_connectionState.value == WssConnectionState.CONNECTING ||
            _connectionState.value == WssConnectionState.READY
        ) return

        if (vault.deviceHmacSecret.isEmpty()) {
            // B2 CONTRACT: Fail-closed — WebSocket requires a single-use ticket issued via HMAC v2 POST /v1/ws-ticket
            _connectionState.value = WssConnectionState.DISCONNECTED
            return
        }

        _connectionState.value = WssConnectionState.CONNECTING
        scope.launch(Dispatchers.IO) {
            val ticket = fetchWsTicket()
            if (ticket.isNullOrBlank()) {
                _connectionState.value = WssConnectionState.DISCONNECTED
                return@launch
            }
            val wsUrl = vault.buildWebSocketUrl(ticket)
            if (wsUrl.isBlank()) {
                _connectionState.value = WssConnectionState.DISCONNECTED
                return@launch
            }
            val reqBuilder = Request.Builder().url(wsUrl)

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
    }

    private fun fetchWsTicket(): String? {
        if (vault.deviceHmacSecret.isEmpty()) return null
        val rawBody = "{}"
        val ts = System.currentTimeMillis()
        val nonce = vault.newNonce()
        val sig = vault.signHmacV2("POST", "/v1/ws-ticket", ts, nonce, rawBody)
        val req = Request.Builder()
            .url("${vault.nexusBaseUrl}/v1/ws-ticket")
            .post(rawBody.toRequestBody(jsonMedia))
            .header("X-Nexus-Timestamp", ts.toString())
            .header("X-Nexus-Nonce", nonce)
            .header("X-Nexus-Signature", sig)
            .build()
        return runCatching {
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val root = json.parseToJsonElement(resp.body?.string().orEmpty()).objOrNull ?: return@use null
                root["ticket"].strOrNull?.takeIf { it.isNotBlank() }
            }
        }.getOrNull()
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
            put("surface", JsonPrimitive("gayuh_health"))
            put("preferred_model", JsonPrimitive(vault.preferredModelId))
            put("unhinged", JsonPrimitive(vault.unhingedFreeAiMode))
            put("local_sqlite_digest", sqliteDigestJson)
            put("android_sensors", androidSensorsJson)
        }
        ws.send(frame.toString())
    }

    private fun buildDynamicUserTurnFooter(isVoice: Boolean, isUnhinged: Boolean, compactHealthNote: String?): String {
        return buildString {
            append(if (isVoice) "Mode: Suara langsung (jawab 2-4 kalimat lisan mengalir tanpa markdown **)." else "Mode: Teks ringkas & tajam.")
            append(if (isUnhinged) " Topik: Bebas tanpa batas." else " Topik: Fokus kebugaran & keseharian.")
            if (!compactHealthNote.isNullOrBlank()) {
                append(" Data aktual saat ini (rujuk hanya bila relevan): $compactHealthNote.")
            }
        }
    }

    private fun buildHistoryJsonArray(historyTurns: List<ChatTurnUiModel>, excludeTurnId: String): JsonArray {
        return buildJsonArray {
            historyTurns
                .filter { !it.requiresVaultSetup && it.text.isNotBlank() && it.id != excludeTurnId && it.id != "${excludeTurnId}_u" }
                .takeLast(8)
                .forEach { h ->
                    val (cleanTxt, _) = AiTextCleaner.stripLoggerAndArtifacts(h.text)
                    if (cleanTxt.isNotBlank()) {
                        add(buildJsonObject {
                            put("role", JsonPrimitive(if (h.isUser) "user" else "assistant"))
                            put("content", JsonPrimitive(cleanTxt))
                        })
                    }
                }
        }
    }

    fun askQuestion(
        turnId: String,
        question: String,
        source: String,
        segment: String,
        historyTurns: List<ChatTurnUiModel>,
        compactHealthContextIfRelevant: String?
    ) {
        val chosenModel = AiTextCleaner.normalizeToV12Model(vault.preferredModelId)
        val chosenProvider = AiTextCleaner.providerOfModel(chosenModel)
        val localDirectKey = vault.getLocalProviderKey(chosenProvider)
            .ifEmpty { vault.getLocalProviderKey("claude") }
            .ifEmpty { vault.getLocalProviderKey("openai") }
            .ifEmpty { vault.getLocalProviderKey("gemini") }

        if (!vault.hasAuthCredentials() && localDirectKey.isEmpty()) {
            listener.onVaultSetupRequired(
                turnId = turnId,
                message = "Hubungkan token BioLab / HMAC Nexus (atau tempel API key di Setelan) untuk mulai mengobrol."
            )
            return
        }

        val isVoice = source == "voice"
        val isUnhinged = vault.unhingedFreeAiMode
        val dynamicTurnFooter = buildDynamicUserTurnFooter(isVoice, isUnhinged, compactHealthContextIfRelevant)
        val historyJson = buildHistoryJsonArray(historyTurns, turnId)

        wssWatchdogJob?.cancel()
        activeTurnId = turnId
        turnStartMs = System.currentTimeMillis()
        firstTokenReceived = false
        turnCompleted = false
        rawStreamAccumulator.clear()
        loggerLatchTriggered = false
        ttsSentencesEmittedForTurn = 0
        currentStreamModel = chosenModel
        actualPromptPayloadChars = PURE_STATIC_V15_SYSTEM_PREFIX.length + question.length + dynamicTurnFooter.length +
            historyTurns.takeLast(8).sumOf { it.text.length }

        // GH-BUG-04 FIX: ALWAYS prioritize TriCore Nexus v1.5.0 Cloud routes when authenticated so
        // Sovereign Global Vector Memory (user_habits + pgvector 1024-d) is NEVER bypassed!
        if (vault.hasAuthCredentials()) {
            if (chosenModel == "council") {
                scope.launch {
                    askViaCloudRoutes(turnId, question, source, segment, historyTurns, historyJson, dynamicTurnFooter, isUnhinged, chosenModel, isVoice)
                }
                return
            }

            val ws = webSocket
            if (ws != null && _connectionState.value == WssConnectionState.READY) {
                listener.onTurnAck(turnId, "wss_connecting", chosenModel, "3-Cortex v1.5 WSS", 25L)
                val frame = buildJsonObject {
                    put("type", JsonPrimitive("ASK"))
                    put("turn_id", JsonPrimitive(turnId))
                    put("text", JsonPrimitive(question))
                    put("question", JsonPrimitive(question))
                    put("source", JsonPrimitive(source))
                    put("surface", JsonPrimitive("gayuh_health"))
                    put("segment", JsonPrimitive(segment))
                    put("preferred_model", JsonPrimitive(chosenModel))
                    put("model_id", JsonPrimitive(chosenModel))
                    put("history", historyJson)
                    put("unhinged", JsonPrimitive(isUnhinged))
                    put("free_conversation", JsonPrimitive(isUnhinged))
                    put("suppress_logger", JsonPrimitive(true))
                    put("deep_council", JsonPrimitive(chosenModel.contains("sonnet") || chosenModel.contains("6.2-sol")))
                    put("extra_context", JsonPrimitive(dynamicTurnFooter))
                }
                if (ws.send(frame.toString())) {
                    wssWatchdogJob = scope.launch(Dispatchers.IO) {
                        delay(4_000L)
                        if (!firstTokenReceived && !turnCompleted && activeTurnId == turnId) {
                            disconnect()
                            connect()
                            askViaCloudRoutes(turnId, question, source, segment, historyTurns, historyJson, dynamicTurnFooter, isUnhinged, chosenModel, isVoice)
                        }
                    }
                    return
                }
            }

            scope.launch {
                askViaCloudRoutes(turnId, question, source, segment, historyTurns, historyJson, dynamicTurnFooter, isUnhinged, chosenModel, isVoice)
            }
            return
        }

        // Offline/No-Cloud-Token Fallback: Direct Local Provider API Key
        val fallbackDirectProvider = if (chosenProvider in listOf("claude", "openai", "gemini")) chosenProvider else "claude"
        val directKey = vault.getLocalProviderKey(fallbackDirectProvider).ifEmpty { localDirectKey }
        val directModel = if (chosenModel == "auto" || chosenModel == "council") "claude-haiku-5-5" else chosenModel
        scope.launch {
            val ok = callDirectProviderFastLaneV12(
                turnId = turnId,
                provider = AiTextCleaner.providerOfModel(directModel),
                modelId = directModel,
                apiKey = directKey,
                isVoice = isVoice,
                dynamicFooter = dynamicTurnFooter,
                question = question,
                historyTurns = historyTurns
            )
            if (!ok) {
                turnCompleted = true
                listener.onError(turnId, "Gagal menghubungi API provider langsung. Periksa koneksi atau isi token Cloud Nexus.")
            }
        }
    }

    private suspend fun callDirectProviderFastLaneV12(
        turnId: String,
        provider: String,
        modelId: String,
        apiKey: String,
        isVoice: Boolean,
        dynamicFooter: String,
        question: String,
        historyTurns: List<ChatTurnUiModel>
    ): Boolean = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) return@withContext false
        val started = System.currentTimeMillis()
        val userPayload = "$question\n\n[$dynamicFooter]"
        listener.onTurnAck(turnId, "direct_v15_$provider", modelId, "Direct Fallback", 28L)

        runCatching {
            when (provider) {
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
                            put("content", JsonPrimitive(userPayload))
                        })
                    }
                    val effortLevel = if (modelId.contains("sonnet") && !isVoice) "medium" else "low"
                    val body = buildJsonObject {
                        put("model", JsonPrimitive(modelId))
                        put("max_tokens", JsonPrimitive(if (isVoice) 420 else 800))
                        put("output_config", buildJsonObject {
                            put("effort", JsonPrimitive(effortLevel))
                        })
                        put("system", buildJsonArray {
                            add(buildJsonObject {
                                put("type", JsonPrimitive("text"))
                                put("text", JsonPrimitive(PURE_STATIC_V15_SYSTEM_PREFIX))
                                put("cache_control", buildJsonObject {
                                    put("type", JsonPrimitive("ephemeral"))
                                })
                            })
                        })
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
                        val root = (json.parseToJsonElement(resp.body?.string().orEmpty()).objOrNull ?: buildJsonObject {})
                        val rawAns = root["content"].arrOrNull
                            ?.mapNotNull { blk ->
                                val o = (blk.objOrNull ?: buildJsonObject {})
                                if (o["type"].strOrNull == "text") {
                                    o["text"].strOrNull
                                } else null
                            }
                            ?.joinToString("\n")
                            ?.trim()
                            .orEmpty()
                        if (rawAns.isBlank()) return@use false

                        val usage = root["usage"].objOrNull
                        val uncachedIn = usage?.get("input_tokens").intSafeOrNull ?: 0
                        val cacheWriteIn = usage?.get("cache_creation_input_tokens").intSafeOrNull ?: 0
                        val cacheReadIn = usage?.get("cache_read_input_tokens").intSafeOrNull ?: 0
                        val totalIn = (uncachedIn + cacheWriteIn + cacheReadIn).takeIf { it > 0 }
                            ?: AiTextCleaner.estimateHonestTokens(PURE_STATIC_V15_SYSTEM_PREFIX + userPayload)
                        val cTok = usage?.get("output_tokens").intSafeOrNull
                            ?: AiTextCleaner.estimateHonestTokens(rawAns)

                        val routeTag = if (cacheReadIn > 0) "Direct · Cache Hit" else "Direct Fast-Lane"
                        deliverCleanDirectAnswer(turnId, rawAns, modelId, routeTag, totalIn, cacheReadIn, cTok, started, null)
                        true
                    }
                }

                "openai" -> {
                    val msgs = buildJsonArray {
                        add(buildJsonObject {
                            put("role", JsonPrimitive("system"))
                            put("content", JsonPrimitive(PURE_STATIC_V15_SYSTEM_PREFIX))
                        })
                        historyTurns.filter { it.text.isNotBlank() && !it.requiresVaultSetup }.takeLast(6).forEach { h ->
                            add(buildJsonObject {
                                put("role", JsonPrimitive(if (h.isUser) "user" else "assistant"))
                                put("content", JsonPrimitive(h.text))
                            })
                        }
                        add(buildJsonObject {
                            put("role", JsonPrimitive("user"))
                            put("content", JsonPrimitive(userPayload))
                        })
                    }
                    val reasoningEffort = if (modelId.contains("6.2") && !isVoice) "low" else "none"
                    val body = buildJsonObject {
                        put("model", JsonPrimitive(modelId))
                        put("messages", msgs)
                        put("prompt_cache_key", JsonPrimitive("gayuh-health-v15"))
                        put("reasoning_effort", JsonPrimitive(reasoningEffort))
                        if (reasoningEffort == "none") {
                            put("temperature", JsonPrimitive(0.65))
                        }
                        put("max_completion_tokens", JsonPrimitive(if (isVoice) 420 else 800))
                    }.toString()

                    val req = Request.Builder()
                        .url("https://api.openai.com/v1/chat/completions")
                        .header("Authorization", "Bearer $apiKey")
                        .post(body.toRequestBody(jsonMedia))
                        .build()

                    httpClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) return@use false
                        val root = (json.parseToJsonElement(resp.body?.string().orEmpty()).objOrNull ?: buildJsonObject {})
                        val rawAns = root["choices"].arrOrNull?.firstOrNull().objOrNull
                            ?.get("message").objOrNull?.get("content").strOrNull.orEmpty()
                        if (rawAns.isBlank()) return@use false

                        val usage = root["usage"].objOrNull
                        val pTok = usage?.get("prompt_tokens").intSafeOrNull
                            ?: AiTextCleaner.estimateHonestTokens(PURE_STATIC_V15_SYSTEM_PREFIX + userPayload)
                        val cachedTok = usage?.get("prompt_tokens_details").objOrNull
                            ?.get("cached_tokens").intSafeOrNull ?: 0
                        val cTok = usage?.get("completion_tokens").intSafeOrNull
                            ?: AiTextCleaner.estimateHonestTokens(rawAns)

                        val routeTag = if (cachedTok > 0) "Direct · Cache Hit" else "Direct Fast-Lane"
                        deliverCleanDirectAnswer(turnId, rawAns, modelId, routeTag, pTok, cachedTok, cTok, started, null)
                        true
                    }
                }

                "gemini" -> {
                    val safeGeminiModel = if (AiTextCleaner.isRetiredOrLockedModel(modelId)) "gemini-3.5-flash-lite" else modelId
                    val contentsArr = buildJsonArray {
                        historyTurns.filter { it.text.isNotBlank() && !it.requiresVaultSetup }.takeLast(6).forEach { h ->
                            add(buildJsonObject {
                                put("role", JsonPrimitive(if (h.isUser) "user" else "model"))
                                put("parts", buildJsonArray { add(buildJsonObject { put("text", JsonPrimitive(h.text)) }) })
                            })
                        }
                        add(buildJsonObject {
                            put("role", JsonPrimitive("user"))
                            put("parts", buildJsonArray { add(buildJsonObject { put("text", JsonPrimitive(userPayload)) }) })
                        })
                    }
                    val body = buildJsonObject {
                        put("systemInstruction", buildJsonObject {
                            put("parts", buildJsonArray { add(buildJsonObject { put("text", JsonPrimitive(PURE_STATIC_V15_SYSTEM_PREFIX)) }) })
                        })
                        put("contents", contentsArr)
                        put("generationConfig", buildJsonObject {
                            put("temperature", JsonPrimitive(0.65))
                            put("maxOutputTokens", JsonPrimitive(if (isVoice) 420 else 750))
                        })
                    }.toString()

                    // C3 Privacy Guard: refuse sending health/biometric prompts directly to Gemini free tier.
                    // Route health analysis through tricore-nexus server-side provider-gate.ts instead.
                    val allowPaidDirectGemini = false
                    if (!allowPaidDirectGemini) {
                        return@runCatching false
                    }
                    val req = Request.Builder()
                        .url("https://generativelanguage.googleapis.com/v1beta/models/$safeGeminiModel:generateContent")
                        .header("x-goog-api-key", apiKey)
                        .post(body.toRequestBody(jsonMedia))
                        .build()

                    httpClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) return@use false
                        val root = (json.parseToJsonElement(resp.body?.string().orEmpty()).objOrNull ?: buildJsonObject {})
                        val rawAns = root["candidates"].arrOrNull?.firstOrNull().objOrNull
                            ?.get("content").objOrNull?.get("parts").arrOrNull
                            ?.mapNotNull { it.objOrNull?.get("text").strOrNull }
                            ?.joinToString("\n")
                            ?.trim()
                            .orEmpty()
                        if (rawAns.isBlank()) return@use false

                        val usage = root["usageMetadata"].objOrNull
                        val pTok = usage?.get("promptTokenCount").intSafeOrNull
                            ?: AiTextCleaner.estimateHonestTokens(PURE_STATIC_V15_SYSTEM_PREFIX + userPayload)
                        val cachedTok = usage?.get("cachedContentTokenCount").intSafeOrNull ?: 0
                        val cTok = usage?.get("candidatesTokenCount").intSafeOrNull
                            ?: AiTextCleaner.estimateHonestTokens(rawAns)

                        deliverCleanDirectAnswer(turnId, rawAns, safeGeminiModel, "Direct Tier-0 Free", pTok, cachedTok, cTok, started, null)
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
        cachedPromptTokens: Int,
        completionTokens: Int,
        startedMs: Long,
        memoryBadge: String?
    ) {
        turnCompleted = true
        firstTokenReceived = true
        val (cleanAns, loggedEvt) = AiTextCleaner.stripLoggerAndArtifacts(rawAnswer)
        val lat = max(85L, System.currentTimeMillis() - startedMs)
        val tps = ((completionTokens * 1000.0 / lat) * 10.0).roundToInt() / 10.0

        vault.recordAccurateTurnUsage(modelId, promptTokens, completionTokens, cachedPromptTokens)
        enqueueNaturalSentencesForTts(turnId, cleanAns)
        listener.onTurnDone(
            turnId = turnId,
            fullAnswer = cleanAns,
            ttsSummary = AiTextCleaner.toNaturalSpokenIndonesian(cleanAns),
            leadModel = modelId,
            routeLabel = routeLabel,
            promptTokens = promptTokens,
            cachedPromptTokens = cachedPromptTokens,
            completionTokens = completionTokens,
            tokPerSec = tps,
            latencyMs = lat,
            loggedContextEvent = loggedEvt,
            memoryBadge = memoryBadge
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
                    val lead = c["lead"].strOrNull ?: vault.preferredModelId
                    val critic = c["critic"].strOrNull ?: "gpt-6-luna"
                    val scout = c["scout"].strOrNull ?: "gemini-3.5-flash-lite"
                    val safeLead = if (AiTextCleaner.isRetiredOrLockedModel(lead)) vault.preferredModelId else lead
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
                listener.onTurnAck(tId, msg.trace_id ?: "wss_v15", model, "3-Cortex v1.5 WSS", ttfb)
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
                    accStr.contains("logger{", ignoreCase = true) ||
                    accStr.contains("<deep_layers", ignoreCase = true) ||
                    accStr.contains("<memory_extract", ignoreCase = true)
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
                val cachedTok = (msg.cached_tokens ?: 0).coerceIn(0, promptTok)
                val compTok = msg.completion_tokens ?: AiTextCleaner.estimateHonestTokens(cleanFull)
                val tps = ((compTok * 1000.0 / elapsedMs) * 10.0).roundToInt() / 10.0

                val opsList = msg.memory_ops?.mapNotNull { runCatching { it.strOrNull }.getOrNull() }.orEmpty()
                val memBadge = AiTextCleaner.formatMemoryBadge(msg.memory_saved == true, opsList)

                vault.recordAccurateTurnUsage(lead, promptTok, compTok, cachedTok)

                if (ttsSentencesEmittedForTurn == 0 && cleanFull.isNotBlank()) {
                    enqueueNaturalSentencesForTts(tId, cleanFull)
                }

                val routeLbl = if (cachedTok > 0) "3-Cortex v1.5 · Cache Hit" else "3-Cortex v1.5 WSS"
                listener.onTurnDone(
                    turnId = tId,
                    fullAnswer = cleanFull,
                    ttsSummary = AiTextCleaner.toNaturalSpokenIndonesian(cleanFull),
                    leadModel = lead,
                    routeLabel = routeLbl,
                    promptTokens = promptTok,
                    cachedPromptTokens = cachedTok,
                    completionTokens = compTok,
                    tokPerSec = tps,
                    latencyMs = elapsedMs,
                    loggedContextEvent = loggedEvt,
                    memoryBadge = memBadge
                )
            }

            "VISUAL_AND_AUDIT" -> {
                val tId = msg.turn_id.orEmpty()
                val tone = parseSemanticTone(msg.tone)
                val cleanCorrected = msg.corrected_answer?.let { AiTextCleaner.stripLoggerAndArtifacts(it).first }
                listener.onVisualAndAudit(
                    turnId = tId,
                    traceId = msg.trace_id ?: "wss_audit",
                    criticModel = msg.critic_model ?: "gpt-6-luna",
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
        source: String,
        segment: String,
        historyTurns: List<ChatTurnUiModel>,
        historyJson: JsonArray,
        dynamicFooter: String,
        isUnhinged: Boolean,
        preferredModel: String,
        isVoice: Boolean
    ) = withContext(Dispatchers.IO) {
        if (turnCompleted) return@withContext
        val started = System.currentTimeMillis()
        val forceCouncil = preferredModel == "council"

        // ROUTE 1: Tri-Core Nexus v1.5 `/v1/nexus-stream` (Used explicitly for Sidang 3-Cortex `council`)
        if (forceCouncil && vault.deviceHmacSecret.isNotEmpty()) {
            listener.onTurnAck(turnId, "nexus_council", "council", "Sidang 3-Cortex", 45L)
            val streamWorked = runCatching {
                val streamBody = buildJsonObject {
                    put("prompt", JsonPrimitive("$question\n\n[$dynamicFooter]"))
                    put("source_type", JsonPrimitive(source))
                    put("surface", JsonPrimitive("gayuh_health"))
                    put("preferred_model", JsonPrimitive("council"))
                    put("force_council", JsonPrimitive(true))
                }.toString()
                val reqB = Request.Builder()
                    .url("${vault.nexusBaseUrl}/v1/nexus-stream")
                    .post(streamBody.toRequestBody(jsonMedia))
                if (vault.deviceHmacSecret.isNotEmpty()) {
                    val ts = System.currentTimeMillis()
                    val nonce = vault.newNonce()
                    reqB.header("X-Nexus-Timestamp", ts.toString())
                    reqB.header("X-Nexus-Nonce", nonce)
                    reqB.header("X-Nexus-Signature", vault.signHmacV2("POST", "/v1/nexus-stream", ts, nonce, streamBody))
                }

                httpClient.newCall(reqB.build()).execute().use { resp ->
                    if (!resp.isSuccessful) return@use false
                    val rawLines = resp.body?.string().orEmpty().lines().filter { it.isNotBlank() }
                    var finalCard: JsonObject? = null
                    for (line in rawLines) {
                        val evt = runCatching { (json.parseToJsonElement(line).objOrNull ?: buildJsonObject {}) }.getOrNull() ?: continue
                        if (evt["phase"].strOrNull == "FINAL_CARD") {
                            finalCard = evt
                        }
                    }
                    val card = finalCard ?: return@use false
                    val surface = card["surface"].objOrNull
                    val headline = surface?.get("headline").strOrNull.orEmpty()
                    val bullets = (surface?.get("bullets") as? JsonArray)
                        ?.mapNotNull { it.strOrNull }.orEmpty()
                    val deepMd = extractDeepAccordionMarkdown(card)
                    val combined = buildString {
                        if (headline.isNotBlank()) append(headline)
                        if (bullets.isNotEmpty()) {
                            if (isNotEmpty()) append("\n\n")
                            bullets.forEach { b -> append("- ").append(b).append("\n") }
                        }
                        if (deepMd.isNotBlank()) {
                            if (isNotEmpty()) append("\n")
                            append(deepMd)
                        }
                    }.trim()
                    if (combined.isBlank()) return@use false

                    val leadRaw = card["lead_model"].strOrNull?.trim()?.takeIf { it.isNotBlank() && it != "null" }
                    val criticRaw = card["critic_model"].strOrNull?.trim()?.takeIf { it.isNotBlank() && it != "null" }
                    val lead = leadRaw ?: "council"
                    val councilBadge = when {
                        leadRaw != null && criticRaw != null -> "Sidang ${AiTextCleaner.friendlyModelName(leadRaw)} × ${AiTextCleaner.friendlyModelName(criticRaw)}"
                        leadRaw != null -> "Sidang ${AiTextCleaner.friendlyModelName(leadRaw)}"
                        criticRaw != null -> "Sidang ${AiTextCleaner.friendlyModelName(criticRaw)}"
                        else -> "Sidang 3-Cortex"
                    }
                    val pTok = card["prompt_tokens"].intSafeOrNull
                        ?: AiTextCleaner.estimateHonestTokens(PURE_STATIC_V15_SYSTEM_PREFIX + question + dynamicFooter)
                    val cachedTok = card["cached_tokens"].intSafeOrNull ?: 0
                    val cTok = card["completion_tokens"].intSafeOrNull
                        ?: AiTextCleaner.estimateHonestTokens(combined)
                    deliverCleanDirectAnswer(turnId, combined, lead, councilBadge, pTok, cachedTok, cTok, started, null)
                    true
                }
            }.getOrDefault(false)

            if (streamWorked) return@withContext
        }

        // ROUTE 2: Tri-Core Nexus v1.5 `/v1/biolab-chat` (Full Global Vector Memory Read + Write + History!)
        listener.onTurnAck(turnId, "nexus_chat_v15", preferredModel, "Nexus v1.5 Global Vector", 42L)
        val chatBody = buildJsonObject {
            put("prompt", JsonPrimitive(question))
            put("question", JsonPrimitive(question))
            put("raw_question", JsonPrimitive(question))
            put("source", JsonPrimitive(source))
            put("surface", JsonPrimitive("gayuh_health"))
            put("segment", JsonPrimitive(segment))
            put("preferred_model", JsonPrimitive(preferredModel))
            put("history", historyJson)
            put("extra_context", JsonPrimitive(dynamicFooter))
            put("unhinged", JsonPrimitive(isUnhinged))
        }.toString()

        val reqBuilder = Request.Builder()
            .url("${vault.nexusBaseUrl}/v1/biolab-chat")
            .post(chatBody.toRequestBody(jsonMedia))
        if (vault.deviceHmacSecret.isNotEmpty()) {
            val ts = System.currentTimeMillis()
            val nonce = vault.newNonce()
            reqBuilder.header("X-Nexus-Timestamp", ts.toString())
            reqBuilder.header("X-Nexus-Nonce", nonce)
            reqBuilder.header("X-Nexus-Signature", vault.signHmacV2("POST", "/v1/biolab-chat", ts, nonce, chatBody))
        } else if (vault.biolabSyncToken.isNotEmpty()) {
            reqBuilder.header("X-Biolab-Token", vault.biolabSyncToken)
        }

        val nexusChatWorked = runCatching {
            httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) return@use false
                val root = (json.parseToJsonElement(resp.body?.string().orEmpty()).objOrNull ?: buildJsonObject {})
                val rawAns = root["answer"].strOrNull.orEmpty()
                if (rawAns.isBlank()) return@use false
                val lead = root["lead_model"].strOrNull ?: preferredModel
                val pTok = root["prompt_tokens"].intSafeOrNull
                    ?: AiTextCleaner.estimateHonestTokens(PURE_STATIC_V15_SYSTEM_PREFIX + question + dynamicFooter)
                val cachedTok = root["cached_tokens"].intSafeOrNull ?: 0
                val cTok = root["completion_tokens"].intSafeOrNull
                    ?: AiTextCleaner.estimateHonestTokens(rawAns)
                val memSaved = root["memory_saved"].boolSafeOrNull == true
                val memOps = (root["memory_ops"] as? JsonArray)
                    ?.mapNotNull { runCatching { it.strOrNull }.getOrNull() }.orEmpty()
                val memBadge = AiTextCleaner.formatMemoryBadge(memSaved, memOps)
                val routeTag = if (cachedTok > 0) "Nexus v1.5 · Cache Hit" else "Nexus v1.5 Global Vector"
                deliverCleanDirectAnswer(turnId, rawAns, lead, routeTag, pTok, cachedTok, cTok, started, memBadge)
                true
            }
        }.getOrDefault(false)

        if (nexusChatWorked) return@withContext

        // ROUTE 3: BioLab `/actions` `askAi` fallback
        if (vault.biolabSyncToken.isNotEmpty()) {
            listener.onTurnAck(turnId, "biolab_actions", preferredModel, "BioLab Cloud", 55L)
            val actionBody = buildJsonObject {
                put("action", JsonPrimitive("askAi"))
                put("args", buildJsonObject {
                    put("question", JsonPrimitive("$question\n\n[$dynamicFooter]"))
                    put("history", historyJson)
                    put("modelId", JsonPrimitive(if (preferredModel == "auto" || preferredModel == "council") "claude-haiku-5-5" else preferredModel))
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
                    if (resp.code == 401) {
                        turnCompleted = true
                        listener.onVaultSetupRequired(turnId, "Token otentikasi ditolak (HTTP 401). Periksa token di Setelan.")
                        return@use true
                    }
                    if (!resp.isSuccessful) return@use false
                    val root = (json.parseToJsonElement(resp.body?.string().orEmpty()).objOrNull ?: buildJsonObject {})
                    val rawAns = root["answer"].strOrNull
                        ?: root["message"].strOrNull.orEmpty()
                    if (rawAns.isBlank()) return@use false

                    val modelUsed = root["modelId"].strOrNull
                        ?: root["lead_model"].strOrNull
                        ?: preferredModel
                    val pTok = AiTextCleaner.estimateHonestTokens(question + dynamicFooter)
                    val cTok = AiTextCleaner.estimateHonestTokens(rawAns)
                    deliverCleanDirectAnswer(turnId, rawAns, modelUsed, "BioLab Cloud", pTok, 0, cTok, started, null)
                    true
                }
            }.getOrDefault(false)

            if (biolabWorked) return@withContext
        }

        // ROUTE 4: Emergency Local Direct Key Fallback if all cloud edges are offline
        val localKey = vault.getLocalProviderKey("claude")
            .ifEmpty { vault.getLocalProviderKey("openai") }
            .ifEmpty { vault.getLocalProviderKey("gemini") }
        if (localKey.isNotEmpty()) {
            val emgProv = when {
                vault.getLocalProviderKey("claude").isNotEmpty() -> "claude"
                vault.getLocalProviderKey("openai").isNotEmpty() -> "openai"
                else -> "gemini"
            }
            val emgMod = when (emgProv) {
                "claude" -> "claude-haiku-5-5"
                "openai" -> "gpt-6-luna"
                else -> "gemini-3.5-flash-lite"
            }
            if (callDirectProviderFastLaneV12(turnId, emgProv, emgMod, localKey, isVoice, dynamicFooter, question, historyTurns)) {
                return@withContext
            }
        }

        turnCompleted = true
        listener.onError(turnId, "Gagal terhubung ke AI Cloud. Periksa jaringan atau token di Setelan.")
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

internal fun extractDeepAccordionMarkdown(card: JsonObject): String {
    val layers = card["deep_layers"] as? JsonArray
    val byType = layers?.firstOrNull { it.objOrNull?.get("type").strOrNull == "DEEP_ACCORDION" }
    return (byType ?: layers?.firstOrNull()).objOrNull?.get("markdown").strOrNull.orEmpty()
}
