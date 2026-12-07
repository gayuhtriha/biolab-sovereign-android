package id.gayuh.biolab.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import id.gayuh.biolab.data.ActiveCortexRoster
import id.gayuh.biolab.data.AndroidPassiveSensors
import id.gayuh.biolab.data.Baseline28Window
import id.gayuh.biolab.data.BiolabLocalStore
import id.gayuh.biolab.data.BiolabSyncRepository
import id.gayuh.biolab.data.ChatTurnUiModel
import id.gayuh.biolab.data.ChatVisualBlock
import id.gayuh.biolab.data.CorrelationItem
import id.gayuh.biolab.data.DailyBiometricRow
import id.gayuh.biolab.data.EcosystemMonitoringSnapshot
import id.gayuh.biolab.data.HardwareKeystoreVault
import id.gayuh.biolab.data.JournalEventRecord
import id.gayuh.biolab.data.LabMarkerRecord
import id.gayuh.biolab.data.LiquidThemeMode
import id.gayuh.biolab.data.LiveWeatherTelemetry
import id.gayuh.biolab.data.MainSegment
import id.gayuh.biolab.data.NativeAppMode
import id.gayuh.biolab.data.PassiveAndroidTelemetry
import id.gayuh.biolab.data.ScienceEngineF01ToF08
import id.gayuh.biolab.data.ScientificRadarSummary
import id.gayuh.biolab.data.SemanticTone
import id.gayuh.biolab.data.SportSessionRecord
import id.gayuh.biolab.data.TurnTokenLedgerEntry
import id.gayuh.biolab.data.WeatherCondition
import id.gayuh.biolab.data.WebParityExtraBundle
import id.gayuh.biolab.network.BiolabLiveSocketClient
import id.gayuh.biolab.network.BiolabLiveTurnListener
import id.gayuh.biolab.network.WssConnectionState
import id.gayuh.biolab.voice.NativeVoiceController
import id.gayuh.biolab.voice.VoiceOrbMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class BiolabUiState(
    val themeMode: LiquidThemeMode = LiquidThemeMode.PEARL_DARK,
    val nativeMode: NativeAppMode = NativeAppMode.DAILY,
    val activeSegment: MainSegment = MainSegment.HARI_INI,
    val readinessLensIndex: Int = 0, // 0: Prima, 1: Fokus, 2: Pemulihan
    val trendRangeDays: Int = 14,    // 7 | 14 | 28
    val selectedTrendMetric: String = "HRV", // HRV | RHR | TIDUR | LANGKAH | STRES | BB
    val sportCategoryFilter: String = "semua", // semua | lari | tenis
    val dailyRows: List<DailyBiometricRow> = emptyList(),
    val baseline28: Baseline28Window = Baseline28Window(61.0, 58.0, 65.0, 53.5, 52, 55, 7.5, 7.2, 7.8, 80, 90, 23, 29, 9340),
    val scientificRadar: ScientificRadarSummary? = null,
    val sportSessions: List<SportSessionRecord> = emptyList(),
    val selectedSportDetail: SportSessionRecord? = null,
    val journalEvents: List<JournalEventRecord> = emptyList(),
    val labMarkers: List<LabMarkerRecord> = emptyList(),
    val n1ComplianceDays: Int = 5,
    val passiveTelemetry: PassiveAndroidTelemetry = PassiveAndroidTelemetry(false, "22:34", false, false),
    val weather: LiveWeatherTelemetry = LiveWeatherTelemetry(),
    val webExtra: WebParityExtraBundle = WebParityExtraBundle(),
    val monitoring: EcosystemMonitoringSnapshot = EcosystemMonitoringSnapshot(),
    val syncStatusText: String = "Sync #93 · Garmin FR965 & SQLite WAL",
    val isSyncing: Boolean = false,
    val wssState: WssConnectionState = WssConnectionState.DISCONNECTED,
    val chatTurns: List<ChatTurnUiModel> = emptyList(),
    val showVoiceSanctuary: Boolean = false,
    val showVaultDialog: Boolean = false,
    val simLoadChoice: String = "mod",
    val simSleepChoice: String = "opt"
)

