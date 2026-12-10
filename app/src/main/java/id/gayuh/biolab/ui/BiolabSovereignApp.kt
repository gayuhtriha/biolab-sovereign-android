package id.gayuh.biolab.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import id.gayuh.biolab.data.AiTextCleaner
import id.gayuh.biolab.data.ChatTurnUiModel
import id.gayuh.biolab.data.DataOriginMode
import id.gayuh.biolab.data.Fmt
import id.gayuh.biolab.data.LabMcuExtractedDraft
import id.gayuh.biolab.data.LiveAnsweringLlmState
import id.gayuh.biolab.data.MainSegment
import id.gayuh.biolab.data.NativeAppMode
import id.gayuh.biolab.data.ProviderTokenQuota
import id.gayuh.biolab.data.ScienceEngineF01ToF08
import id.gayuh.biolab.data.SemanticTone
import id.gayuh.biolab.data.SportSessionRecord
import id.gayuh.biolab.data.SyncProgressState
import id.gayuh.biolab.network.WssConnectionState
import id.gayuh.biolab.ui.components.AerobicPmcAndLoadCard
import id.gayuh.biolab.ui.components.AnimatedWeatherSystemCard
import id.gayuh.biolab.ui.components.AutonomicAndSleepArchitectureCard
import id.gayuh.biolab.ui.components.BaselinePositionTile
import id.gayuh.biolab.ui.components.ChatVisualBlockCard
import id.gayuh.biolab.ui.components.FormattedAiMessageText
import id.gayuh.biolab.ui.components.GayuhHealthV17HomeWawasanAndParitySection
import id.gayuh.biolab.ui.components.GpsRouteVectorCard
import id.gayuh.biolab.ui.components.LiquidBrandEmblem
import id.gayuh.biolab.ui.components.MonitoringDashboardTab
import id.gayuh.biolab.ui.components.ScrubbableTrendChart120fps
import id.gayuh.biolab.ui.components.SportInsightCard
import id.gayuh.biolab.ui.components.WebParityHeartRateMatrixCard
import id.gayuh.biolab.ui.shader.LiquidPearlHeroOrb
import id.gayuh.biolab.ui.shader.MinimalWaveformVoiceButton
import id.gayuh.biolab.ui.theme.FluidSlidingSegmentBar
import id.gayuh.biolab.ui.theme.GlassCard
import id.gayuh.biolab.ui.theme.LiquidPearlTheme
import id.gayuh.biolab.ui.theme.LiquidSpringDrawer
import id.gayuh.biolab.ui.theme.LocalLiquidPalette
import id.gayuh.biolab.ui.theme.UiPill
import id.gayuh.biolab.ui.theme.WhisperBox
import id.gayuh.biolab.ui.theme.liquidBounceClick
import id.gayuh.biolab.ui.theme.toneColor
import id.gayuh.biolab.voice.TtsSpeakerOption
import id.gayuh.biolab.voice.VoiceOrbMode
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

private val QUICK_MODELS = listOf(
    "auto" to "Otomatis · 3-Cortex",
    "claude-haiku-5-5" to "Claude Haiku 5.5",
    "gpt-6-luna" to "GPT-6 Luna",
    "gemini-3.5-flash-lite" to "Gemini 3.5 Lite",
    "claude-sonnet-5-5" to "Claude Sonnet 5.5",
    "gpt-6.2-sol" to "GPT-6.2 Sol",
    "council" to "Sidang 3-Cortex"
)

