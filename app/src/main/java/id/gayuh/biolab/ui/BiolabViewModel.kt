package id.gayuh.biolab.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import id.gayuh.biolab.data.ActiveCortexRoster
import id.gayuh.biolab.data.AdvancedPhysiologyMetrics
import id.gayuh.biolab.data.AiTextCleaner
import id.gayuh.biolab.data.AndroidPassiveSensors
import id.gayuh.biolab.data.Baseline28Window
import id.gayuh.biolab.data.BiolabLocalStore
import id.gayuh.biolab.data.BiolabSyncRepository
import id.gayuh.biolab.data.ChatTurnUiModel
import id.gayuh.biolab.data.ChatVisualBlock
import id.gayuh.biolab.data.DailyBiometricRow
import id.gayuh.biolab.data.DataOriginMode
import id.gayuh.biolab.data.EcosystemMonitoringSnapshot
import id.gayuh.biolab.data.HardwareKeystoreVault
import id.gayuh.biolab.data.JournalEventRecord
import id.gayuh.biolab.data.LabMarkerRecord
import id.gayuh.biolab.data.LiquidThemeMode
import id.gayuh.biolab.data.LiveAnsweringLlmState
import id.gayuh.biolab.data.LiveWeatherTelemetry
import id.gayuh.biolab.data.MainSegment
import id.gayuh.biolab.data.NativeAppMode
import id.gayuh.biolab.data.NativePdfExporter
import id.gayuh.biolab.data.PassiveAndroidTelemetry
import id.gayuh.biolab.data.PdfDownloadCenterState
import id.gayuh.biolab.data.ScienceEngineF01ToF08
import id.gayuh.biolab.data.ScientificRadarSummary
import id.gayuh.biolab.data.SemanticTone
import id.gayuh.biolab.data.SportSessionRecord
import id.gayuh.biolab.data.SyncProgressState
import id.gayuh.biolab.data.TurnTokenLedgerEntry
import id.gayuh.biolab.data.WebParityExtraBundle
import id.gayuh.biolab.network.BiolabLiveSocketClient
import id.gayuh.biolab.network.BiolabLiveTurnListener
import id.gayuh.biolab.network.WssConnectionState
import id.gayuh.biolab.voice.NativeVoiceController
import id.gayuh.biolab.voice.VoiceOrbMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class BiolabUiState(
    val themeMode: LiquidThemeMode = LiquidThemeMode.PEARL_LIGHT,
    val nativeMode: NativeAppMode = NativeAppMode.DAILY,
    val activeSegment: MainSegment = MainSegment.HARI_INI,
    val preferredModelId: String = "claude-haiku-5-5",
    val liveLlm: LiveAnsweringLlmState = LiveAnsweringLlmState(),
    val unhingedFreeAiMode: Boolean = true,
    val routingOptimizationMsg: String = "",
    val trendRangeDays: Int = 14,
    val selectedTrendMetric: String = "HRV",
    val sportCategoryFilter: String = "semua",
    val dailyRows: List<DailyBiometricRow> = emptyList(),
    val baseline28: Baseline28Window = Baseline28Window(60.0, 56.0, 65.0, 53.0, 51, 55, 7.5, 7.2, 7.8, 80, 90, 23, 29, 9000),
    val advancedPhysiology: AdvancedPhysiologyMetrics = AdvancedPhysiologyMetrics(),
    val scientificRadar: ScientificRadarSummary? = null,
    val sportSessions: List<SportSessionRecord> = emptyList(),
    val selectedSportDetail: SportSessionRecord? = null,
    val journalEvents: List<JournalEventRecord> = emptyList(),
    val labMarkers: List<LabMarkerRecord> = emptyList(),
    val passiveTelemetry: PassiveAndroidTelemetry = PassiveAndroidTelemetry(false, null, false, false),
    val weather: LiveWeatherTelemetry = LiveWeatherTelemetry(),
    val webExtra: WebParityExtraBundle = WebParityExtraBundle(),
    val pdfCenter: PdfDownloadCenterState = PdfDownloadCenterState(),
    val monitoring: EcosystemMonitoringSnapshot = EcosystemMonitoringSnapshot(),
    val syncProgress: SyncProgressState = SyncProgressState(),
    val wssState: WssConnectionState = WssConnectionState.DISCONNECTED,
    val chatTurns: List<ChatTurnUiModel> = emptyList(),
    val showChatSheet: Boolean = false,
    val showVoiceSanctuary: Boolean = false,
    val showVaultDialog: Boolean = false,
    val settingsInitialTab: Int = 0,
    val vaultFeedbackMessage: String = "",
    val simLoadChoice: String = "mod",
    val simSleepChoice: String = "opt"
)