class BiolabViewModel(app: Application) : AndroidViewModel(app), BiolabLiveTurnListener {

    val vault = HardwareKeystoreVault(app)
    private val localStore = BiolabLocalStore(app)
    private val syncRepo = BiolabSyncRepository(vault, localStore)

    private val _uiState = MutableStateFlow(BiolabUiState())
    val uiState: StateFlow<BiolabUiState> = _uiState.asStateFlow()

    val voiceController = NativeVoiceController(
        context = app,
        onFinalSpokenTranscript = { spoken -> submitChatQuestion(spoken, source = "voice") },
        onBargeInTriggered = { socketClient.sendBargeIn() }
    )

    val socketClient = BiolabLiveSocketClient(
        httpClient = syncRepo.httpClient,
        vault = vault,
        scope = viewModelScope,
        listener = this
    )

    init {
        reloadLocalDatabase()
        seedInitialConversation()
        observeSocketAndVoiceTelemetry()
        socketClient.connect()
        refreshWeatherAndInfrastructure()
    }

    private fun nowWibHHmm(): String {
        val sdf = SimpleDateFormat("HH:mm 'WIB'", Locale("id", "ID"))
        sdf.timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        return sdf.format(Date())
    }

    private fun todayIsoDate(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        return sdf.format(Date())
    }

    private fun reloadLocalDatabase() {
        val rows = localStore.getAllDailyRows()
        val base = ScienceEngineF01ToF08.compute28DayBaseline(rows)
        val radar = ScienceEngineF01ToF08.computeScientificRadar(rows, vault.sleepNeedHours)
        val passive = AndroidPassiveSensors.readPassiveTelemetry(getApplication())
        val sessions = localStore.getCuratedSportSessions()
        val journals = localStore.getJournalEvents()
        val labs = localStore.getLabMarkers()

        _uiState.update {
            it.copy(
                dailyRows = rows,
                baseline28 = base,
                scientificRadar = radar,
                passiveTelemetry = passive,
                sportSessions = sessions,
                journalEvents = journals,
                labMarkers = labs
            )
        }
    }

    private fun seedInitialConversation() {
        val welcomeTurn = ChatTurnUiModel(
            id = "welcome_3cortex",
            isUser = false,
            text = "Kesiapanmu hari ini 88 (Prima): HRV malam 64 ms (+3 ms di atas median 28H), RHR tenang 53 bpm, dan hutang tidur 0,21 jam. Jendela emas lari aerobik atau tenis sore terbuka lebar; cuaca Purwokerto dipantau aktif dengan kompensasi HR drift.",
            ttsPlain = "Kesiapanmu hari ini delapan puluh delapan Prima. HRV malam enam puluh empat milidetik dan detak istirahat lima puluh tiga bpm.",
            badge = "3-Cortex Direct",
            tone = SemanticTone.RECOVERY,
            visualBlock = ChatVisualBlock.CorrelationBars(
                title = "Pengungkit Pemulihan Terkuatmu (28 Hari)",
                sampleLabel = "FR965 + SQLite WAL",
                items = listOf(
                    CorrelationItem("Stop Kafein < 14.00 WIB", "r = +0,62", 78, true, "HRV malam naik rata-rata +4,1 ms"),
                    CorrelationItem("Layar POCO F6 Mati < 22.40", "r = +0,54", 71, true, "Latensi tidur 11 menit"),
                    CorrelationItem("Tenis Selesai < 21.00 WIB", "r = +0,49", 65, true, "RHR H+1 tetap <= 53 bpm")
                )
            ),
            followUps = listOf(
                "Apakah aman sesi tenis malam ini?",
                "Koreksi pace lari dengan suhu Purwokerto",
                "Cek pemakaian token & status Supabase"
            ),
            councilBadge = "gemini-2.5-pro · claude-sonnet-4",
            leadModelUsed = "gemini-2.5-pro",
            criticModelUsed = "claude-sonnet-4-20250514",
            promptTokensEst = 1840,
            completionTokensEst = 620
        )
        _uiState.update { it.copy(chatTurns = listOf(welcomeTurn)) }
    }