@Composable
fun BiolabSovereignApp(
    viewModel: BiolabViewModel,
    onRequestVoiceMic: () -> Unit,
    onAuthenticateBiometricVault: () -> Unit,
    onOpenUsageStatsSettings: () -> Unit,
    onOpenExternalUrl: (String) -> Unit,
    onOpenDownloadedPdf: (String) -> Unit,
    onShareDownloadedPdf: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val voiceMode by viewModel.voiceController.orbMode.collectAsState()
    val voiceAmp by viewModel.voiceController.voiceAmplitude.collectAsState()
    val livePartial by viewModel.voiceController.livePartialTranscript.collectAsState()
    val teleprompter by viewModel.voiceController.spokenTeleprompterSentence.collectAsState()
    val ttsMuted by viewModel.voiceController.ttsMuted.collectAsState()
    val handsFreeAuto by viewModel.voiceController.handsFreeAutoListen.collectAsState()
    val speakers by viewModel.voiceController.availableSpeakers.collectAsState()
    val selectedSpeakerId by viewModel.voiceController.selectedSpeakerId.collectAsState()
    val speechRate by viewModel.voiceController.speechRate.collectAsState()
    val speechPitch by viewModel.voiceController.speechPitch.collectAsState()

    var isChartScrubbing by remember { mutableStateOf(false) }

    val isCircadian = state.nativeMode == NativeAppMode.NIGHT_CIRCADIAN
    val navSegments = remember {
        listOf(
            MainSegment.HARI_INI,
            MainSegment.TREN_OLAHRAGA,
            MainSegment.JURNAL_LAB,
            MainSegment.MONITORING
        )
    }
    val navLabels = remember { listOf("Hari Ini", "Tren", "Jurnal", "Monitor") }
    val activeIdx = navSegments.indexOf(state.activeSegment).coerceAtLeast(0)

    val pagerState = rememberPagerState(initialPage = activeIdx, pageCount = { navSegments.size })
    val scope = rememberCoroutineScope()

    LaunchedEffect(pagerState.settledPage) {
        val targetSeg = navSegments.getOrElse(pagerState.settledPage) { MainSegment.HARI_INI }
        if (state.activeSegment != targetSeg) {
            viewModel.selectSegment(targetSeg)
        }
    }
    LaunchedEffect(activeIdx) {
        if (pagerState.currentPage != activeIdx && !pagerState.isScrollInProgress) {
            pagerState.animateScrollToPage(activeIdx)
        }
    }

    LiquidPearlTheme(mode = state.themeMode, isCircadianNight = isCircadian) {
        val p = LocalLiquidPalette.current

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(p.bgPrimary)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(p.bgPrimary.copy(alpha = 0.96f))
                        .statusBarsPadding()
                ) {
                    MinimalFloatingTopBar(
                        isDark = p.isDark,
                        originMode = state.syncProgress.originMode,
                        wssReady = state.wssState == WssConnectionState.READY,
                        onToggleTheme = { viewModel.toggleThemeMode() },
                        onOpenSettings = { viewModel.setVaultDialogVisible(true, initialTab = 1) }
                    )
                    FluidSlidingSegmentBar(
                        labels = navLabels,
                        selectedIndex = pagerState.currentPage,
                        smoothPagePosition = pagerState.currentPage + pagerState.currentPageOffsetFraction,
                        onSelect = { idx ->
                            viewModel.selectSegment(navSegments[idx])
                            scope.launch { pagerState.animateScrollToPage(idx) }
                        },
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                    )
                    Spacer(Modifier.height(6.dp))
                }

                // GH-BUG-06 FIX: Disable HorizontalPager tab swipe while user drags/scrubs charts or HR matrix!
                HorizontalPager(
                    state = pagerState,
                    userScrollEnabled = !isChartScrubbing,
                    beyondViewportPageCount = 1,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) { pageIdx ->
                    when (navSegments[pageIdx]) {
                        MainSegment.HARI_INI -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 168.dp),
                                verticalArrangement = Arrangement.spacedBy(13.dp)
                            ) {
                                item(key = "hero_orb_greeting") {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        LiquidPearlHeroOrb(
                                            stageHeight = 200.dp,
                                            voiceAmplitude = voiceAmp,
                                            isCircadianNight = isCircadian,
                                            onFiveTapSupernovaVault = onAuthenticateBiometricVault
                                        )
                                        val today = state.dailyRows.lastOrNull()
                                        val heroScore = state.webExtra.serverOverrides.readinessScore
                                            ?: today?.readiness ?: 0
                                        val heroZone = state.webExtra.serverOverrides.readinessZone
                                        val heroReason = state.webExtra.serverOverrides.readinessReason

                                        Text(
                                            text = "Halo Gayuh!",
                                            color = p.textPrimary,
                                            fontSize = 26.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            letterSpacing = (-0.5).sp,
                                            textAlign = TextAlign.Center
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        if (today != null && heroScore > 0) {
                                            val readinessLabel = when {
                                                !heroZone.isNullOrBlank() -> "Zona $heroZone"
                                                heroScore >= 80 -> "Hijau · Prima"
                                                heroScore >= 55 -> "Kuning · Moderat"
                                                else -> "Kuning · Pulih"
                                            }
                                            Text(
                                                text = "Kesiapan $heroScore · $readinessLabel",
                                                color = p.textPrimary.copy(alpha = 0.90f),
                                                fontSize = 21.sp,
                                                fontWeight = FontWeight.Medium,
                                                textAlign = TextAlign.Center
                                            )
                                            if (!heroReason.isNullOrBlank()) {
                                                Spacer(Modifier.height(3.dp))
                                                Text(
                                                    text = heroReason,
                                                    color = p.textSecondary,
                                                    fontSize = 12.2.sp,
                                                    textAlign = TextAlign.Center,
                                                    modifier = Modifier.padding(horizontal = 16.dp)
                                                )
                                            }
                                        } else {
                                            Text(
                                                text = "Menunggu Sinkronisasi Garmin",
                                                color = p.textMuted,
                                                fontSize = 15.sp,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }

                                item(key = "sync_status_card") {
                                    LiveDataFreshnessAndSyncCard(
                                        sync = state.syncProgress,
                                        onSyncSnapshot = { viewModel.triggerFullGarminAndCloudSync() },
                                        onTriggerGarminPull = { viewModel.triggerRemoteGarminWatchPull() },
                                        onOpenTokenVault = { viewModel.setVaultDialogVisible(true, initialTab = 1) }
                                    )
                                }

                                item(key = "live_weather_card") {
                                    AnimatedWeatherSystemCard(
                                        weather = state.weather,
                                        onRefreshLiveWeather = { viewModel.refreshLiveWeather() }
                                    )
                                }

                                item(key = "v18_home_wawasan_and_parity") {
                                    GayuhHealthV17HomeWawasanAndParitySection(
                                        dates = state.dailyRows.map { it.date },
                                        hrvSeries = state.dailyRows.map { it.hrvMs },
                                        rhrSeries = state.dailyRows.map { it.rhrBpm },
                                        sleepHoursSeries = state.dailyRows.map { it.sleepHours },
                                        stressSeries = state.dailyRows.map { it.stressAvg },
                                        bbWakeSeries = state.dailyRows.map { it.bodyBatteryWake },
                                        trimpSeries = state.dailyRows.map { it.trimp },
                                        stepsToday = state.webExtra.stepsAmbient.stepsToday.takeIf { it > 0 }
                                            ?: (state.dailyRows.lastOrNull()?.steps ?: 0),
                                        nexusBaseUrl = viewModel.vault.nexusBaseUrl,
                                        biolabWebUrl = viewModel.vault.biolabWebUrl,
                                        biolabSyncToken = viewModel.vault.biolabSyncToken,
                                        hmacSecret = viewModel.vault.deviceHmacSecret,
                                        morningPerceptionFeedback = state.morningPerceptionFeedback,
                                        onSubmitMorningPerception = { score -> viewModel.submitMorningPerception(score) },
                                        onAskAi = { q -> viewModel.submitChatQuestion(q, source = "text") }
                                    )
                                }

                                if (state.dailyRows.isNotEmpty()) {
                                    item(key = "core_biometrics_4") {
                                        CoreBiometricGrid4(state = state)
                                    }
                                    item(key = "autonomic_sleep_card") {
                                        AutonomicAndSleepArchitectureCard(
                                            adv = state.advancedPhysiology,
                                            sleepDebtHours = state.webExtra.serverOverrides.sleepDebtHours
                                                ?: state.scientificRadar?.f03ExponentialSleepDebtHours ?: 0.0,
                                            sriScore = state.webExtra.sri14Days
                                        )
                                    }
                                    item(key = "aerobic_pmc_card") {
                                        AerobicPmcAndLoadCard(
                                            adv = state.advancedPhysiology,
                                            acwrUncoupled = state.webExtra.serverOverrides.acwr
                                                ?: state.scientificRadar?.f06UncoupledAcwr ?: 1.0
                                        )
                                    }
                                }

                                item(key = "hr_matrix_card") {
                                    WebParityHeartRateMatrixCard(
                                        matrix = state.webExtra.heartRateMatrix,
                                        onScrubActiveChanged = { scrubbing -> isChartScrubbing = scrubbing }
                                    )
                                }

                                item(key = "sim_and_pdf_drawers") {
                                    CleanProgressiveDrawers(
                                        state = state,
                                        onUpdateSim = { l, s -> viewModel.updateSimulatorChoices(l, s) },
                                        onDownloadPdfInApp = { reportId -> viewModel.downloadPdfInApp(reportId) },
                                        onOpenDownloadedPdf = onOpenDownloadedPdf,
                                        onShareDownloadedPdf = onShareDownloadedPdf
                                    )
                                }
                            }
                        }

                        MainSegment.TREN_OLAHRAGA -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 168.dp),
                                verticalArrangement = Arrangement.spacedBy(13.dp)
                            ) {
                                item(key = "trend_chart_sec") {
                                    TrendsInteractiveSection(
                                        state = state,
                                        onSelectRange = { viewModel.setTrendRange(it) },
                                        onSelectMetric = { viewModel.setSelectedTrendMetric(it) },
                                        onScrubActiveChanged = { scrubbing -> isChartScrubbing = scrubbing }
                                    )
                                }
                                item(key = "trend_plan_sec") {
                                    TrendsSleepAndAdaptivePlanSection(state = state)
                                }
                                item(key = "sports_list_sec") {
                                    SportsListSection(
                                        state = state,
                                        onSelectFilter = { viewModel.setSportCategoryFilter(it) },
                                        onOpenDetail = { viewModel.openSportDetail(it) }
                                    )
                                }
                                item(key = "monthly_records_sec") {
                                    MonthlyMediansAndAllTimeRecordsSection(state = state)
                                }
                            }
                        }

                        MainSegment.JURNAL_LAB -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 168.dp),
                                verticalArrangement = Arrangement.spacedBy(13.dp)
                            ) {
                                item(key = "journal_n1_sec") {
                                    JournalAndN1Section(
                                        state = state,
                                        onQuickPreset = { cat, note, excl ->
                                            viewModel.logQuickJournalPreset(cat, note, excl)
                                        },
                                        onDeleteJournal = { id -> viewModel.deleteJournalEntry(id) },
                                        onOpenUsageSettings = onOpenUsageStatsSettings
                                    )
                                }
                                item(key = "lab_mcu_sec") {
                                    LabMcuSection(
                                        state = state,
                                        onAddLab = { param, v, ref ->
                                            viewModel.addLabMarkerEntry(param, v, ref)
                                        },
                                        onDeleteLab = { id -> viewModel.deleteLabEntry(id) },
                                        onExtractLabFromText = { raw -> viewModel.requestManualAiLabExtractFromText(raw) },
                                        onUpdateDraft = { id, prm, vl, rf -> viewModel.updateLabDraftItem(id, prm, vl, rf) },
                                        onConfirmDraft = { draft -> viewModel.confirmAndSaveLabDraftItem(draft) },
                                        onDismissDraft = { id -> viewModel.dismissLabDraftItem(id) }
                                    )
                                }
                                item(key = "global_vector_memory_vault_sec") {
                                    GlobalVectorMemoryVaultSection(
                                        state = state,
                                        onRefreshVault = { viewModel.refreshGlobalVault() },
                                        onAddPinnedFact = { scopeKey, stmt -> viewModel.addGlobalMemoryFact(scopeKey, stmt, true) },
                                        onTogglePinHabit = { id, pin -> viewModel.togglePinGlobalMemory(id, pin) },
                                        onArchiveHabit = { id -> viewModel.deleteGlobalMemoryHabit(id) },
                                        onArchiveVector = { id -> viewModel.deleteGlobalMemoryVector(id) },
                                        onConsolidateVault = { viewModel.consolidateGlobalMemory() }
                                    )
                                }
                            }
                        }

                        MainSegment.MONITORING, MainSegment.MESIN_NATIVE -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 168.dp),
                                verticalArrangement = Arrangement.spacedBy(13.dp)
                            ) {
                                item(key = "monitoring_tab_content") {
                                    MonitoringDashboardTab(
                                        snapshot = state.monitoring,
                                        vault = viewModel.vault,
                                        preferredModelId = state.preferredModelId,
                                        unhingedFreeMode = state.unhingedFreeAiMode,
                                        githubRepoSlug = viewModel.vault.githubRepoSlug,
                                        routingFeedback = state.routingOptimizationMsg,
                                        onProbeNow = { viewModel.probeMonitoringNow() },
                                        onOptimizeModelRouting = { viewModel.optimizeCloudModelRoutingNow() },
                                        onResetTokenCounters = { viewModel.resetTokenAndBillingCounters() },
                                        onClearLocalLogs = { viewModel.clearSessionAuditLogs() },
                                        onOpenGitHubReleases = {
                                            onOpenExternalUrl("https://github.com/${viewModel.vault.githubRepoSlug}/releases")
                                        },
                                        onOpenApiKeyVault = {
                                            viewModel.setVaultDialogVisible(true, initialTab = 1)
                                        },
                                        onOpenGlobalMemoryExplorer = {
                                            viewModel.openGlobalMemoryExplorer()
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (!state.showVoiceSanctuary) {
                CleanFloatingAskCapsule(
                    state = state,
                    voiceMode = voiceMode,
                    onSendQuestion = { q -> viewModel.submitChatQuestion(q, source = "text") },
                    onSelectModel = { m -> viewModel.selectPreferredModel(m) },
                    onToggleChatSheet = { viewModel.setChatSheetVisible(!state.showChatSheet) },
                    onToggleUnhingedMode = { viewModel.toggleUnhingedFreeAiMode() },
                    onOpenTtsSettings = { viewModel.setVaultDialogVisible(true, initialTab = 0) },
                    onOpenVaultTokenSettings = { viewModel.setVaultDialogVisible(true, initialTab = 1) },
                    onVoiceButtonTap = {
                        when (voiceMode) {
                            VoiceOrbMode.LISTENING -> viewModel.voiceController.finishListeningAndSubmitNow()
                            VoiceOrbMode.SPEAKING, VoiceOrbMode.THINKING -> viewModel.voiceController.bargeInStop()
                            VoiceOrbMode.IDLE -> onRequestVoiceMic()
                        }
                    },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }

            AnimatedVisibility(
                visible = state.showVoiceSanctuary,
                enter = fadeIn() + slideInVertically(spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)) { it / 4 },
                exit = fadeOut() + slideOutVertically { it / 4 }
            ) {
                FullScreenUnclippedLiveSanctuary(
                    chatTurns = state.chatTurns,
                    liveLlm = state.liveLlm,
                    preferredModelId = state.preferredModelId,
                    unhingedFreeMode = state.unhingedFreeAiMode,
                    handsFreeAuto = handsFreeAuto,
                    voiceMode = voiceMode,
                    voiceAmplitude = voiceAmp,
                    partialTranscript = livePartial,
                    spokenTeleprompter = teleprompter,
                    ttsMuted = ttsMuted,
                    speechRate = speechRate,
                    isCircadian = isCircadian,
                    onSelectModel = { m -> viewModel.selectPreferredModel(m) },
                    onStartListening = onRequestVoiceMic,
                    onFinishListeningNow = { viewModel.voiceController.finishListeningAndSubmitNow() },
                    onBargeInInterrupt = { viewModel.voiceController.bargeInStop() },
                    onSendTypedInLive = { q -> viewModel.submitChatQuestion(q, source = "voice") },
                    onToggleMute = { viewModel.voiceController.toggleMuteTts() },
                    onToggleHandsFree = { viewModel.voiceController.toggleHandsFreeAutoListen() },
                    onToggleUnhinged = { viewModel.toggleUnhingedFreeAiMode() },
                    onOpenTtsSpeakerSettings = { viewModel.setVaultDialogVisible(true, initialTab = 0) },
                    onOpenTokenSettings = { viewModel.setVaultDialogVisible(true, initialTab = 1) },
                    onClose = { viewModel.setVoiceSanctuaryVisible(false) }
                )
            }

            state.selectedSportDetail?.let { session ->
                ActivityDetailSheetDialog(
                    session = session,
                    onUpdateSrpe = { rpe -> viewModel.updateSportSrpe(session.id, rpe) },
                    onDismiss = { viewModel.openSportDetail(null) }
                )
            }

            if (state.showVaultDialog) {
                SettingsTtsAndApiKeysDialog(
                    initialTab = state.settingsInitialTab,
                    speakers = speakers,
                    selectedSpeakerId = selectedSpeakerId,
                    speechRate = speechRate,
                    speechPitch = speechPitch,
                    isCircadian = isCircadian,
                    unhingedFreeMode = state.unhingedFreeAiMode,
                    providerQuotas = state.monitoring.providerQuotas,
                    feedbackMessage = state.vaultFeedbackMessage,
                    initialNexusUrl = viewModel.vault.nexusBaseUrl,
                    initialBiolabUrl = viewModel.vault.biolabWebUrl,
                    initialSyncToken = viewModel.vault.biolabSyncToken,
                    initialHmacSecret = viewModel.vault.deviceHmacSecret,
                    onSelectSpeaker = { id -> viewModel.voiceController.applySpeakerSelection(id, preview = true) },
                    onChangeRate = { r -> viewModel.voiceController.updateSpeechRate(r) },
                    onChangePitch = { pt -> viewModel.voiceController.updatePitch(pt) },
                    onPreviewVoice = { viewModel.voiceController.previewVoiceSample() },
                    onToggleCircadian = { viewModel.toggleCircadianNight() },
                    onToggleUnhinged = { viewModel.toggleUnhingedFreeAiMode() },
                    onPushProviderKey = { prov, key -> viewModel.pushProviderKeyToCloud(prov, key) },
                    onRunFullCloudTest = { viewModel.runFullCloudSelfTest() },
                    onSaveEndpoints = { nUrl, bUrl, tok, hmac ->
                        viewModel.saveVaultCredentials(nUrl, bUrl, tok, hmac)
                    },
                    onDismiss = { viewModel.setVaultDialogVisible(false) }
                )
            }
        }
    }
}

@Composable
private fun LiveActiveLlmBannerAndPicker(
    liveLlm: LiveAnsweringLlmState,
    preferredModelId: String,
    onSelectModel: (String) -> Unit
) {
    val p = LocalLiquidPalette.current
    val statusDotColor = when {
        liveLlm.isFallback -> p.amberContext
        liveLlm.isGenerating -> p.indigoSport
        else -> p.emeraldRecovery
    }
    val statusPrefix = when {
        liveLlm.isGenerating -> "Sedang menjawab: "
        liveLlm.lastTtfbMs > 0L -> "Dijawab oleh: "
        else -> "Model aktif: "
    }
    val speedSuffix = buildString {
        if (liveLlm.routeLabel.isNotBlank()) append(" · ${liveLlm.routeLabel}")
        if (liveLlm.liveTokPerSec > 0.0 && liveLlm.isGenerating) append(" · ${Fmt.dec1(liveLlm.liveTokPerSec)} tok/d")
    }

    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(p.whisperBg)
                .padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(statusDotColor)
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = "$statusPrefix${liveLlm.friendlyName}$speedSuffix",
                    color = p.textPrimary,
                    fontSize = 11.4.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            QUICK_MODELS.forEach { (mId, mName) ->
                UiPill(
                    text = mName,
                    selected = preferredModelId == mId,
                    onClick = { onSelectModel(mId) }
                )
            }
        }
    }
}