class BiolabViewModel(app: Application) : AndroidViewModel(app), BiolabLiveTurnListener {

    val vault = HardwareKeystoreVault(app)
    private val localStore = BiolabLocalStore(app)
    private val syncRepo = BiolabSyncRepository(vault, localStore)
    private var autoRepairedPhantomModelsOnce = false

    private val _uiState = MutableStateFlow(
        BiolabUiState(
            preferredModelId = vault.preferredModelId,
            liveLlm = buildLiveLlmState(vault.preferredModelId, route = "Siap", generating = false),
            unhingedFreeAiMode = vault.unhingedFreeAiMode,
            syncProgress = SyncProgressState(
                originMode = if (vault.hasEverSyncedLiveGarmin) DataOriginMode.SQLITE_CACHED_REAL else DataOriginMode.UNCONFIGURED_PREVIEW,
                latestSyncId = vault.lastKnownSyncId,
                latestDataDate = vault.lastSyncedDataDate.ifBlank { "Belum tersinkron" },
                lastCheckedWib = vault.lastSyncTimestampWib.ifBlank { "Belum sinkron" },
                stepDetailText = if (vault.hasAuthCredentials()) "Siap menarik data Garmin Cloud" else "Token BioLab belum diisi"
            )
        )
    )
    val uiState: StateFlow<BiolabUiState> = _uiState.asStateFlow()

    val voiceController = NativeVoiceController(
        context = app,
        vault = vault,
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
        localStore.purgeAllLegacyDummyRows()
        reloadLocalDatabase()
        seedNaturalGreeting()
        observeSocketTelemetry()
        if (vault.hasAuthCredentials()) {
            socketClient.connect()
            triggerFullGarminAndCloudSync()
        } else {
            refreshWeatherAndInfrastructure()
        }
    }

    private fun buildLiveLlmState(
        modelId: String,
        route: String,
        generating: Boolean,
        ttfbMs: Long = 0L,
        tokPerSec: Double = 0.0
    ): LiveAnsweringLlmState {
        val prov = AiTextCleaner.providerOfModel(modelId)
        val provLabel = when (prov) {
            "gemini" -> "GOOGLE GEMINI"
            "claude" -> "ANTHROPIC CLAUDE"
            "openai" -> "OPENAI"
            else -> "WORKERS AI FALLBACK"
        }
        val isFallback = modelId.contains("llama", ignoreCase = true) || modelId.startsWith("@cf/", ignoreCase = true)
        return LiveAnsweringLlmState(
            modelId = modelId,
            friendlyName = AiTextCleaner.friendlyModelName(modelId),
            providerLabel = provLabel,
            routeLabel = route,
            isGenerating = generating,
            isFallback = isFallback,
            lastTtfbMs = ttfbMs,
            liveTokPerSec = tokPerSec
        )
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
        val sessions = localStore.getLiveOrFallbackSportSessions()
        val overrides = _uiState.value.webExtra.serverOverrides
        val base = ScienceEngineF01ToF08.compute28DayBaseline(rows)
        val radar = if (rows.isNotEmpty()) {
            ScienceEngineF01ToF08.computeScientificRadar(rows, vault.sleepNeedHours, overrides)
        } else null
        val adv = ScienceEngineF01ToF08.computeAdvancedPhysiology(rows, sessions, overrides)
        val passive = AndroidPassiveSensors.readPassiveTelemetry(getApplication())
        val journals = localStore.getJournalEvents()
        val labs = localStore.getLabMarkers()

        _uiState.update {
            it.copy(
                dailyRows = rows,
                baseline28 = base,
                advancedPhysiology = adv,
                scientificRadar = radar,
                passiveTelemetry = passive,
                sportSessions = sessions,
                journalEvents = journals,
                labMarkers = labs
            )
        }
    }