    private fun observeSocketAndVoiceTelemetry() {
        viewModelScope.launch {
            socketClient.connectionState.collect { st ->
                _uiState.update { state ->
                    state.copy(
                        wssState = st,
                        monitoring = state.monitoring.copy(
                            cloudflare = state.monitoring.cloudflare.copy(
                                wssConnected = st == WssConnectionState.READY
                            )
                        )
                    )
                }
                if (st == WssConnectionState.READY) {
                    pushDeviceContextToSocket()
                }
            }
        }
        viewModelScope.launch {
            socketClient.rttMs.collect { rtt ->
                _uiState.update { state ->
                    state.copy(
                        monitoring = state.monitoring.copy(
                            cloudflare = state.monitoring.cloudflare.copy(
                                wssRttMs = rtt,
                                wssRttHistory = socketClient.rttHistory.value
                            )
                        )
                    )
                }
            }
        }
    }

    private fun pushDeviceContextToSocket() {
        val s = _uiState.value
        val today = s.dailyRows.lastOrNull()
        val digest = buildJsonObject {
            put("readiness", JsonPrimitive(today?.readiness ?: 88))
            put("hrv_ms", JsonPrimitive(today?.hrvMs ?: 64.0))
            put("rhr_bpm", JsonPrimitive(today?.rhrBpm ?: 53))
            put("acwr_uncoupled", JsonPrimitive(s.scientificRadar?.f06UncoupledAcwr ?: 1.04))
            put("sleep_debt_h", JsonPrimitive(s.scientificRadar?.f03ExponentialSleepDebtHours ?: 0.21))
        }
        val sensors = buildJsonObject {
            put("screen_off_wib", JsonPrimitive(s.passiveTelemetry.lastNightScreenOffWib))
            put("purwokerto_temp_c", JsonPrimitive(s.weather.tempC))
            put("purwokerto_rh_pct", JsonPrimitive(s.weather.humidityPct))
            put("hr_drift_comp_bpm", JsonPrimitive(s.weather.hrDriftCorrectionBpm))
        }
        socketClient.syncDeviceContext(s.activeSegment.name.lowercase(), digest, sensors)
    }

    fun setThemeMode(mode: LiquidThemeMode) {
        _uiState.update {
            it.copy(
                themeMode = mode,
                nativeMode = if (it.nativeMode == NativeAppMode.NIGHT_CIRCADIAN) NativeAppMode.DAILY else it.nativeMode
            )
        }
    }

    fun setNativeMode(mode: NativeAppMode) {
        _uiState.update { it.copy(nativeMode = mode) }
    }

    fun selectSegment(segment: MainSegment) {
        _uiState.update { it.copy(activeSegment = segment) }
        if (segment == MainSegment.MONITORING) {
            probeMonitoringNow()
        }
        pushDeviceContextToSocket()
    }

    fun setReadinessLens(index: Int) {
        _uiState.update { it.copy(readinessLensIndex = index.coerceIn(0, 2)) }
    }

    fun setTrendRange(days: Int) {
        _uiState.update { it.copy(trendRangeDays = days) }
    }

    fun setSelectedTrendMetric(metric: String) {
        _uiState.update { it.copy(selectedTrendMetric = metric) }
    }

    fun setSportCategoryFilter(filter: String) {
        _uiState.update { it.copy(sportCategoryFilter = filter) }
    }

    fun openSportDetail(session: SportSessionRecord?) {
        _uiState.update { it.copy(selectedSportDetail = session) }
    }

    fun updateSimulatorChoices(load: String, sleep: String) {
        _uiState.update { it.copy(simLoadChoice = load, simSleepChoice = sleep) }
    }

    fun setVoiceSanctuaryVisible(visible: Boolean) {
        _uiState.update { it.copy(showVoiceSanctuary = visible) }
        if (!visible && voiceController.orbMode.value != VoiceOrbMode.IDLE) {
            voiceController.bargeInStop()
        }
    }