@Composable
private fun MinimalFloatingTopBar(
    isDark: Boolean,
    originMode: DataOriginMode,
    wssReady: Boolean,
    onToggleTheme: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val p = LocalLiquidPalette.current
    val pillBg = if (isDark) Color(0x99141D31) else Color(0xE6FFFFFF)
    val fg = if (isDark) Color.White else Color(0xFF0F172A)
    val dotCol = when {
        originMode == DataOriginMode.LIVE_CLOUD_GARMIN || wssReady -> p.emeraldRecovery
        originMode == DataOriginMode.SQLITE_CACHED_REAL -> p.skySleep
        else -> p.amberContext
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(pillBg)
                .liquidBounceClick(onClick = onOpenSettings)
                .padding(horizontal = 11.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LiquidBrandEmblem(size = 20.dp)
            Spacer(Modifier.width(7.dp))
            Text(
                text = "Gayuh Health",
                color = fg,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotCol)
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(pillBg)
                    .liquidBounceClick(onClick = onToggleTheme)
                    .padding(horizontal = 12.dp, vertical = 6.5.dp)
            ) {
                Text(
                    text = if (isDark) "Light" else "Dark",
                    color = fg,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(pillBg)
                    .liquidBounceClick(onClick = onOpenSettings)
                    .padding(horizontal = 12.dp, vertical = 6.5.dp)
            ) {
                Text(
                    text = "Setelan",
                    color = fg,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun LiveDataFreshnessAndSyncCard(
    sync: SyncProgressState,
    onSyncSnapshot: () -> Unit,
    onTriggerGarminPull: () -> Unit,
    onOpenTokenVault: () -> Unit
) {
    val p = LocalLiquidPalette.current
    val (originBadge, originTone) = when (sync.originMode) {
        DataOriginMode.LIVE_CLOUD_GARMIN ->
            (if (sync.latestSyncId > 0) "LIVE GARMIN #${sync.latestSyncId}" else "LIVE GARMIN CLOUD") to SemanticTone.RECOVERY
        DataOriginMode.SQLITE_CACHED_REAL ->
            "CACHE GARMIN ASLI" to SemanticTone.SLEEP
        DataOriginMode.UNCONFIGURED_PREVIEW ->
            "BELUM TERSINKRON" to SemanticTone.CONTEXT
    }

    val animProgress by animateFloatAsState(
        targetValue = if (sync.isSyncing) (sync.stepIndex.toFloat() / sync.totalSteps.toFloat()).coerceIn(0.15f, 1f) else 1f,
        animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow),
        label = "syncProgressFraction"
    )

    GlassCard(padding = PaddingValues(16.dp), cornerRadius = 22.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            UiPill(text = originBadge, tone = originTone)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (sync.originMode == DataOriginMode.UNCONFIGURED_PREVIEW && !sync.isSyncing) {
                    UiPill(text = "Isi Token", selected = true, onClick = onOpenTokenVault)
                } else {
                    UiPill(
                        text = if (sync.isSyncing) "Sync..." else "Sync ↻",
                        selected = true,
                        onClick = onSyncSnapshot
                    )
                    UiPill(
                        text = "Tarik Jam",
                        onClick = onTriggerGarminPull
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Data terbaru: ${sync.latestDataDate}",
                color = p.textPrimary,
                fontSize = 12.8.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Cek: ${sync.lastCheckedWib}",
                color = p.textMuted,
                fontSize = 11.5.sp
            )
        }

        if (sync.isSyncing || sync.pipelineRunningRemote) {
            Spacer(Modifier.height(9.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(p.navTrack)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animProgress)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(p.indigoSport)
                )
            }
            Spacer(Modifier.height(5.dp))
            Text(
                text = sync.stepDetailText,
                color = p.indigoSport,
                fontSize = 11.3.sp,
                fontWeight = FontWeight.Medium
            )
        } else if (!sync.errorBanner.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = sync.errorBanner,
                color = p.textSecondary,
                fontSize = 11.2.sp,
                lineHeight = 16.sp
            )
        }
    }
}

@Composable
private fun CoreBiometricGrid4(state: BiolabUiState) {
    val today = state.dailyRows.lastOrNull() ?: return
    val b = state.baseline28
    val hrv = today.hrvMs
    val rhr = today.rhrBpm
    val bb = today.bodyBatteryWake
    val stress = today.stressAvg
    val steps = state.webExtra.stepsAmbient.stepsToday.takeIf { it > 0 } ?: today.steps
    val goal = max(1, state.webExtra.stepsAmbient.stepGoal)
    val stepPct = ((steps * 100.0) / goal).roundToInt()

    val hrvDelta = (hrv - b.hrvMedian).roundToInt()
    val hrvBadge = if (hrvDelta >= 0) "+$hrvDelta ms" else "$hrvDelta ms"

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BaselinePositionTile(
                title = "HRV Malam",
                valueText = "${Fmt.dec0(hrv)} ms",
                badgeText = hrvBadge,
                baselineLabel = "Pita 28H: ${Fmt.dec0(b.hrvLow)}–${Fmt.dec0(b.hrvHigh)} ms",
                markerFraction = ((hrv - b.hrvLow) / max(1.0, b.hrvHigh - b.hrvLow)).toFloat(),
                tone = SemanticTone.RECOVERY,
                modifier = Modifier.weight(1f)
            )
            BaselinePositionTile(
                title = "Detak Istirahat",
                valueText = "$rhr bpm",
                badgeText = if (rhr <= b.rhrHigh) "Tenang" else "+${rhr - b.rhrHigh}",
                baselineLabel = "Pita 28H: ${b.rhrLow}–${b.rhrHigh} bpm",
                markerFraction = ((rhr - b.rhrLow).toFloat() / max(1, b.rhrHigh - b.rhrLow).toFloat()),
                tone = SemanticTone.RECOVERY,
                modifier = Modifier.weight(1f)
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BaselinePositionTile(
                title = "Body Battery",
                valueText = if (bb > 0) "$bb / 100" else "—",
                badgeText = if (stress > 0) "Stres $stress" else "Tercatat",
                baselineLabel = if (today.offWristSleep) "Semalam lepas jam" else "Posisi saat bangun pagi",
                markerFraction = (bb / 100f),
                tone = SemanticTone.SLEEP,
                modifier = Modifier.weight(1f)
            )
            BaselinePositionTile(
                title = "Langkah Harian",
                valueText = Fmt.intId(steps),
                badgeText = "$stepPct%",
                baselineLabel = "Target ${Fmt.intId(goal)}",
                markerFraction = (steps.toFloat() / goal.toFloat()),
                tone = SemanticTone.SPORT,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun CleanFloatingAskCapsule(
    state: BiolabUiState,
    voiceMode: VoiceOrbMode,
    onSendQuestion: (String) -> Unit,
    onSelectModel: (String) -> Unit,
    onToggleChatSheet: () -> Unit,
    onToggleUnhingedMode: () -> Unit,
    onOpenTtsSettings: () -> Unit,
    onOpenVaultTokenSettings: () -> Unit,
    onVoiceButtonTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalLiquidPalette.current
    var inputQuery by remember { mutableStateOf("") }
    val chatScrollState = rememberScrollState()

    // GH-BUG-04 FIX: Smooth auto-scroll chat sheet during multi-turn streaming!
    LaunchedEffect(state.chatTurns.size, state.chatTurns.lastOrNull()?.text?.length, state.showChatSheet) {
        if (state.showChatSheet) {
            chatScrollState.animateScrollTo(chatScrollState.maxValue)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        p.bgPrimary.copy(alpha = 0.88f),
                        p.bgPrimary
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            AnimatedVisibility(
                visible = state.showChatSheet,
                enter = fadeIn() + expandVertically(spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)),
                exit = fadeOut() + shrinkVertically()
            ) {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                    cornerRadius = 26.dp,
                    padding = PaddingValues(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (state.unhingedFreeAiMode) "Diskusi AI · Memori Global v1.8.2" else "Diskusi AI · Fokus Fisiologi",
                            color = p.textPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            UiPill(
                                text = if (state.unhingedFreeAiMode) "Bebas ✓" else "Fokus",
                                selected = state.unhingedFreeAiMode,
                                onClick = onToggleUnhingedMode
                            )
                            UiPill(text = "TTS", onClick = onOpenTtsSettings)
                            UiPill(text = "Tutup", onClick = onToggleChatSheet)
                        }
                    }

                    Spacer(Modifier.height(9.dp))

                    LiveActiveLlmBannerAndPicker(
                        liveLlm = state.liveLlm,
                        preferredModelId = state.preferredModelId,
                        onSelectModel = onSelectModel
                    )

                    Spacer(Modifier.height(10.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                            .verticalScroll(chatScrollState),
                        verticalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        state.chatTurns.takeLast(14).forEach { turn ->
                            ChatBubbleItem(
                                turn = turn,
                                onSendFollowUp = onSendQuestion,
                                onOpenVaultSettings = onOpenVaultTokenSettings
                            )
                        }
                    }
                }
            }

            val capsuleShadow = if (!p.isDark) {
                Modifier.shadow(14.dp, CircleShape, ambientColor = Color(0x1F0F172A), spotColor = Color(0x240F172A))
            } else Modifier

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .then(capsuleShadow)
                    .clip(CircleShape)
                    .background(p.surfaceElevated)
                    .border(1.dp, p.borderSubtle, CircleShape)
                    .padding(start = 18.dp, end = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (inputQuery.isEmpty()) {
                        val hintModel = AiTextCleaner.friendlyModelName(state.preferredModelId)
                        Text(
                            text = "Ngobrol dengan $hintModel...",
                            color = p.textMuted,
                            fontSize = 13.6.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = inputQuery,
                        onValueChange = { inputQuery = it },
                        singleLine = true,
                        textStyle = TextStyle(color = p.textPrimary, fontSize = 14.sp),
                        cursorBrush = SolidColor(p.indigoSport),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (inputQuery.isEmpty() && state.chatTurns.isNotEmpty()) {
                    Text(
                        text = if (state.showChatSheet) "Tutup" else "Diskusi",
                        color = p.textMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .liquidBounceClick(onClick = onToggleChatSheet)
                            .padding(horizontal = 9.dp, vertical = 6.dp)
                    )
                }

                if (inputQuery.isNotBlank()) {
                    UiPill(
                        text = "Kirim",
                        selected = true,
                        onClick = {
                            onSendQuestion(inputQuery)
                            inputQuery = ""
                        }
                    )
                } else {
                    MinimalWaveformVoiceButton(
                        isActive = voiceMode != VoiceOrbMode.IDLE,
                        bgColor = p.actionButtonBg,
                        barColor = p.actionButtonFg,
                        size = 40.dp,
                        modifier = Modifier.liquidBounceClick(pressedScale = 0.92f, onClick = onVoiceButtonTap)
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatBubbleItem(
    turn: ChatTurnUiModel,
    onSendFollowUp: (String) -> Unit,
    onOpenVaultSettings: () -> Unit
) {
    val p = LocalLiquidPalette.current
    if (turn.isUser) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp))
                    .background(p.actionButtonBg)
                    .padding(horizontal = 13.dp, vertical = 9.dp)
            ) {
                Text(turn.text, color = p.actionButtonFg, fontSize = 13.4.sp)
            }
        }
    } else {
        WhisperBox(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val modelChip = buildString {
                    append(turn.badge)
                    if (turn.routeTag.isNotBlank()) append(" · ${turn.routeTag}")
                }
                Text(
                    text = modelChip,
                    color = p.toneColor(turn.tone),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (turn.promptTokensEst + turn.completionTokensEst > 0) {
                    val cacheSuffix = if (turn.cachedTokensEst > 0) " · ${Fmt.intId(turn.cachedTokensEst)} cache" else ""
                    Text(
                        text = "${Fmt.intId(turn.promptTokensEst + turn.completionTokensEst)} tok$cacheSuffix",
                        color = p.textMuted,
                        fontSize = 10.2.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
            Spacer(Modifier.height(5.dp))
            FormattedAiMessageText(
                rawText = turn.text,
                fontSize = 13.6.sp,
                lineHeight = 20.sp
            )
            if (!turn.memoryBadge.isNullOrBlank()) {
                Spacer(Modifier.height(7.dp))
                UiPill(text = "🧠 ${turn.memoryBadge}", tone = SemanticTone.RECOVERY)
            }
            if (!turn.councilBadge.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                UiPill(text = turn.councilBadge, tone = SemanticTone.SPORT)
            }
            if (turn.requiresVaultSetup) {
                Spacer(Modifier.height(8.dp))
                UiPill(text = "Buka Setelan Token & API Keys", selected = true, onClick = onOpenVaultSettings)
            }
            turn.visualBlock?.let { vb ->
                Spacer(Modifier.height(8.dp))
                ChatVisualBlockCard(block = vb)
            }
            if (turn.followUps.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    turn.followUps.forEach { chip ->
                        UiPill(text = chip, onClick = { onSendFollowUp(chip) })
                    }
                }
            }
        }
    }
}

@Composable
private fun FullScreenUnclippedLiveSanctuary(
    chatTurns: List<ChatTurnUiModel>,
    liveLlm: LiveAnsweringLlmState,
    preferredModelId: String,
    unhingedFreeMode: Boolean,
    handsFreeAuto: Boolean,
    voiceMode: VoiceOrbMode,
    voiceAmplitude: Float,
    partialTranscript: String,
    spokenTeleprompter: String,
    ttsMuted: Boolean,
    speechRate: Float,
    isCircadian: Boolean,
    onSelectModel: (String) -> Unit,
    onStartListening: () -> Unit,
    onFinishListeningNow: () -> Unit,
    onBargeInInterrupt: () -> Unit,
    onSendTypedInLive: (String) -> Unit,
    onToggleMute: () -> Unit,
    onToggleHandsFree: () -> Unit,
    onToggleUnhinged: () -> Unit,
    onOpenTtsSpeakerSettings: () -> Unit,
    onOpenTokenSettings: () -> Unit,
    onClose: () -> Unit
) {
    val p = LocalLiquidPalette.current
    var liveTyped by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(p.bgPrimary)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(bottom = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            UiPill(text = "Penutur · ${Fmt.dec2(speechRate.toDouble())}x", onClick = onOpenTtsSpeakerSettings)
            UiPill(
                text = if (handsFreeAuto) "Hands-Free ✓" else "Manual Mic",
                selected = handsFreeAuto,
                onClick = onToggleHandsFree
            )
            UiPill(
                text = if (unhingedFreeMode) "Bebas ✓" else "Fokus",
                selected = unhingedFreeMode,
                onClick = onToggleUnhinged
            )
            UiPill(text = "Tutup", onClick = onClose)
        }

        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
            LiveActiveLlmBannerAndPicker(
                liveLlm = liveLlm,
                preferredModelId = preferredModelId,
                onSelectModel = onSelectModel
            )
        }

        LiquidPearlHeroOrb(
            stageHeight = 165.dp,
            voiceAmplitude = if (voiceMode != VoiceOrbMode.IDLE) voiceAmplitude.coerceAtLeast(0.35f) else 0.08f,
            isCircadianNight = isCircadian
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = when (voiceMode) {
                    VoiceOrbMode.LISTENING -> "Mendengarkan... (ketuk tombol tengah untuk langsung kirim)"
                    VoiceOrbMode.THINKING -> "${liveLlm.friendlyName} sedang menyusun jawaban..."
                    VoiceOrbMode.SPEAKING -> "${liveLlm.friendlyName} berbicara${if (handsFreeAuto) " · otomatis lanjut dengar" else ""}"
                    VoiceOrbMode.IDLE -> "Siap ngobrol bersama ${liveLlm.friendlyName}"
                },
                color = p.indigoSport,
                fontSize = 12.2.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(10.dp))

            val latestAssistant = chatTurns.lastOrNull { !it.isUser }
            val latestUser = chatTurns.lastOrNull { it.isUser }

            if (partialTranscript.isNotBlank() && voiceMode == VoiceOrbMode.LISTENING) {
                Text(
                    text = partialTranscript,
                    color = p.textPrimary,
                    fontSize = 18.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    lineHeight = 25.sp
                )
            } else {
                if (latestUser != null) {
                    Text(
                        text = "\"${latestUser.text}\"",
                        color = p.textMuted,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(10.dp))
                }

                if (voiceMode == VoiceOrbMode.SPEAKING && spokenTeleprompter.isNotBlank()) {
                    WhisperBox(
                        modifier = Modifier.fillMaxWidth(),
                        padding = PaddingValues(horizontal = 13.dp, vertical = 9.dp)
                    ) {
                        Text(
                            text = spokenTeleprompter,
                            color = p.indigoSport,
                            fontSize = 13.2.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }

                GlassCard(padding = PaddingValues(16.dp), cornerRadius = 22.dp) {
                    if (latestAssistant != null && latestAssistant.text.isNotBlank()) {
                        FormattedAiMessageText(
                            rawText = latestAssistant.text,
                            fontSize = 14.8.sp,
                            lineHeight = 22.sp
                        )
                        if (!latestAssistant.memoryBadge.isNullOrBlank()) {
                            Spacer(Modifier.height(8.dp))
                            UiPill(text = "🧠 ${latestAssistant.memoryBadge}", tone = SemanticTone.RECOVERY)
                        }
                    } else if (voiceMode == VoiceOrbMode.THINKING || liveLlm.isGenerating) {
                        Text(
                            text = "Menghubungi ${liveLlm.friendlyName}...",
                            color = p.textMuted,
                            fontSize = 14.5.sp
                        )
                    } else {
                        Text(
                            text = "Ketuk tombol gelombang suara di bawah atau ketik pesan untuk mengobrol dua arah secara natural.",
                            color = p.textSecondary,
                            fontSize = 14.2.sp,
                            lineHeight = 21.sp
                        )
                    }

                    if (latestAssistant?.requiresVaultSetup == true) {
                        Spacer(Modifier.height(10.dp))
                        UiPill(text = "Isi Token Cloud AI di Setelan", selected = true, onClick = onOpenTokenSettings)
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CleanInputBox(
                value = liveTyped,
                placeholder = "Ketik pesan di mode live...",
                onValueChange = { liveTyped = it },
                modifier = Modifier.weight(1f)
            )
            if (liveTyped.isNotBlank()) {
                UiPill(
                    text = "Kirim",
                    selected = true,
                    onClick = {
                        onSendTypedInLive(liveTyped)
                        liveTyped = ""
                    }
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            UiPill(
                text = if (ttsMuted) "TTS Mati" else "TTS Aktif",
                selected = !ttsMuted,
                onClick = onToggleMute
            )
            val orbBg = when (voiceMode) {
                VoiceOrbMode.SPEAKING -> p.roseAlert
                VoiceOrbMode.LISTENING -> p.emeraldRecovery
                VoiceOrbMode.THINKING -> p.indigoSport
                VoiceOrbMode.IDLE -> p.actionButtonBg
            }
            MinimalWaveformVoiceButton(
                isActive = voiceMode != VoiceOrbMode.IDLE,
                bgColor = orbBg,
                barColor = p.actionButtonFg,
                size = 56.dp,
                modifier = Modifier.liquidBounceClick(pressedScale = 0.92f) {
                    when (voiceMode) {
                        VoiceOrbMode.LISTENING -> onFinishListeningNow()
                        VoiceOrbMode.SPEAKING, VoiceOrbMode.THINKING -> onBargeInInterrupt()
                        VoiceOrbMode.IDLE -> onStartListening()
                    }
                }
            )
            UiPill(text = "Atur Suara", onClick = onOpenTtsSpeakerSettings)
        }
    }
}

@Composable
private fun CleanProgressiveDrawers(
    state: BiolabUiState,
    onUpdateSim: (String, String) -> Unit,
    onDownloadPdfInApp: (String) -> Unit,
    onOpenDownloadedPdf: (String) -> Unit,
    onShareDownloadedPdf: (String) -> Unit
) {
    val p = LocalLiquidPalette.current
    val ex = state.webExtra
    val pdf = state.pdfCenter
    var openSim by rememberSaveable { mutableStateOf(false) }
    var openPdf by rememberSaveable { mutableStateOf(true) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (state.dailyRows.isNotEmpty()) {
            LiquidSpringDrawer(
                title = "Simulator Keputusan Besok",
                subtitleBadge = "Matriks proyeksi kesiapan, TSB & ACWR dari beban latihan hari ini",
                tone = SemanticTone.SPORT,
                expanded = openSim,
                onToggle = { openSim = !openSim }
            ) {
                // GH-BUG-02 FIX: Prefer authoritative 3x3 deterministic BioLab server matrix (`simulatorKeputusan`)!
                val serverLoadKey = when (state.simLoadChoice) {
                    "rest" -> "istirahat"
                    "hard" -> "berat"
                    else -> "ringan"
                }
                val targetSleepHr = when (state.simSleepChoice) {
                    "short" -> 6.0
                    "long" -> 8.5
                    else -> 7.5
                }
                val matchedServerCell = ex.serverOverrides.simulatorMatrix
                    .filter { it.loadKey.equals(serverLoadKey, ignoreCase = true) }
                    .minByOrNull { abs(it.sleepHours - targetSleepHr) }

                val todayBaseScore = ex.serverOverrides.readinessScore ?: state.dailyRows.lastOrNull()?.readiness ?: 42
                val (fallbackScore, fallbackTsb, fallbackAcwr) = ScienceEngineF01ToF08.projectTomorrowReadiness(
                    todayBaseScore,
                    state.simLoadChoice,
                    state.simSleepChoice
                )

                val projScore = matchedServerCell?.readinessCapTomorrow ?: fallbackScore
                val projZone = matchedServerCell?.zoneTomorrow
                val projTsbText = matchedServerCell?.let {
                    "${if (it.tsbTomorrow >= 0) "+" else ""}${Fmt.dec1(it.tsbTomorrow)}"
                } ?: "${if (fallbackTsb >= 0) "+" else ""}$fallbackTsb"
                val projAcwr = matchedServerCell?.acwrTomorrow ?: fallbackAcwr

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    UiPill("Rehat", selected = state.simLoadChoice == "rest", onClick = { onUpdateSim("rest", state.simSleepChoice) })
                    UiPill("Ringan Z2", selected = state.simLoadChoice == "mod", onClick = { onUpdateSim("mod", state.simSleepChoice) })
                    UiPill("Berat", selected = state.simLoadChoice == "hard", onClick = { onUpdateSim("hard", state.simSleepChoice) })
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    UiPill("Tidur 6,0j", selected = state.simSleepChoice == "short", onClick = { onUpdateSim(state.simLoadChoice, "short") })
                    UiPill("Tidur 7,5j", selected = state.simSleepChoice == "opt", onClick = { onUpdateSim(state.simLoadChoice, "opt") })
                    UiPill("Tidur 8,5j", selected = state.simSleepChoice == "long", onClick = { onUpdateSim(state.simLoadChoice, "long") })
                }
                Spacer(Modifier.height(12.dp))
                WhisperBox(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Batas Kesiapan Besok", color = p.textMuted, fontSize = 10.5.sp)
                            Text(
                                text = if (!projZone.isNullOrBlank()) "$projScore · $projZone" else "$projScore",
                                color = p.textPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Column {
                            Text("TSB Besok", color = p.textMuted, fontSize = 10.5.sp)
                            Text(projTsbText, color = p.emeraldRecovery, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        }
                        Column {
                            Text("ACWR EWMA", color = p.textMuted, fontSize = 10.5.sp)
                            Text(Fmt.dec2(projAcwr), color = p.indigoSport, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        val subPdf = buildString {
            if (ex.briefMalamTargetWib.isNotBlank()) append("Target tidur ${ex.briefMalamTargetWib} · ")
            append("Unduh PDF langsung ke folder Downloads")
        }
        LiquidSpringDrawer(
            title = "Laporan PDF Resmi (Unduh Langsung)",
            subtitleBadge = subPdf,
            tone = SemanticTone.SLEEP,
            expanded = openPdf,
            onToggle = { openPdf = !openPdf }
        ) {
            if (ex.briefMalamHeadline.isNotBlank()) {
                Text(ex.briefMalamHeadline, color = p.textPrimary, fontSize = 12.4.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(8.dp))
            }
            if (!pdf.lastPublishedText.isNullOrBlank()) {
                Text("Terbitan pipeline terakhir: ${pdf.lastPublishedText}", color = p.textMuted, fontSize = 11.2.sp)
                Spacer(Modifier.height(8.dp))
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                pdf.reports.forEach { rep ->
                    val isBusy = pdf.activeDownloadingId == rep.id
                    WhisperBox(modifier = Modifier.fillMaxWidth(), padding = PaddingValues(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rep.label, color = p.textPrimary, fontSize = 13.2.sp, fontWeight = FontWeight.SemiBold)
                                if (!rep.periodText.isNullOrBlank()) {
                                    Text(rep.periodText, color = p.textMuted, fontSize = 11.sp)
                                }
                            }
                            UiPill(
                                text = if (isBusy) "Mengunduh..." else "Unduh PDF",
                                selected = true,
                                onClick = { if (!isBusy) onDownloadPdfInApp(rep.id) }
                            )
                        }
                    }
                }
            }

            if (pdf.statusMessage.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                WhisperBox(modifier = Modifier.fillMaxWidth()) {
                    Text(pdf.statusMessage, color = p.emeraldRecovery, fontSize = 11.6.sp, fontWeight = FontWeight.Medium)
                    if (!pdf.lastDownloadedUriString.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            UiPill(
                                text = "Buka PDF Sekarang",
                                selected = true,
                                onClick = { onOpenDownloadedPdf(pdf.lastDownloadedUriString) }
                            )
                            UiPill(
                                text = "Bagikan",
                                onClick = { onShareDownloadedPdf(pdf.lastDownloadedUriString) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrendsInteractiveSection(
    state: BiolabUiState,
    onSelectRange: (Int) -> Unit,
    onSelectMetric: (String) -> Unit,
    onScrubActiveChanged: (Boolean) -> Unit
) {
    // GH-BUG-06 FIX: Support full longitudinal history (`Semua` = 365+ days)!
    val rows = if (state.trendRangeDays >= 300) state.dailyRows else state.dailyRows.takeLast(state.trendRangeDays)
    val b = state.baseline28
    val journalDates = state.journalEvents.map { it.date }.toSet()

    val metrics = listOf(
        "HRV" to "HRV",
        "RHR" to "RHR",
        "TIDUR" to "Tidur",
        "LANGKAH" to "Langkah",
        "STRES" to "Stres",
        "BEBAN" to "Beban TRIMP"
    )

    val (title, unit, series, low, high, tone) = when (state.selectedTrendMetric) {
        "RHR" -> Sextuple("Detak Istirahat", "bpm", rows.filter { it.rhrBpm > 0 }.map { it.date to it.rhrBpm.toDouble() }, b.rhrLow.toDouble(), b.rhrHigh.toDouble(), SemanticTone.RECOVERY)
        "TIDUR" -> Sextuple("Durasi Tidur", "jam", rows.filter { !it.offWristSleep && it.sleepHours > 0 }.map { it.date to it.sleepHours }, b.sleepLow, b.sleepHigh, SemanticTone.SLEEP)
        "LANGKAH" -> Sextuple("Langkah Harian", "langkah", rows.map { it.date to it.steps.toDouble() }, 8000.0, 11000.0, SemanticTone.SPORT)
        "STRES" -> Sextuple("Stres Harian", "skor", rows.filter { it.stressAvg > 0 }.map { it.date to it.stressAvg.toDouble() }, b.stressLow.toDouble(), b.stressHigh.toDouble(), SemanticTone.CONTEXT)
        "BEBAN" -> Sextuple("Beban Latihan TRIMP", "poin", rows.map { it.date to it.trimp }, 30.0, 90.0, SemanticTone.SPORT)
        else -> Sextuple("HRV Malam", "ms", rows.filter { it.hrvMs > 0 }.map { it.date to it.hrvMs }, b.hrvLow, b.hrvHigh, SemanticTone.RECOVERY)
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            metrics.forEach { (key, label) ->
                UiPill(
                    text = label,
                    selected = state.selectedTrendMetric == key,
                    onClick = { onSelectMetric(key) }
                )
            }
        }

        ScrubbableTrendChart120fps(
            title = title,
            unit = unit,
            points = series,
            baselineLow = low,
            baselineHigh = high,
            tone = tone,
            selectedRangeDays = state.trendRangeDays,
            onSelectRangeDays = onSelectRange,
            journalDates = journalDates,
            onScrubActiveChanged = onScrubActiveChanged
        )
    }
}

private data class Sextuple<A, B, C, D, E, F>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
    val fifth: E,
    val sixth: F
)

@Composable
private fun TrendsSleepAndAdaptivePlanSection(state: BiolabUiState) {
    val p = LocalLiquidPalette.current
    val r = state.scientificRadar
    val summary = state.webExtra.rencanaPekanIniSummary
    val debt = state.webExtra.serverOverrides.sleepDebtHours ?: r?.f03ExponentialSleepDebtHours
    if (debt == null && summary.isBlank()) return

    GlassCard(padding = PaddingValues(18.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Keteraturan Tidur & Rencana Pekan", color = p.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            if (debt != null) {
                UiPill("Defisit ${Fmt.dec1(debt)}j", tone = SemanticTone.SLEEP)
            }
        }
        if (summary.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(AiTextCleaner.tidyUiCardText(summary), color = p.textSecondary, fontSize = 12.6.sp, lineHeight = 19.2.sp)
        }
    }
}

@Composable
private fun SportsListSection(
    state: BiolabUiState,
    onSelectFilter: (String) -> Unit,
    onOpenDetail: (SportSessionRecord) -> Unit
) {
    val p = LocalLiquidPalette.current
    val sportCategories = remember {
        listOf(
            "semua" to "Semua",
            "lari" to "Lari",
            "trail" to "Trail",
            "tenis" to "Tenis",
            "bersepeda" to "Sepeda",
            "renang" to "Renang",
            "jalan" to "Jalan"
        )
    }
    val filtered = state.sportSessions.filter {
        state.sportCategoryFilter == "semua" || it.category == state.sportCategoryFilter
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Sesi Olahraga (${filtered.size})", color = p.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            UiPill("${state.sportSessions.size} Sesi Garmin", tone = SemanticTone.SPORT)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            sportCategories.forEach { (catKey, label) ->
                UiPill(
                    text = label,
                    selected = state.sportCategoryFilter == catKey,
                    onClick = { onSelectFilter(catKey) }
                )
            }
        }

        if (filtered.isEmpty()) {
            GlassCard(padding = PaddingValues(18.dp)) {
                Text(
                    text = if (state.sportSessions.isEmpty()) {
                        "Belum ada sesi olahraga tersinkron dari Garmin."
                    } else {
                        "Tidak ada sesi untuk kategori ${state.sportCategoryFilter} pada periode ini."
                    },
                    color = p.textMuted,
                    fontSize = 12.5.sp
                )
            }
        } else {
            filtered.forEach { session ->
                SportInsightCard(session = session, onOpenFullDetail = onOpenDetail)
            }
        }
    }
}

@Composable
private fun MonthlyMediansAndAllTimeRecordsSection(state: BiolabUiState) {
    val p = LocalLiquidPalette.current
    var openRecords by rememberSaveable { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassCard(padding = PaddingValues(18.dp)) {
            Text("Tren Median Bulanan", color = p.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(10.dp))
            if (state.webExtra.monthlyMedians.isEmpty()) {
                Text("Data agregat bulanan akan muncul otomatis setelah sinkronisasi BioLab.", color = p.textMuted, fontSize = 12.2.sp)
            } else {
                state.webExtra.monthlyMedians.forEach { m ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${m.monthLabel} (${m.daysRecorded} hari)", color = p.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Text(
                                text = "HRV ${m.hrvMedianMs} ms · RHR ${m.rhrMedianBpm} bpm · Tidur ${Fmt.dec1(m.sleepMedianHours)}j",
                                color = p.textMuted,
                                fontSize = 11.2.sp
                            )
                        }
                        UiPill(m.deltaLabel, tone = SemanticTone.RECOVERY)
                    }
                }
            }
        }

        if (state.webExtra.allTimeRecords.isNotEmpty()) {
            LiquidSpringDrawer(
                title = "Rekor Sepanjang Data",
                subtitleBadge = "${state.webExtra.allTimeRecords.size} pencapaian terbaik dari data Garmin aslimu",
                tone = SemanticTone.RECOVERY,
                expanded = openRecords,
                onToggle = { openRecords = !openRecords }
            ) {
                state.webExtra.allTimeRecords.chunked(2).forEach { rowItems ->
                    Row(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowItems.forEach { rec ->
                            WhisperBox(modifier = Modifier.weight(1f)) {
                                Text(rec.label, color = p.textMuted, fontSize = 10.5.sp, maxLines = 1)
                                Text(rec.valueText, color = p.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                Text(rec.dateText, color = p.textSecondary, fontSize = 10.5.sp)
                            }
                        }
                        if (rowItems.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun JournalAndN1Section(
    state: BiolabUiState,
    onQuickPreset: (String, String, Boolean) -> Unit,
    onDeleteJournal: (Long) -> Unit,
    onOpenUsageSettings: () -> Unit
) {
    val p = LocalLiquidPalette.current
    var customNote by remember { mutableStateOf("") }
    val n1 = state.webExtra.n1Trial
    val screenOff = state.passiveTelemetry.lastNightScreenOffWib

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassCard(padding = PaddingValues(18.dp)) {
            Text("Catat Konteks Harian", color = p.textPrimary, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Tambahkan catatan konteks nyata hari ini (otomatis dikirim ke BioLab Cloud bila token tersambung).",
                color = p.textMuted,
                fontSize = 11.4.sp
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                UiPill("Stop Kopi 16.45", onClick = { onQuickPreset("Kafein", "Stop kopi sebelum batas kafein harian", false) })
                UiPill("Tenis Malam", onClick = { onQuickPreset("Tenis Malam", "Sesi tenis malam", false) })
                UiPill("Kerja Fokus", onClick = { onQuickPreset("Fokus Berat", "Sesi kerja intensif", false) })
                UiPill("Kurang Fit (Kecualikan)", onClick = { onQuickPreset("Kurang Fit", "Dikecualikan dari Baseline 28H", true) })
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CleanInputBox(
                    value = customNote,
                    placeholder = "Tulis catatan konteks harian...",
                    onValueChange = { customNote = it },
                    modifier = Modifier.weight(1f)
                )
                UiPill(
                    text = "Simpan",
                    selected = customNote.isNotBlank(),
                    onClick = {
                        if (customNote.isNotBlank()) {
                            onQuickPreset("Catatan", customNote.trim(), false)
                            customNote = ""
                        }
                    }
                )
            }
        }

        GlassCard(padding = PaddingValues(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (n1.isActive) "Uji Mandiri N=1 · ${n1.title}" else "Uji Mandiri N=1 & Sensor Layar",
                        color = p.textPrimary,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = n1.statusText,
                        color = p.textSecondary,
                        fontSize = 11.8.sp
                    )
                    val screenText = when {
                        !state.passiveTelemetry.hasUsagePermission -> "Deteksi jam layar mati: belum aktif (butuh Izin Layar)"
                        screenOff != null -> "Layar perangkat terakhir mati semalam: $screenOff WIB"
                        else -> "Deteksi jam layar mati aktif · menunggu rekaman malam"
                    }
                    Text(text = screenText, color = p.textMuted, fontSize = 11.2.sp)
                }
                if (!state.passiveTelemetry.hasUsagePermission) {
                    Spacer(Modifier.width(6.dp))
                    UiPill("Izin Layar", onClick = onOpenUsageSettings)
                }
            }
            if (n1.isActive) {
                Spacer(Modifier.height(10.dp))
                Box(modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(p.navTrack)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth((n1.completedDays.toFloat() / n1.targetDays.toFloat()).coerceIn(0.05f, 1f))
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(p.emeraldRecovery)
                    )
                }
            }
        }

        GlassCard(padding = PaddingValues(18.dp)) {
            Text("Linimasa Jurnal", color = p.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            if (state.journalEvents.isEmpty()) {
                WhisperBox(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Belum ada catatan di linimasa jurnal.",
                        color = p.textMuted,
                        fontSize = 12.2.sp
                    )
                }
            } else {
                state.journalEvents.take(15).forEach { ev ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${ev.date} · ${ev.category}", color = p.textPrimary, fontSize = 12.6.sp, fontWeight = FontWeight.Medium)
                            Text(ev.note, color = p.textSecondary, fontSize = 11.8.sp)
                        }
                        UiPill("Hapus", onClick = { onDeleteJournal(ev.id) })
                    }
                }
            }
        }
    }
}

/**
 * FITUR-04: Honest Zero-Dummy Lab & MCU Panel + Guardrail-Compliant AI Lab MCU Draft Extractor
 * - Never auto-saves unconfirmed lab values! Every AI-extracted biomarker sits in an editable draft card
 *   requiring an explicit user tap on `Konfirmasi Simpan` before writing to `healthRecords`.
 */
@Composable
private fun LabMcuSection(
    state: BiolabUiState,
    onAddLab: (String, String, String) -> Unit,
    onDeleteLab: (Long) -> Unit,
    onExtractLabFromText: (String) -> Unit,
    onUpdateDraft: (String, String, String, String) -> Unit,
    onConfirmDraft: (LabMcuExtractedDraft) -> Unit,
    onDismissDraft: (String) -> Unit
) {
    val p = LocalLiquidPalette.current
    var paramInput by remember { mutableStateOf("") }
    var valInput by remember { mutableStateOf("") }
    var rawPasteLabText by remember { mutableStateOf("") }
    var showAiExtractorBox by rememberSaveable { mutableStateOf(false) }
    val intake = state.sharedLabIntake

    GlassCard(padding = PaddingValues(18.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Panel Lab & MCU", color = p.textPrimary, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold)
            UiPill(
                text = if (showAiExtractorBox) "Tutup Ekstraktor AI" else "Ekstrak Draf AI ✦",
                selected = showAiExtractorBox || intake.drafts.isNotEmpty(),
                onClick = { showAiExtractorBox = !showAiExtractorBox }
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Bagikan PDF/foto hasil Lab lewat Share Sheet Android ke Gayuh Health atau tempel teks hasil MCU untuk diekstrak menjadi draf yang wajib kamu konfirmasi sebelum disimpan.",
            color = p.textMuted,
            fontSize = 11.2.sp,
            lineHeight = 16.sp
        )

        if (showAiExtractorBox || intake.isProcessing || intake.statusMessage.isNotBlank() || intake.drafts.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            WhisperBox(modifier = Modifier.fillMaxWidth()) {
                if (intake.sourceFileName.isNotBlank()) {
                    Text(
                        text = "Sumber: ${intake.sourceFileName}${intake.r2Key?.let { " · R2 ✓" }.orEmpty()}",
                        color = p.indigoSport,
                        fontSize = 11.4.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(4.dp))
                }
                if (intake.statusMessage.isNotBlank()) {
                    Text(
                        text = intake.statusMessage,
                        color = if (intake.isProcessing) p.amberContext else p.emeraldRecovery,
                        fontSize = 11.6.sp,
                        lineHeight = 16.5.sp
                    )
                    Spacer(Modifier.height(8.dp))
                }

                if (showAiExtractorBox) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CleanInputBox(
                            value = rawPasteLabText,
                            placeholder = "Tempel baris teks hasil Lab MCU (mis. HbA1c 5.3% | LDL 108 mg/dL)...",
                            onValueChange = { rawPasteLabText = it },
                            modifier = Modifier.weight(1f)
                        )
                        UiPill(
                            text = if (intake.isProcessing) "Proses..." else "Buat Draf",
                            selected = rawPasteLabText.isNotBlank() && !intake.isProcessing,
                            onClick = {
                                if (rawPasteLabText.isNotBlank() && !intake.isProcessing) {
                                    onExtractLabFromText(rawPasteLabText)
                                    rawPasteLabText = ""
                                }
                            }
                        )
                    }
                }

                if (intake.drafts.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Tinjau & Edit Draf Biomarker (Belum Tersimpan ke Rekam Medis):",
                        color = p.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(6.dp))
                    intake.drafts.forEach { d ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(p.surfaceElevated)
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                CleanInputBox(
                                    value = d.parameter,
                                    placeholder = "Parameter",
                                    onValueChange = { onUpdateDraft(d.id, it, d.valueText, d.referenceRange) },
                                    modifier = Modifier.weight(1.1f)
                                )
                                CleanInputBox(
                                    value = d.valueText,
                                    placeholder = "Nilai & satuan",
                                    onValueChange = { onUpdateDraft(d.id, d.parameter, it, d.referenceRange) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CleanInputBox(
                                    value = d.referenceRange,
                                    placeholder = "Rujukan normal",
                                    onValueChange = { onUpdateDraft(d.id, d.parameter, d.valueText, it) },
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(6.dp))
                                UiPill("Abaikan", onClick = { onDismissDraft(d.id) })
                                Spacer(Modifier.width(4.dp))
                                UiPill(
                                    text = "Konfirmasi Simpan ✓",
                                    tone = SemanticTone.RECOVERY,
                                    selected = true,
                                    onClick = { onConfirmDraft(d) }
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        if (state.labMarkers.isEmpty()) {
            WhisperBox(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Belum ada hasil pemeriksaan Lab atau MCU yang tercatat.",
                    color = p.textMuted,
                    fontSize = 12.2.sp
                )
            }
            Spacer(Modifier.height(10.dp))
        } else {
            state.labMarkers.forEach { m ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(m.parameter, color = p.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Text(m.valueText, color = p.toneColor(m.tone), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Text("${m.date} · ${m.referenceRange}", color = p.textMuted, fontSize = 11.sp)
                    }
                    UiPill("Hapus", onClick = { onDeleteLab(m.id) })
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CleanInputBox(paramInput, "Parameter MCU", { paramInput = it }, Modifier.weight(1.2f))
            CleanInputBox(valInput, "Nilai & satuan", { valInput = it }, Modifier.weight(1f))
            UiPill(
                text = "Tambah",
                selected = paramInput.isNotBlank() && valInput.isNotBlank(),
                onClick = {
                    if (paramInput.isNotBlank() && valInput.isNotBlank()) {
                        onAddLab(paramInput, valInput, "MCU Pribadi")
                        paramInput = ""
                        valInput = ""
                    }
                }
            )
        }
    }
}

/**
 * FITUR-04: Sovereign Global Vector Memory Vault Explorer (`v1.5.0`)
 * - Direct in-app CRUD parity with `Nexus Synapse v1.1.0` over `user_habits` (versioned + pinned) & `vault_items` (1024-d `bge-m3`).
 */
@Composable
private fun GlobalVectorMemoryVaultSection(
    state: BiolabUiState,
    onRefreshVault: () -> Unit,
    onAddPinnedFact: (String, String) -> Unit,
    onTogglePinHabit: (String, Boolean) -> Unit,
    onArchiveHabit: (String) -> Unit,
    onArchiveVector: (String) -> Unit,
    onConsolidateVault: () -> Unit
) {
    val p = LocalLiquidPalette.current
    val gv = state.globalVault
    var newFactText by remember { mutableStateOf("") }
    var chosenScope by remember { mutableStateOf("BIOLAB") }
    var showVectors by rememberSaveable { mutableStateOf(false) }

    GlassCard(padding = PaddingValues(18.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Brankas Memori Vektor Global (v1.8.2)",
                    color = p.textPrimary,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = gv.summaryLine,
                    color = p.textMuted,
                    fontSize = 11.2.sp,
                    lineHeight = 15.5.sp
                )
            }
            Spacer(Modifier.width(6.dp))
            UiPill(
                text = if (gv.isLoading) "Memuat..." else "Segarkan ↻",
                selected = true,
                onClick = { if (!gv.isLoading) onRefreshVault() }
            )
        }

        if (gv.statusMessage.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            WhisperBox(modifier = Modifier.fillMaxWidth()) {
                Text(gv.statusMessage, color = p.emeraldRecovery, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("BIOLAB", "GLOBAL", "WORK").forEach { sc ->
                UiPill(
                    text = "Domain $sc",
                    selected = chosenScope == sc,
                    onClick = { chosenScope = sc }
                )
            }
            UiPill(text = "Konsolidasi Duplikat", onClick = onConsolidateVault)
            UiPill(
                text = if (showVectors) "Sembunyikan Vektor" else "Vektor 1024-d (${gv.vectors.size})",
                selected = showVectors,
                onClick = { showVectors = !showVectors }
            )
        }

        Spacer(Modifier.height(9.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CleanInputBox(
                value = newFactText,
                placeholder = "Sematkan fakta/jadwal permanen lintas aplikasi ($chosenScope)...",
                onValueChange = { newFactText = it },
                modifier = Modifier.weight(1f)
            )
            UiPill(
                text = "Pin + Simpan",
                selected = newFactText.isNotBlank(),
                onClick = {
                    if (newFactText.isNotBlank()) {
                        onAddPinnedFact(chosenScope, newFactText)
                        newFactText = ""
                    }
                }
            )
        }

        if (gv.habits.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Memori Kanon Ber-versi (${gv.habits.size}):",
                color = p.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(6.dp))
            gv.habits.take(16).forEach { h ->
                WhisperBox(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 7.dp),
                    padding = PaddingValues(11.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            UiPill(
                                text = "${h.domainScope} · v${h.version}",
                                tone = if (h.pinned) SemanticTone.RECOVERY else SemanticTone.SPORT
                            )
                            if (h.topicKey.isNotBlank()) {
                                UiPill(text = h.topicKey, tone = SemanticTone.SLEEP)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            UiPill(
                                text = if (h.pinned) "📌 Pinned" else "Pin",
                                selected = h.pinned,
                                onClick = { onTogglePinHabit(h.id, !h.pinned) }
                            )
                            UiPill(text = "Arsip", onClick = { onArchiveHabit(h.id) })
                        }
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = AiTextCleaner.tidyUiCardText(h.cleanFact),
                        color = p.textPrimary,
                        fontSize = 12.8.sp,
                        lineHeight = 19.sp
                    )
                }
            }
        }

        if (showVectors && gv.vectors.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Indeks Semantik pgvector bge-m3 1024-d (${gv.vectors.size}):",
                color = p.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(6.dp))
            gv.vectors.take(12).forEach { v ->
                WhisperBox(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 7.dp),
                    padding = PaddingValues(11.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${v.category} · ${v.title}",
                            color = p.indigoSport,
                            fontSize = 11.4.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        UiPill(text = "Arsip", onClick = { onArchiveVector(v.id) })
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(AiTextCleaner.tidyUiCardText(v.summary), color = p.textPrimary, fontSize = 12.5.sp, lineHeight = 18.8.sp)
                }
            }
        }
    }
}

@Composable
private fun ActivityDetailSheetDialog(
    session: SportSessionRecord,
    onUpdateSrpe: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val p = LocalLiquidPalette.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(p.bgPrimary)
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                UiPill("← Kembali", onClick = onDismiss)
                UiPill(session.verdictBadge, tone = session.verdictTone)
            }

            Text(session.title, color = p.textPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("${session.badge} · ${session.date} · ${session.startWib}", color = p.textMuted, fontSize = 12.5.sp)

            if (session.gpsTrackNormalized.isNotEmpty()) {
                GpsRouteVectorCard(track = session.gpsTrackNormalized)
            }

            if (session.insightExecution.isNotBlank()) {
                GlassCard(padding = PaddingValues(16.dp)) {
                    Text("Analisis Pasca-Olahraga BioLab", color = p.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    Text(AiTextCleaner.tidyUiCardText(session.insightExecution), color = p.textSecondary, fontSize = 13.sp, lineHeight = 19.8.sp)
                }
            }

            GlassCard(padding = PaddingValues(16.dp)) {
                Text("Metrik Lengkap Forerunner 965", color = p.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text("Durasi: ${Fmt.dec1(session.durationMinutes)} mnt · TRIMP ${Fmt.dec0(session.trimp)}", color = p.textSecondary, fontSize = 12.5.sp)
                if (session.distanceKm != null) {
                    Text("Jarak & Pace: ${Fmt.dec2(session.distanceKm)} km · ${session.pacePerKm ?: "—"}", color = p.textSecondary, fontSize = 12.5.sp)
                }
                if (session.avgHr > 0) {
                    Text("Detak Jantung: ${session.avgHr} / ${session.maxHr} bpm", color = p.textSecondary, fontSize = 12.5.sp)
                }
                if (session.avgPowerW != null || session.avgCadenceSpm != null || session.gctMs != null) {
                    val dyn = listOfNotNull(
                        session.avgPowerW?.let { "$it W" },
                        session.avgCadenceSpm?.let { "$it spm" },
                        session.gctMs?.let { "GCT $it ms" },
                        session.strideMeters?.let { "Stride ${Fmt.dec2(it)} m" }
                    ).joinToString(" · ")
                    Text("Dinamika: $dyn", color = p.textSecondary, fontSize = 12.5.sp)
                }
                if (session.elevationGainM != null || session.caloriesKcal != null) {
                    val extra = listOfNotNull(
                        session.elevationGainM?.let { "Elevasi +$it m" },
                        session.caloriesKcal?.let { "$it kkal" }
                    ).joinToString(" · ")
                    Text("Energi & Rute: $extra", color = p.textSecondary, fontSize = 12.5.sp)
                }
                if (session.aerobicTe != null) {
                    Text("Training Effect: Aerobik ${Fmt.dec1(session.aerobicTe)} · Anaerobik ${Fmt.dec1(session.anaerobicTe ?: 0.0)}", color = p.textSecondary, fontSize = 12.5.sp)
                }
            }

            GlassCard(padding = PaddingValues(16.dp)) {
                val curRpe = session.srpeRating
                Text(
                    text = if (curRpe != null) "Beban Subjektif sRPE Tersimpan ($curRpe/10)" else "Catat Beban Subjektif sRPE (1–10)",
                    color = p.textPrimary,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Tersimpan permanen di SQLite perangkat & disinkronkan ke jurnal BioLab Cloud.",
                    color = p.textMuted,
                    fontSize = 11.2.sp
                )
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..10).forEach { rpe ->
                        UiPill("RPE $rpe", selected = session.srpeRating == rpe, onClick = { onUpdateSrpe(rpe) })
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsTtsAndApiKeysDialog(
    initialTab: Int,
    speakers: List<TtsSpeakerOption>,
    selectedSpeakerId: String,
    speechRate: Float,
    speechPitch: Float,
    isCircadian: Boolean,
    unhingedFreeMode: Boolean,
    providerQuotas: List<ProviderTokenQuota>,
    feedbackMessage: String,
    initialNexusUrl: String,
    initialBiolabUrl: String,
    initialSyncToken: String,
    initialHmacSecret: String,
    onSelectSpeaker: (String) -> Unit,
    onChangeRate: (Float) -> Unit,
    onChangePitch: (Float) -> Unit,
    onPreviewVoice: () -> Unit,
    onToggleCircadian: () -> Unit,
    onToggleUnhinged: () -> Unit,
    onPushProviderKey: (String, String) -> Unit,
    onRunFullCloudTest: () -> Unit,
    onSaveEndpoints: (String, String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val p = LocalLiquidPalette.current
    var tab by remember { mutableIntStateOf(initialTab) }

    var geminiKey by remember { mutableStateOf("") }
    var openaiKey by remember { mutableStateOf("") }
    var claudeKey by remember { mutableStateOf("") }

    var nexusUrl by remember { mutableStateOf(initialNexusUrl) }
    var biolabUrl by remember { mutableStateOf(initialBiolabUrl) }
    var syncToken by remember { mutableStateOf(initialSyncToken) }
    var hmacSecret by remember { mutableStateOf(initialHmacSecret) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x77000000))
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 640.dp),
                cornerRadius = 28.dp,
                padding = PaddingValues(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Setelan Gayuh Health v1.8.1", color = p.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    UiPill("Tutup", onClick = onDismiss)
                }

                Spacer(Modifier.height(12.dp))

                FluidSlidingSegmentBar(
                    labels = listOf("Suara & Mode AI", "API Keys & Token"),
                    selectedIndex = tab,
                    onSelect = { tab = it }
                )

                Spacer(Modifier.height(14.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (tab == 0) {
                        WhisperBox(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Mode AI Bebas + Memori Vektor Global", color = p.textPrimary, fontSize = 13.2.sp, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = "Bebas mengobrol topik apa saja sekaligus terhubung ke Sovereign Global Vector Memory v1.5.0 lintas aplikasi",
                                        color = p.textMuted,
                                        fontSize = 11.sp,
                                        lineHeight = 15.5.sp
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                UiPill(
                                    text = if (unhingedFreeMode) "Bebas ✓" else "Fokus Data",
                                    selected = unhingedFreeMode,
                                    onClick = onToggleUnhinged
                                )
                            }
                        }

                        Text(
                            text = "Kecepatan Bicara: ${Fmt.dec2(speechRate.toDouble())}x",
                            color = p.textPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Slider(
                            value = speechRate,
                            onValueChange = onChangeRate,
                            valueRange = 0.70f..1.55f,
                            colors = SliderDefaults.colors(
                                thumbColor = p.actionButtonBg,
                                activeTrackColor = p.indigoSport
                            )
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(0.85f to "0,85x Santai", 1.00f to "1,0x Normal", 1.15f to "1,15x Gesit", 1.30f to "1,3x Cepat").forEach { (r, lbl) ->
                                UiPill(
                                    text = lbl,
                                    selected = abs(speechRate - r) < 0.04f,
                                    onClick = { onChangeRate(r) }
                                )
                            }
                        }

                        Text(
                            text = "Nada Suara (Pitch): ${Fmt.dec2(speechPitch.toDouble())}x",
                            color = p.textPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            UiPill("0,88x Bariton", selected = speechPitch < 0.94f, onClick = { onChangePitch(0.88f) })
                            UiPill("1,00x Natural", selected = speechPitch in 0.94f..1.05f, onClick = { onChangePitch(1.00f) })
                            UiPill("1,10x Jernih", selected = speechPitch > 1.05f, onClick = { onChangePitch(1.10f) })
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Model Penutur Bahasa Indonesia", color = p.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                            UiPill("Tes Suara ▶", selected = true, onClick = onPreviewVoice)
                        }

                        speakers.forEach { sp ->
                            val isChosen = sp.id == selectedSpeakerId
                            WhisperBox(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .liquidBounceClick { onSelectSpeaker(sp.id) }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(sp.displayName, color = p.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                        Text(sp.subtitle, color = p.textMuted, fontSize = 11.sp)
                                    }
                                    if (isChosen) {
                                        UiPill("Aktif", tone = SemanticTone.RECOVERY)
                                    }
                                }
                            }
                        }

                        WhisperBox(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Mode Malam Circadian 620nm", color = p.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                    Text("Layar merah-amber bebas cahaya biru", color = p.textMuted, fontSize = 11.sp)
                                }
                                UiPill(
                                    text = if (isCircadian) "Aktif" else "Matikan",
                                    selected = isCircadian,
                                    onClick = onToggleCircadian
                                )
                            }
                        }
                    } else {
                        if (feedbackMessage.isNotBlank()) {
                            WhisperBox(modifier = Modifier.fillMaxWidth()) {
                                Text(feedbackMessage, color = p.indigoSport, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            }
                        }

                        Text("1. Token Akses Data Garmin Asli & Memori Global", color = p.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "Isi BIOLAB_SYNC_TOKEN & DEVICE_HMAC_SECRET untuk menarik seluruh data Garmin FR965 asli serta menyambungkan Memori Vektor Global v1.5.0.",
                            color = p.textMuted,
                            fontSize = 11.2.sp,
                            lineHeight = 16.sp
                        )
                        CleanInputBox(syncToken, "BIOLAB_SYNC_TOKEN (Wajib untuk Garmin & PDF)", { syncToken = it }, isSecret = true)
                        CleanInputBox(hmacSecret, "DEVICE_HMAC_SECRET (Untuk Memori Global & Admin Vault)", { hmacSecret = it }, isSecret = true)
                        CleanInputBox(biolabUrl, "https://gayuh-biolab.pages.dev", { biolabUrl = it })
                        CleanInputBox(nexusUrl, "https://tricore-nexus.pages.dev", { nexusUrl = it })
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            UiPill(text = "Tes Semua Koneksi", onClick = onRunFullCloudTest)
                            UiPill(
                                text = "Simpan & Sinkronkan",
                                selected = true,
                                onClick = { onSaveEndpoints(nexusUrl, biolabUrl, syncToken, hmacSecret) }
                            )
                        }

                        Spacer(Modifier.height(4.dp))
                        val hasGem = providerQuotas.any { it.provider == "gemini" && it.hasEncryptedKey }
                        val hasOai = providerQuotas.any { it.provider == "openai" && it.hasEncryptedKey }
                        val hasCld = providerQuotas.any { it.provider == "claude" && it.hasEncryptedKey }

                        Text("2. Cloud Vault Provider Keys (AES-256-GCM)", color = p.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "Seluruh diskusi di Gayuh Health v1.8.0 melewati Cloud Vector Memory v1.5.0 secara default; key lokal di Keystore dipakai sebagai jalur cadangan bila Cloud sedang offline.",
                            color = p.textMuted,
                            fontSize = 11.2.sp,
                            lineHeight = 16.sp
                        )

                        ProviderKeyRow("Google Gemini (AIza...)", hasGem, geminiKey, { geminiKey = it }) {
                            onPushProviderKey("gemini", geminiKey)
                            geminiKey = ""
                        }
                        ProviderKeyRow("OpenAI (sk-proj-...)", hasOai, openaiKey, { openaiKey = it }) {
                            onPushProviderKey("openai", openaiKey)
                            openaiKey = ""
                        }
                        ProviderKeyRow("Anthropic Claude (sk-ant-...)", hasCld, claudeKey, { claudeKey = it }) {
                            onPushProviderKey("claude", claudeKey)
                            claudeKey = ""
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProviderKeyRow(
    label: String,
    alreadyInCloud: Boolean,
    value: String,
    onChange: (String) -> Unit,
    onSave: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, color = LocalLiquidPalette.current.textSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
            UiPill(
                text = if (alreadyInCloud) "Tertanam di Cloud ✓" else "Cek / Isi",
                tone = if (alreadyInCloud) SemanticTone.RECOVERY else SemanticTone.CONTEXT
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CleanInputBox(
                value = value,
                placeholder = if (alreadyInCloud) "Aktif di Cloud (tempel untuk perbarui)" else "Tempel API Key...",
                onValueChange = onChange,
                modifier = Modifier.weight(1f),
                isSecret = true
            )
            UiPill(if (alreadyInCloud) "Perbarui" else "Tes & Simpan", selected = value.isNotBlank(), onClick = onSave)
        }
    }
}

@Composable
private fun CleanInputBox(
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    isSecret: Boolean = false
) {
    val p = LocalLiquidPalette.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(p.whisperBg)
            .border(1.dp, p.borderSubtle, RoundedCornerShape(13.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        if (value.isEmpty()) {
            Text(placeholder, color = p.textMuted, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            visualTransformation = if (isSecret) PasswordVisualTransformation() else VisualTransformation.None,
            textStyle = TextStyle(color = p.textPrimary, fontSize = 12.8.sp),
            cursorBrush = SolidColor(p.indigoSport),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