    private fun seedNaturalGreeting() {
        val hasAuth = vault.hasAuthCredentials() ||
            vault.getLocalProviderKey("gemini").isNotEmpty() ||
            vault.getLocalProviderKey("claude").isNotEmpty() ||
            vault.getLocalProviderKey("openai").isNotEmpty()

        val welcomeTurn = ChatTurnUiModel(
            id = "welcome_v15",
            isUser = false,
            text = if (hasAuth) {
                "Hai Gayuh, mau diskusi apa hari ini?"
            } else {
                "Hubungkan token BioLab atau API key di Setelan untuk mulai ngobrol dan menarik data Garmin aslimu."
            },
            badge = AiTextCleaner.friendlyModelName(vault.preferredModelId),
            tone = if (hasAuth) SemanticTone.RECOVERY else SemanticTone.CONTEXT,
            requiresVaultSetup = !hasAuth
        )
        _uiState.update { it.copy(chatTurns = listOf(welcomeTurn)) }
    }

    private fun observeSocketTelemetry() {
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
                if (st == WssConnectionState.READY) pushDeviceContextToSocket()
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
            put("data_origin", JsonPrimitive(s.syncProgress.originMode.name))
            if (today != null) {
                put("readiness", JsonPrimitive(today.readiness))
                put("hrv_ms", JsonPrimitive(today.hrvMs))
                put("rhr_bpm", JsonPrimitive(today.rhrBpm))
                put("tsb_form", JsonPrimitive(s.advancedPhysiology.tsbForm))
            }
        }
        val sensors = buildJsonObject {
            put("purwokerto_temp_c", JsonPrimitive(s.weather.tempC))
            put("pace_adj_sec_km", JsonPrimitive(s.weather.paceAdjustmentSecPerKm))
        }
        socketClient.syncDeviceContext(s.activeSegment.name.lowercase(), digest, sensors)
    }

    fun selectPreferredModel(modelId: String) {
        vault.preferredModelId = modelId
        _uiState.update {
            it.copy(
                preferredModelId = modelId,
                liveLlm = buildLiveLlmState(modelId, route = "Dipilih", generating = false)
            )
        }
        pushDeviceContextToSocket()
    }

    fun optimizeCloudModelRoutingNow() {
        _uiState.update { it.copy(routingOptimizationMsg = "Menurunkan model ID tidak valid & menaikkan prioritas ${AiTextCleaner.friendlyModelName(vault.preferredModelId)}...") }
        viewModelScope.launch {
            val (_, msg) = syncRepo.repairCloudFrontierModels(_uiState.value.monitoring.frontierModels)
            _uiState.update { it.copy(routingOptimizationMsg = msg) }
            probeMonitoringNow()
        }
    }

    fun resetTokenAndBillingCounters() {
        vault.resetAllTokenAndCostCounters()
        _uiState.update {
            it.copy(
                monitoring = it.monitoring.copy(
                    sessionPromptTokens = 0,
                    sessionCachedTokens = 0,
                    sessionCompletionTokens = 0,
                    total24hPromptTokens = 0,
                    total24hCachedTokens = 0,
                    total24hCompletionTokens = 0,
                    sessionCostUsd = 0.0,
                    cumulativeCostUsd = 0.0
                )
            )
        }
    }

    /**
     * Direct In-App PDF Downloader (Never exits to BioLab Web browser!):
     * 1. Fetches official BioLab Cloud PDF (`getLaporanPdfUnduhan` -> `urlUnduh`).
     * 2. Falls back seamlessly to native vector Android `PdfDocument` if cloud PDF is unavailable/offline.
     * 3. Saves straight to `Downloads/GayuhHealth/` and unlocks 1-tap `Buka PDF` & `Bagikan` inside the app!
     */
    fun downloadPdfInApp(reportId: String) {
        val currentPdf = _uiState.value.pdfCenter
        if (currentPdf.activeDownloadingId != null) return
        val meta = currentPdf.reports.firstOrNull { it.id == reportId }
        val label = meta?.label ?: "Laporan PDF"

        _uiState.update {
            it.copy(
                pdfCenter = it.pdfCenter.copy(
                    activeDownloadingId = reportId,
                    statusMessage = "Mengunduh $label langsung ke perangkat..."
                )
            )
        }

        viewModelScope.launch {
            val (cloudBytes, suggestedName) = syncRepo.downloadOfficialPdfBytes(reportId, _uiState.value.pdfCenter)
            val s = _uiState.value
            val finalBytes = cloudBytes ?: withContext(Dispatchers.Default) {
                NativePdfExporter.buildNativeFallbackPdfBytes(
                    reportId = reportId,
                    reportLabel = label,
                    rows = s.dailyRows,
                    adv = s.advancedPhysiology,
                    sessions = s.sportSessions,
                    labs = s.labMarkers,
                    latestDataDate = s.syncProgress.latestDataDate
                )
            }
            val sourceTag = if (cloudBytes != null) "PDF resmi BioLab Cloud" else "PDF langsung dari cache perangkat"
            val (savedUri, nameOrErr) = withContext(Dispatchers.IO) {
                NativePdfExporter.savePdfBytesToDownloads(getApplication(), suggestedName, finalBytes)
            }

            _uiState.update { st ->
                st.copy(
                    pdfCenter = st.pdfCenter.copy(
                        activeDownloadingId = null,
                        lastDownloadedUriString = savedUri?.toString(),
                        lastDownloadedFileName = if (savedUri != null) nameOrErr else null,
                        statusMessage = if (savedUri != null) {
                            "Tersimpan di Downloads/GayuhHealth/$nameOrErr ($sourceTag)"
                        } else {
                            nameOrErr
                        }
                    )
                )
            }
        }
    }

    fun toggleThemeMode() {
        _uiState.update {
            val next = if (it.themeMode == LiquidThemeMode.PEARL_LIGHT) LiquidThemeMode.PEARL_DARK else LiquidThemeMode.PEARL_LIGHT
            it.copy(
                themeMode = next,
                nativeMode = if (it.nativeMode == NativeAppMode.NIGHT_CIRCADIAN) NativeAppMode.DAILY else it.nativeMode
            )
        }
    }

    fun toggleCircadianNight() {
        _uiState.update {
            val next = if (it.nativeMode == NativeAppMode.NIGHT_CIRCADIAN) NativeAppMode.DAILY else NativeAppMode.NIGHT_CIRCADIAN
            it.copy(nativeMode = next)
        }
    }

    fun toggleUnhingedFreeAiMode() {
        val next = !_uiState.value.unhingedFreeAiMode
        vault.unhingedFreeAiMode = next
        _uiState.update { it.copy(unhingedFreeAiMode = next) }
        pushDeviceContextToSocket()
    }

    fun selectSegment(segment: MainSegment) {
        if (_uiState.value.activeSegment == segment) return
        _uiState.update { it.copy(activeSegment = segment) }
        if (segment == MainSegment.MONITORING) probeMonitoringNow()
        pushDeviceContextToSocket()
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

    fun setChatSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showChatSheet = visible) }
    }

    fun setVoiceSanctuaryVisible(visible: Boolean) {
        _uiState.update { it.copy(showVoiceSanctuary = visible) }
        if (!visible && voiceController.orbMode.value != VoiceOrbMode.IDLE) {
            voiceController.bargeInStop()
        }
    }

    fun setVaultDialogVisible(visible: Boolean, initialTab: Int = 0) {
        _uiState.update {
            it.copy(showVaultDialog = visible, settingsInitialTab = initialTab, vaultFeedbackMessage = "")
        }
    }

    fun refreshLiveWeather() {
        viewModelScope.launch {
            val updated = syncRepo.fetchPurwokertoWeather(_uiState.value.weather)
            _uiState.update { it.copy(weather = updated) }
        }
    }

    fun triggerFullGarminAndCloudSync() {
        if (_uiState.value.syncProgress.isSyncing) return
        _uiState.update {
            it.copy(
                syncProgress = it.syncProgress.copy(
                    isSyncing = true,
                    stepIndex = 1,
                    stepDetailText = "1/4 Memeriksa status sinkronisasi R2...",
                    errorBanner = null
                )
            )
        }

        viewModelScope.launch {
            val res = syncRepo.syncGarminSnapshot(
                currentExtra = _uiState.value.webExtra,
                currentPdfState = _uiState.value.pdfCenter,
                onStepProgress = { step, label ->
                    _uiState.update { st ->
                        st.copy(syncProgress = st.syncProgress.copy(isSyncing = true, stepIndex = step, stepDetailText = label))
                    }
                }
            )
            if (res.extraBundle != null) {
                _uiState.update { it.copy(webExtra = res.extraBundle) }
            }
            if (res.pdfState != null) {
                _uiState.update { it.copy(pdfCenter = res.pdfState) }
            }
            reloadLocalDatabase()

            _uiState.update {
                it.copy(syncProgress = it.syncProgress.copy(stepIndex = 3, stepDetailText = "3/4 Menarik cuaca live Purwokerto..."))
            }
            val freshWeather = syncRepo.fetchPurwokertoWeather(_uiState.value.weather)

            _uiState.update {
                it.copy(syncProgress = it.syncProgress.copy(stepIndex = 4, stepDetailText = "4/4 Memverifikasi Cloud Vault & katalog model..."))
            }
            var freshMon = syncRepo.probeEcosystemMonitoring(
                current = _uiState.value.monitoring,
                wssConnected = _uiState.value.wssState == WssConnectionState.READY,
                wssRttMs = socketClient.rttMs.value,
                wssRttHistory = socketClient.rttHistory.value
            )

            if (!autoRepairedPhantomModelsOnce && freshMon.frontierModels.any { AiTextCleaner.isPhantomInvalidModel(it.modelId) }) {
                autoRepairedPhantomModelsOnce = true
                syncRepo.repairCloudFrontierModels(freshMon.frontierModels)
                freshMon = syncRepo.probeEcosystemMonitoring(
                    current = freshMon,
                    wssConnected = _uiState.value.wssState == WssConnectionState.READY,
                    wssRttMs = socketClient.rttMs.value,
                    wssRttHistory = socketClient.rttHistory.value
                )
            }

            val checkedTime = nowWibHHmm()
            _uiState.update {
                it.copy(
                    weather = freshWeather,
                    monitoring = freshMon,
                    syncProgress = SyncProgressState(
                        originMode = res.originMode,
                        isSyncing = false,
                        stepIndex = 4,
                        totalSteps = 4,
                        stepDetailText = res.statusHeadline,
                        pipelineRunningRemote = res.pipelineRunningRemote,
                        latestSyncId = res.latestSyncId,
                        latestDataDate = res.latestDataDate,
                        lastCheckedWib = checkedTime,
                        errorBanner = res.errorDetail
                    )
                )
            }
        }
    }

    fun triggerRemoteGarminWatchPull() {
        if (!vault.hasAuthCredentials()) {
            setVaultDialogVisible(true, initialTab = 1)
            return
        }
        _uiState.update {
            it.copy(syncProgress = it.syncProgress.copy(isSyncing = true, stepIndex = 1, stepDetailText = "Memicu pipeline Garmin Connect di Cloud..."))
        }
        viewModelScope.launch {
            val (ok, msg) = syncRepo.triggerRemoteGarminRefresh()
            _uiState.update {
                it.copy(
                    syncProgress = it.syncProgress.copy(
                        isSyncing = false,
                        pipelineRunningRemote = ok,
                        stepDetailText = msg,
                        errorBanner = if (ok) null else msg
                    )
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

    fun clearSessionAuditLogs() {
        _uiState.update { it.copy(monitoring = it.monitoring.copy(turnLedger = emptyList())) }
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
        val dt = todayIsoDate()
        localStore.addJournalEvent(dt, category, note, excludeBaseline, auto = false)
        reloadLocalDatabase()
        viewModelScope.launch {
            syncRepo.pushLifeEventToCloud(dt, category, note, excludeBaseline)
        }
    }

    fun deleteJournalEntry(id: Long) {
        localStore.deleteJournalEvent(id)
        reloadLocalDatabase()
    }

    fun addLabMarkerEntry(parameter: String, valueText: String, refRange: String) {
        if (parameter.isBlank() || valueText.isBlank()) return
        val dt = todayIsoDate()
        val cleanRef = refRange.ifBlank { "Input Manual" }
        localStore.addLabMarker(dt, parameter.trim(), valueText.trim(), cleanRef, 65, SemanticTone.RECOVERY)
        reloadLocalDatabase()
        viewModelScope.launch {
            syncRepo.pushHealthRecordToCloud(dt, parameter.trim(), valueText.trim(), cleanRef)
        }
    }

    fun deleteLabEntry(id: Long) {
        localStore.deleteLabMarker(id)
        reloadLocalDatabase()
    }

    fun updateSportSrpe(sessionId: String, rpe: Int) {
        _uiState.update { state ->
            val updatedList = state.sportSessions.map { s -> if (s.id == sessionId) s.copy(srpeRating = rpe) else s }
            val updatedSel = state.selectedSportDetail?.let { if (it.id == sessionId) it.copy(srpeRating = rpe) else it }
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
        _uiState.update { it.copy(vaultFeedbackMessage = "Token tersimpan! Menarik data Garmin asli & mengoptimalkan model AI...") }
        seedNaturalGreeting()
        socketClient.disconnect()
        socketClient.connect()
        triggerFullGarminAndCloudSync()
    }

    fun pushProviderKeyToCloud(provider: String, apiKey: String) {
        if (apiKey.isBlank()) {
            _uiState.update { it.copy(vaultFeedbackMessage = "Masukkan API Key $provider terlebih dahulu") }
            return
        }
        _uiState.update {
            it.copy(vaultFeedbackMessage = "Menguji koneksi live ${provider.uppercase()} & mengaktifkan Direct Fast-Lane...")
        }
        viewModelScope.launch {
            val report = syncRepo.verifyAndPushProviderApiKey(provider, apiKey)
            _uiState.update { it.copy(vaultFeedbackMessage = report.summary) }
            seedNaturalGreeting()
            probeMonitoringNow()
        }
    }

    fun runFullCloudSelfTest() {
        _uiState.update { it.copy(vaultFeedbackMessage = "Menjalankan verifikasi otomatis BioLab & Cloud Vault...") }
        viewModelScope.launch {
            val report = syncRepo.runFullEndToEndCloudVerification()
            _uiState.update { it.copy(vaultFeedbackMessage = report) }
            probeMonitoringNow()
        }
    }

    fun submitChatQuestion(rawQuestion: String, source: String = "text") {
        val q = rawQuestion.trim()
        if (q.isEmpty()) return

        if (source == "voice") {
            voiceController.markThinkingStarted()
        }

        val chosenModel = _uiState.value.preferredModelId
        val turnId = "turn_${System.currentTimeMillis()}"
        val userMsg = ChatTurnUiModel(id = "${turnId}_u", isUser = true, text = q)
        val assistantPlaceholder = ChatTurnUiModel(
            id = turnId,
            isUser = false,
            text = "",
            badge = AiTextCleaner.friendlyModelName(chosenModel),
            leadModelUsed = chosenModel,
            tone = SemanticTone.SPORT,
            isStreaming = true
        )

        val priorHistory = _uiState.value.chatTurns
        _uiState.update {
            it.copy(
                liveLlm = buildLiveLlmState(chosenModel, route = "Menghubungi...", generating = true),
                showChatSheet = (source == "text" && !it.showVoiceSanctuary) || it.showChatSheet,
                chatTurns = it.chatTurns + userMsg + assistantPlaceholder
            )
        }

        val s = _uiState.value
        val today = s.dailyRows.lastOrNull()
        val compactHealthCtx = if (AiTextCleaner.isHealthOrSportRelatedQuery(q) && today != null) {
            "Data ${today.date}: Kesiapan ${today.readiness}, HRV ${today.hrvMs} ms, RHR ${today.rhrBpm} bpm, TSB Form ${s.advancedPhysiology.tsbForm}, Cuaca ${s.weather.tempC}C"
        } else null

        socketClient.askQuestion(
            turnId = turnId,
            question = q,
            source = source,
            segment = s.activeSegment.name.lowercase(),
            historyTurns = priorHistory,
            compactHealthContextIfRelevant = compactHealthCtx
        )
    }

    override fun onRosterUpdated(roster: ActiveCortexRoster) {
        _uiState.update { it.copy(monitoring = it.monitoring.copy(activeRoster = roster)) }
    }

    override fun onTurnAck(turnId: String, traceId: String, streamModel: String, routeLabel: String, ttfbMs: Long) {
        val friendly = AiTextCleaner.friendlyModelName(streamModel)
        _uiState.update { state ->
            state.copy(
                liveLlm = buildLiveLlmState(streamModel, route = routeLabel, generating = true, ttfbMs = ttfbMs),
                monitoring = state.monitoring.copy(
                    lastTurnTtfbMs = ttfbMs,
                    activeRoster = state.monitoring.activeRoster.copy(leadModel = streamModel)
                ),
                chatTurns = state.chatTurns.map { t ->
                    if (t.id == turnId) t.copy(badge = friendly, routeTag = routeLabel, leadModelUsed = streamModel) else t
                }
            )
        }
    }

    override fun onTokenDelta(turnId: String, cleanedFullTextSoFar: String, liveTokPerSec: Double) {
        _uiState.update { state ->
            state.copy(
                liveLlm = state.liveLlm.copy(isGenerating = true, liveTokPerSec = liveTokPerSec),
                monitoring = state.monitoring.copy(liveStreamTokensPerSec = liveTokPerSec),
                chatTurns = state.chatTurns.map { t ->
                    if (t.id == turnId) t.copy(text = cleanedFullTextSoFar, isStreaming = true) else t
                }
            )
        }
    }

    override fun onTtsSentence(turnId: String, index: Int, sentence: String) {
        if (!voiceController.ttsMuted.value) {
            voiceController.enqueueTtsSentence(sentence, index)
        }
    }

    override fun onTurnDone(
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
        loggedContextEvent: String?
    ) {
        voiceController.markTurnFinishedIfSilent()
        if (!loggedContextEvent.isNullOrBlank()) {
            localStore.addJournalEvent(todayIsoDate(), "Konteks Percakapan", loggedContextEvent, false, auto = true)
            reloadLocalDatabase()
        }
        val turnCostUsd = AiTextCleaner.computeModelCostUsd(leadModel, promptTokens, completionTokens, cachedPromptTokens)
        val friendly = AiTextCleaner.friendlyModelName(leadModel)

        _uiState.update { state ->
            val newEntry = TurnTokenLedgerEntry(
                id = "local_$turnId",
                timestampWib = nowWibHHmm(),
                traceId = turnId.takeLast(10),
                leadModel = leadModel,
                criticModel = routeLabel,
                promptTokens = promptTokens,
                completionTokens = completionTokens,
                totalTokens = promptTokens + completionTokens,
                tokensPerSec = tokPerSec,
                latencyMs = latencyMs,
                status = "VERIFIED",
                verified = true,
                summary = fullAnswer.take(90),
                costUsd = turnCostUsd,
                cachedTokens = cachedPromptTokens
            )
            state.copy(
                liveLlm = buildLiveLlmState(
                    modelId = leadModel,
                    route = routeLabel,
                    generating = false,
                    ttfbMs = latencyMs,
                    tokPerSec = tokPerSec
                ),
                monitoring = state.monitoring.copy(
                    sessionPromptTokens = state.monitoring.sessionPromptTokens + promptTokens,
                    sessionCachedTokens = state.monitoring.sessionCachedTokens + cachedPromptTokens,
                    sessionCompletionTokens = state.monitoring.sessionCompletionTokens + completionTokens,
                    total24hPromptTokens = vault.total24hPromptTokens,
                    total24hCachedTokens = vault.total24hCachedTokens,
                    total24hCompletionTokens = vault.total24hCompletionTokens,
                    sessionCostUsd = state.monitoring.sessionCostUsd + turnCostUsd,
                    cumulativeCostUsd = vault.totalCumulativeCostUsdMicros / 1_000_000.0,
                    liveStreamTokensPerSec = tokPerSec,
                    activeRoster = state.monitoring.activeRoster.copy(leadModel = leadModel),
                    turnLedger = (listOf(newEntry) + state.monitoring.turnLedger).take(16)
                ),
                chatTurns = state.chatTurns.map { t ->
                    if (t.id == turnId) {
                        t.copy(
                            text = fullAnswer,
                            ttsPlain = ttsSummary,
                            badge = friendly,
                            routeTag = routeLabel,
                            isStreaming = false,
                            leadModelUsed = leadModel,
                            promptTokensEst = promptTokens,
                            cachedTokensEst = cachedPromptTokens,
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
                chatTurns = state.chatTurns.map { t ->
                    if (t.id == turnId) {
                        t.copy(
                            text = if (!correctedAnswer.isNullOrBlank()) correctedAnswer else t.text,
                            tone = tone,
                            criticModelUsed = criticModel
                        )
                    } else t
                }
            )
        }
    }

    override fun onVaultSetupRequired(turnId: String, message: String) {
        voiceController.markTurnFinishedIfSilent()
        _uiState.update { state ->
            state.copy(
                liveLlm = state.liveLlm.copy(isGenerating = false, routeLabel = "Butuh Token"),
                chatTurns = state.chatTurns.map { t ->
                    if (t.id == turnId) {
                        t.copy(
                            text = message,
                            badge = "Perlu Setup",
                            tone = SemanticTone.CONTEXT,
                            isStreaming = false,
                            requiresVaultSetup = true
                        )
                    } else t
                }
            )
        }
    }

    override fun onInterrupted(turnId: String?) {
        voiceController.bargeInStop()
        _uiState.update { it.copy(liveLlm = it.liveLlm.copy(isGenerating = false, routeLabel = "Dihentikan")) }
    }

    override fun onError(turnId: String?, message: String) {
        voiceController.markTurnFinishedIfSilent()
        _uiState.update { state ->
            state.copy(
                liveLlm = state.liveLlm.copy(isGenerating = false, routeLabel = "Gangguan"),
                chatTurns = state.chatTurns.map { t ->
                    if (t.id == turnId) {
                        t.copy(
                            text = message,
                            badge = "Info Koneksi",
                            tone = SemanticTone.ALERT,
                            isStreaming = false
                        )
                    } else t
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