    fun setVaultDialogVisible(visible: Boolean) {
        _uiState.update { it.copy(showVaultDialog = visible) }
    }

    fun previewWeatherCondition(condition: WeatherCondition) {
        _uiState.update { state ->
            val (temp, rh, label) = when (condition) {
                WeatherCondition.CERAH_BERAWAN -> Triple(28.4, 76, "Cerah Berawan Purwokerto")
                WeatherCondition.PANAS_TERIK -> Triple(32.6, 81, "Panas Terik Tropis")
                WeatherCondition.HUJAN_TROPIS -> Triple(24.8, 92, "Hujan Tropis Banyumas")
                WeatherCondition.MALAM_SEJUK -> Triple(23.2, 84, "Malam Sejuk Purwokerto")
            }
            val drift = AndroidPassiveSensors.computeHeatHrCorrectionBpm(temp, rh)
            state.copy(
                weather = state.weather.copy(
                    condition = condition,
                    conditionLabel = label,
                    tempC = temp,
                    feelsLikeHeatIndexC = temp + 2.6,
                    humidityPct = rh,
                    hrDriftCorrectionBpm = drift,
                    efWeatherAdjustedNote = "Koreksi termal FP-03 aktif: kompensasi $drift bpm pada suhu ${"%.1f".format(temp)}°C & RH $rh%"
                )
            )
        }
    }

    fun refreshLiveWeather() {
        viewModelScope.launch {
            val updated = syncRepo.fetchPurwokertoWeather(_uiState.value.weather)
            _uiState.update { it.copy(weather = updated) }
        }
    }

    fun triggerFullGarminAndCloudSync() {
        if (_uiState.value.isSyncing) return
        _uiState.update { it.copy(isSyncing = true, syncStatusText = "Menyinkronkan Garmin & Cloud...") }
        viewModelScope.launch {
            val res = syncRepo.syncGarminSnapshot(_uiState.value.webExtra)
            reloadLocalDatabase()
            val freshWeather = syncRepo.fetchPurwokertoWeather(_uiState.value.weather)
            val freshMon = syncRepo.probeEcosystemMonitoring(
                current = _uiState.value.monitoring,
                wssConnected = _uiState.value.wssState == WssConnectionState.READY,
                wssRttMs = socketClient.rttMs.value,
                wssRttHistory = socketClient.rttHistory.value
            )
            _uiState.update {
                it.copy(
                    isSyncing = false,
                    syncStatusText = res.syncLabel,
                    webExtra = res.extraBundle ?: it.webExtra,
                    weather = freshWeather,
                    monitoring = freshMon
                )
            }
        }
    }

    fun probeMonitoringNow() {
        _uiState.update { it.copy(monitoring = it.monitoring.copy(isProbing = true)) }
        viewModelScope.launch {
            val updated = syncRepo.probeEcosystemMonitoring(
                current = _uiState.value.monitoring,
                wssConnected = _uiState.value.wssState == WssConnectionState.READY,
                wssRttMs = socketClient.rttMs.value,
                wssRttHistory = socketClient.rttHistory.value
            )
            _uiState.update { it.copy(monitoring = updated) }
        }
    }

    private fun refreshWeatherAndInfrastructure() {
        viewModelScope.launch {
            val w = syncRepo.fetchPurwokertoWeather(_uiState.value.weather)
            _uiState.update { it.copy(weather = w) }
            val mon = syncRepo.probeEcosystemMonitoring(
                current = _uiState.value.monitoring,
                wssConnected = _uiState.value.wssState == WssConnectionState.READY,
                wssRttMs = socketClient.rttMs.value,
                wssRttHistory = socketClient.rttHistory.value
            )
            _uiState.update { it.copy(monitoring = mon) }
        }
    }

    fun logQuickJournalPreset(category: String, note: String, excludeBaseline: Boolean) {
        localStore.addJournalEvent(todayIsoDate(), category, note, excludeBaseline, auto = false)
        reloadLocalDatabase()
    }

    fun incrementN1Compliance() {
        _uiState.update { state ->
            val next = (state.n1ComplianceDays + 1).coerceAtMost(7)
            localStore.addJournalEvent(todayIsoDate(), "Uji Mandiri N=1", "Kepatuhan stop kafein <14.00 WIB hari $next/7", false, false)
            state.copy(n1ComplianceDays = next, journalEvents = localStore.getJournalEvents())
        }
    }

    fun addLabMarkerEntry(parameter: String, valueText: String, refRange: String) {
        if (parameter.isBlank() || valueText.isBlank()) return
        localStore.addLabMarker(todayIsoDate(), parameter.trim(), valueText.trim(), refRange.ifBlank { "Panel MCU Pribadi" }, 65, SemanticTone.RECOVERY)
        reloadLocalDatabase()
    }

    fun updateSportSrpe(sessionId: String, rpe: Int) {
        _uiState.update { state ->
            val updatedList = state.sportSessions.map { s ->
                if (s.id == sessionId) s.copy(srpeRating = rpe) else s
            }
            val updatedSel = state.selectedSportDetail?.let {
                if (it.id == sessionId) it.copy(srpeRating = rpe) else it
            }
            state.copy(sportSessions = updatedList, selectedSportDetail = updatedSel)
        }
    }

    fun saveVaultCredentials(
        nexusUrl: String,
        biolabUrl: String,
        syncToken: String,
        hmacSecret: String
    ) {
        vault.nexusBaseUrl = nexusUrl
        vault.biolabWebUrl = biolabUrl
        vault.biolabSyncToken = syncToken
        vault.deviceHmacSecret = hmacSecret
        _uiState.update { it.copy(showVaultDialog = false) }
        socketClient.disconnect()
        socketClient.connect()
        probeMonitoringNow()
    }

    fun submitChatQuestion(rawQuestion: String, source: String = "text") {
        val q = rawQuestion.trim()
        if (q.isEmpty()) return

        val turnId = "turn_${System.currentTimeMillis()}"
        val userMsg = ChatTurnUiModel(id = "${turnId}_u", isUser = true, text = q)
        val assistantPlaceholder = ChatTurnUiModel(
            id = turnId,
            isUser = false,
            text = "",
            badge = "Streaming WSS...",
            tone = SemanticTone.SPORT,
            isStreaming = true
        )

        _uiState.update {
            it.copy(chatTurns = it.chatTurns + userMsg + assistantPlaceholder)
        }

        val s = _uiState.value
        val today = s.dailyRows.lastOrNull()
        val extraCtx = "Kesiapan=${today?.readiness ?: 88}, HRV=${today?.hrvMs ?: 64.0}ms, RHR=${today?.rhrBpm ?: 53}bpm, " +
            "ACWR=${s.scientificRadar?.f06UncoupledAcwr ?: 1.04}, CuacaPurwokerto=${s.weather.tempC}C (HR drift ${s.weather.hrDriftCorrectionBpm}bpm)"

        socketClient.askQuestion(
            turnId = turnId,
            question = q,
            source = source,
            segment = s.activeSegment.name.lowercase(),
            extraContext = extraCtx
        )
    }

    // ========================================================================
    // Full-Duplex WebSocket Turn Callbacks (Live UI + Token/Model Monitoring!)
    // ========================================================================

    override fun onRosterUpdated(roster: ActiveCortexRoster) {
        _uiState.update {
            it.copy(monitoring = it.monitoring.copy(activeRoster = roster))
        }
    }

    override fun onTurnAck(turnId: String, traceId: String, streamModel: String, ttfbMs: Long) {
        _uiState.update { state ->
            state.copy(
                monitoring = state.monitoring.copy(
                    lastTurnTtfbMs = ttfbMs,
                    activeRoster = state.monitoring.activeRoster.copy(leadModel = streamModel)
                ),
                chatTurns = state.chatTurns.map { t ->
                    if (t.id == turnId) t.copy(badge = streamModel, leadModelUsed = streamModel) else t
                }
            )
        }
    }

    override fun onTokenDelta(turnId: String, delta: String, liveTokPerSec: Double) {
        _uiState.update { state ->
            state.copy(
                monitoring = state.monitoring.copy(liveStreamTokensPerSec = liveTokPerSec),
                chatTurns = state.chatTurns.map { t ->
                    if (t.id == turnId) t.copy(text = t.text + delta, isStreaming = true) else t
                }
            )
        }
    }

    override fun onTtsSentence(turnId: String, index: Int, sentence: String) {
        if (_uiState.value.showVoiceSanctuary || !_uiState.value.chatTurns.any { it.id == "${turnId}_u" }) {
            voiceController.enqueueTtsSentence(sentence, index)
        } else if (!voiceController.ttsMuted.value) {
            voiceController.enqueueTtsSentence(sentence, index)
        }
    }

    override fun onTurnDone(
        turnId: String,
        fullAnswer: String,
        ttsSummary: String,
        leadModel: String,
        promptTokens: Int,
        completionTokens: Int,
        tokPerSec: Double,
        latencyMs: Long
    ) {
        _uiState.update { state ->
            val newEntry = TurnTokenLedgerEntry(
                id = "local_$turnId",
                timestampWib = nowWibHHmm(),
                traceId = turnId.takeLast(10),
                leadModel = leadModel,
                criticModel = state.monitoring.activeRoster.criticModel,
                promptTokens = promptTokens,
                completionTokens = completionTokens,
                totalTokens = promptTokens + completionTokens,
                tokensPerSec = tokPerSec,
                latencyMs = latencyMs,
                status = "OK",
                verified = true,
                summary = fullAnswer.take(110)
            )
            state.copy(
                monitoring = state.monitoring.copy(
                    sessionPromptTokens = state.monitoring.sessionPromptTokens + promptTokens,
                    sessionCompletionTokens = state.monitoring.sessionCompletionTokens + completionTokens,
                    total24hPromptTokens = vault.total24hPromptTokens,
                    total24hCompletionTokens = vault.total24hCompletionTokens,
                    liveStreamTokensPerSec = tokPerSec,
                    turnLedger = (listOf(newEntry) + state.monitoring.turnLedger).take(20)
                ),
                chatTurns = state.chatTurns.map { t ->
                    if (t.id == turnId) {
                        t.copy(
                            text = if (fullAnswer.isNotBlank()) fullAnswer else t.text,
                            ttsPlain = ttsSummary,
                            isStreaming = false,
                            leadModelUsed = leadModel,
                            promptTokensEst = promptTokens,
                            completionTokensEst = completionTokens
                        )
                    } else t
                }
            )
        }
    }

    override fun onVisualAndAudit(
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
    ) {
        _uiState.update { state ->
            state.copy(
                monitoring = state.monitoring.copy(
                    activeRoster = state.monitoring.activeRoster.copy(criticModel = criticModel),
                    turnLedger = state.monitoring.turnLedger.map { led ->
                        if (led.id == "local_$turnId") led.copy(criticModel = criticModel, verified = verified) else led
                    }
                ),
                chatTurns = state.chatTurns.map { t ->
                    if (t.id == turnId) {
                        t.copy(
                            text = if (!correctedAnswer.isNullOrBlank()) correctedAnswer else t.text,
                            tone = tone,
                            badge = badge,
                            visualBlock = visualBlock ?: t.visualBlock,
                            followUps = followUps.ifEmpty { t.followUps },
                            councilBadge = councilBadge,
                            criticModelUsed = criticModel,
                            isStreaming = false
                        )
                    } else t
                }
            )
        }
    }

    override fun onInterrupted(turnId: String?) {
        _uiState.update { state ->
            state.copy(
                chatTurns = state.chatTurns.map { t ->
                    if (t.isStreaming) t.copy(isStreaming = false, badge = "Diinterupsi Barge-In") else t
                }
            )
        }
    }

    override fun onError(turnId: String?, message: String) {
        _uiState.update { state ->
            state.copy(
                chatTurns = state.chatTurns.map { t ->
                    if (t.id == turnId) t.copy(isStreaming = false, text = if (t.text.isBlank()) message else t.text) else t
                }
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        socketClient.disconnect()
        voiceController.release()
    }
}
