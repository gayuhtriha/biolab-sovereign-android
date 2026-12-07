package id.gayuh.biolab.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import id.gayuh.biolab.data.LiquidThemeMode
import id.gayuh.biolab.data.MainSegment
import id.gayuh.biolab.data.NativeAppMode
import id.gayuh.biolab.data.ScienceEngineF01ToF08
import id.gayuh.biolab.data.SemanticTone
import id.gayuh.biolab.data.SportSessionRecord
import id.gayuh.biolab.network.WssConnectionState
import id.gayuh.biolab.ui.components.AnimatedWeatherSystemCard
import id.gayuh.biolab.ui.components.BaselinePositionTile
import id.gayuh.biolab.ui.components.ChatVisualBlockCard
import id.gayuh.biolab.ui.components.GpsRouteVectorCard
import id.gayuh.biolab.ui.components.HeartRateHeatmap24h
import id.gayuh.biolab.ui.components.LiquidBrandEmblem
import id.gayuh.biolab.ui.components.MonitoringDashboardTab
import id.gayuh.biolab.ui.components.PdfSealIcon
import id.gayuh.biolab.ui.components.ScrubbableTrendChart120fps
import id.gayuh.biolab.ui.components.SportInsightCard
import id.gayuh.biolab.ui.components.StepsAndAmbientRingCard
import id.gayuh.biolab.ui.components.VaultShieldIcon
import id.gayuh.biolab.ui.shader.LiquidPearlHeroOrb
import id.gayuh.biolab.ui.shader.MiniSolidPearlOrb
import id.gayuh.biolab.ui.theme.FluidSlidingSegmentBar
import id.gayuh.biolab.ui.theme.GlassCard
import id.gayuh.biolab.ui.theme.LiquidPearlTheme
import id.gayuh.biolab.ui.theme.LiquidSpringDrawer
import id.gayuh.biolab.ui.theme.LocalLiquidPalette
import id.gayuh.biolab.ui.theme.UiPill
import id.gayuh.biolab.ui.theme.liquidBounceClick
import id.gayuh.biolab.ui.theme.toneColor
import id.gayuh.biolab.voice.VoiceOrbMode

@Composable
fun BiolabSovereignApp(
    viewModel: BiolabViewModel,
    onRequestVoiceMic: () -> Unit,
    onAuthenticateBiometricVault: () -> Unit,
    onOpenUsageStatsSettings: () -> Unit,
    onOpenExternalUrl: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val voiceMode by viewModel.voiceController.orbMode.collectAsState()
    val voiceAmp by viewModel.voiceController.voiceAmplitude.collectAsState()
    val livePartial by viewModel.voiceController.livePartialTranscript.collectAsState()
    val teleprompter by viewModel.voiceController.spokenTeleprompterSentence.collectAsState()
    val ttsMuted by viewModel.voiceController.ttsMuted.collectAsState()

    val isCircadian = state.nativeMode == NativeAppMode.NIGHT_CIRCADIAN

    LiquidPearlTheme(
        mode = state.themeMode,
        isCircadianNight = isCircadian
    ) {
        val p = LocalLiquidPalette.current

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(p.bgPrimary, p.bgSecondary, p.bgPrimary)
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                // 1. BREATHABLE LIQUID GLASS HEADER (Zero overlapping pills!)
                TopSovereignHeader(
                    syncText = state.syncStatusText,
                    isSyncing = state.isSyncing,
                    wssConnected = state.wssState == WssConnectionState.READY,
                    themeMode = state.themeMode,
                    isCircadian = isCircadian,
                    onToggleTheme = {
                        val next = if (state.themeMode == LiquidThemeMode.PEARL_DARK) {
                            LiquidThemeMode.PEARL_LIGHT
                        } else {
                            LiquidThemeMode.PEARL_DARK
                        }
                        viewModel.setThemeMode(next)
                    },
                    onSyncNow = { viewModel.triggerFullGarminAndCloudSync() },
                    onOpenVault = onAuthenticateBiometricVault
                )

                // 2. NATIVE ANDROID MODES STRIP
                NativeModesHorizontalBar(
                    activeMode = state.nativeMode,
                    onSelectMode = { viewModel.setNativeMode(it) },
                    onLaunchLiveVoice = onRequestVoiceMic
                )

                // 3. PURE TYPOGRAPHIC 5-SEGMENT BAR WITH 120FPS SPRING SLIDING PILL
                val segments = MainSegment.entries
                val segmentLabels = listOf("Hari Ini", "Tren", "Jurnal", "Monitor", "Mesin")
                FluidSlidingSegmentBar(
                    labels = segmentLabels,
                    selectedIndex = segments.indexOf(state.activeSegment).coerceAtLeast(0),
                    onSelect = { idx -> viewModel.selectSegment(segments[idx]) },
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )

                // 4. DIRECTIONAL 120FPS SPRING ANIMATED SEGMENT CONTENT
                Box(modifier = Modifier.weight(1f)) {
                    AnimatedContent(
                        targetState = state.activeSegment,
                        transitionSpec = {
                            val forward = targetState.ordinal >= initialState.ordinal
                            val enterSlide = slideInHorizontally(
                                animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f)
                            ) { fullW -> if (forward) fullW / 4 else -fullW / 4 } +
                                fadeIn(spring(stiffness = Spring.StiffnessMedium))
                            val exitSlide = slideOutHorizontally(
                                animationSpec = spring(dampingRatio = 0.86f, stiffness = 420f)
                            ) { fullW -> if (forward) -fullW / 5 else fullW / 5 } +
                                fadeOut(spring(stiffness = Spring.StiffnessMedium))
                            (enterSlide togetherWith exitSlide).using(SizeTransform(clip = false))
                        },
                        label = "segmentFluidTransition"
                    ) { seg ->
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 14.dp,
                                end = 14.dp,
                                top = 6.dp,
                                bottom = 186.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(13.dp)
                        ) {
                            when (seg) {
                                MainSegment.HARI_INI -> {
                                    item(key = "hero_pearl") {
                                        HeroLiquidPearlSection(
                                            state = state,
                                            voiceAmplitude = voiceAmp,
                                            isCircadian = isCircadian,
                                            onSelectLens = { viewModel.setReadinessLens(it) },
                                            onFiveTapVault = onAuthenticateBiometricVault
                                        )
                                    }
                                    item(key = "animated_weather") {
                                        AnimatedWeatherSystemCard(
                                            weather = state.weather,
                                            onSelectPreviewCondition = { viewModel.previewWeatherCondition(it) },
                                            onRefreshLiveWeather = { viewModel.refreshLiveWeather() }
                                        )
                                    }
                                    if (state.nativeMode == NativeAppMode.SCIENCE_F01_F08) {
                                        item(key = "quick_science_banner") {
                                            ScienceQuickOverlayCard(state = state)
                                        }
                                    }
                                    item(key = "core_6_baselines") {
                                        CoreBiometricGrid6(state = state)
                                    }
                                    item(key = "steps_ambient_ring") {
                                        StepsAndAmbientRingCard(
                                            summary = state.webExtra.stepsAmbient,
                                            onJumpToTrends = { viewModel.selectSegment(MainSegment.TREN_OLAHRAGA) }
                                        )
                                    }
                                    item(key = "hr_heatmap_24h") {
                                        HeartRateHeatmap24h()
                                    }
                                    item(key = "web_parity_drawers") {
                                        DashboardWebParityDrawers(
                                            state = state,
                                            biolabBaseUrl = viewModel.vault.biolabWebUrl,
                                            onUpdateSim = { l, s -> viewModel.updateSimulatorChoices(l, s) },
                                            onOpenPdfUrl = onOpenExternalUrl
                                        )
                                    }
                                }

                                MainSegment.TREN_OLAHRAGA -> {
                                    item(key = "trend_interactive_chart") {
                                        TrendsInteractiveSection(
                                            state = state,
                                            onSelectRange = { viewModel.setTrendRange(it) },
                                            onSelectMetric = { viewModel.setSelectedTrendMetric(it) }
                                        )
                                    }
                                    item(key = "sleep_and_weekly_plan") {
                                        TrendsSleepAndAdaptivePlanSection(state = state)
                                    }
                                    item(key = "sport_filter_and_cards") {
                                        SportsListSection(
                                            state = state,
                                            onSelectFilter = { viewModel.setSportCategoryFilter(it) },
                                            onOpenDetail = { viewModel.openSportDetail(it) }
                                        )
                                    }
                                    item(key = "monthly_and_records") {
                                        MonthlyMediansAndAllTimeRecordsSection(state = state)
                                    }
                                }

                                MainSegment.JURNAL_LAB -> {
                                    item(key = "journal_quick_tap") {
                                        JournalAndN1Section(
                                            state = state,
                                            onQuickPreset = { cat, note, excl ->
                                                viewModel.logQuickJournalPreset(cat, note, excl)
                                            },
                                            onIncrementN1 = { viewModel.incrementN1Compliance() },
                                            onOpenUsageSettings = onOpenUsageStatsSettings
                                        )
                                    }
                                    item(key = "lab_mcu_section") {
                                        LabMcuAndGlossarySection(
                                            state = state,
                                            onAddLab = { param, v, ref ->
                                                viewModel.addLabMarkerEntry(param, v, ref)
                                            }
                                        )
                                    }
                                }

                                MainSegment.MONITORING -> {
                                    item(key = "dedicated_monitoring_tab") {
                                        MonitoringDashboardTab(
                                            snapshot = state.monitoring,
                                            githubRepoSlug = viewModel.vault.githubRepoSlug,
                                            onProbeNow = { viewModel.probeMonitoringNow() },
                                            onOpenGitHubReleases = {
                                                onOpenExternalUrl("https://github.com/${viewModel.vault.githubRepoSlug}/releases")
                                            },
                                            onOpenVaultSettings = onAuthenticateBiometricVault
                                        )
                                    }
                                }

                                MainSegment.MESIN_NATIVE -> {
                                    item(key = "native_engine_tab") {
                                        NativeEngineAndScienceTab(
                                            state = state,
                                            hasVaultAuth = viewModel.vault.hasAuthCredentials(),
                                            onOpenBiometricVault = onAuthenticateBiometricVault,
                                            onOpenUsageSettings = onOpenUsageStatsSettings,
                                            onOpenWebBiolab = { onOpenExternalUrl(viewModel.vault.biolabWebUrl) },
                                            onOpenWebNexus = { onOpenExternalUrl(viewModel.vault.nexusBaseUrl) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 5. PERSISTENT BOTTOM 3-CORTEX DIRECT CONVERSATIONAL CARD (Solid Liquid Pearl Orb!)
                    PersistentBottom3CortexBar(
                        state = state,
                        voiceMode = voiceMode,
                        isCircadian = isCircadian,
                        onSendQuestion = { q -> viewModel.submitChatQuestion(q, source = "text") },
                        onLaunchVoiceSanctuary = onRequestVoiceMic,
                        onBargeIn = { viewModel.voiceController.bargeInStop() },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }

            // 6. FULL-SCREEN ACTIVITY DETAIL DIALOG (GPS Route + Splits + FR965 Dynamics + sRPE)
            state.selectedSportDetail?.let { session ->
                ActivityDetailSheetDialog(
                    session = session,
                    onUpdateSrpe = { rpe -> viewModel.updateSportSrpe(session.id, rpe) },
                    onDismiss = { viewModel.openSportDetail(null) }
                )
            }

            // 7. FULL-SCREEN 120HZ NEURAL VOICE SANCTUARY (Live WSS + Barge-In + Teleprompter)
            if (state.showVoiceSanctuary) {
                NeuralVoiceSanctuaryDialog(
                    voiceMode = voiceMode,
                    voiceAmplitude = voiceAmp,
                    partialTranscript = livePartial,
                    spokenTeleprompter = teleprompter,
                    ttsMuted = ttsMuted,
                    activeLeadModel = state.monitoring.activeRoster.scoutModel,
                    wssConnected = state.wssState == WssConnectionState.READY,
                    isCircadian = isCircadian,
                    onStartListening = onRequestVoiceMic,
                    onBargeInInterrupt = { viewModel.voiceController.bargeInStop() },
                    onToggleMute = { viewModel.voiceController.toggleMuteTts() },
                    onClose = { viewModel.setVoiceSanctuaryVisible(false) }
                )
            }

            // 8. HARDWARE KEYSTORE AES-256-GCM BIOMETRIC VAULT DIALOG
            if (state.showVaultDialog) {
                SovereignKeystoreVaultDialog(
                    initialNexusUrl = viewModel.vault.nexusBaseUrl,
                    initialBiolabUrl = viewModel.vault.biolabWebUrl,
                    initialSyncToken = viewModel.vault.biolabSyncToken,
                    initialHmacSecret = viewModel.vault.deviceHmacSecret,
                    onSave = { nUrl, bUrl, tok, hmac ->
                        viewModel.saveVaultCredentials(nUrl, bUrl, tok, hmac)
                    },
                    onDismiss = { viewModel.setVaultDialogVisible(false) }
                )
            }
        }
    }
}

@Composable
private fun TopSovereignHeader(
    syncText: String,
    isSyncing: Boolean,
    wssConnected: Boolean,
    themeMode: LiquidThemeMode,
    isCircadian: Boolean,
    onToggleTheme: () -> Unit,
    onSyncNow: () -> Unit,
    onOpenVault: () -> Unit
) {
    val p = LocalLiquidPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1f)
                .liquidBounceClick(onClick = onOpenVault)
        ) {
            LiquidBrandEmblem(size = 34.dp)
            Spacer(Modifier.width(10.dp))
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Gayuh BioLab",
                        color = p.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Spacer(Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (wssConnected) p.emeraldRecovery else p.skySleep)
                    )
                }
                Text(
                    text = syncText,
                    color = p.textMuted,
                    fontSize = 10.8.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.width(8.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            UiPill(
                text = when {
                    isCircadian -> "620nm"
                    themeMode == LiquidThemeMode.PEARL_DARK -> "Dark"
                    else -> "Light"
                },
                tone = if (isCircadian) SemanticTone.CONTEXT else SemanticTone.SLEEP,
                onClick = onToggleTheme
            )
            UiPill(
                text = if (isSyncing) "Sync..." else "Sync",
                tone = SemanticTone.RECOVERY,
                selected = isSyncing,
                onClick = onSyncNow
            )
        }
    }
}

@Composable
private fun NativeModesHorizontalBar(
    activeMode: NativeAppMode,
    onSelectMode: (NativeAppMode) -> Unit,
    onLaunchLiveVoice: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        UiPill(
            text = "Mode Harian",
            tone = SemanticTone.RECOVERY,
            selected = activeMode == NativeAppMode.DAILY,
            onClick = { onSelectMode(NativeAppMode.DAILY) }
        )
        UiPill(
            text = "Suara Live WSS",
            tone = SemanticTone.SLEEP,
            onClick = onLaunchLiveVoice
        )
        UiPill(
            text = "Radar Sains F01–F08",
            tone = SemanticTone.SPORT,
            selected = activeMode == NativeAppMode.SCIENCE_F01_F08,
            onClick = { onSelectMode(NativeAppMode.SCIENCE_F01_F08) }
        )
        UiPill(
            text = "sRPE & Cuaca",
            tone = SemanticTone.CONTEXT,
            selected = activeMode == NativeAppMode.SRPE_WEATHER,
            onClick = { onSelectMode(NativeAppMode.SRPE_WEATHER) }
        )
        UiPill(
            text = "Malam Circadian",
            tone = SemanticTone.ALERT,
            selected = activeMode == NativeAppMode.NIGHT_CIRCADIAN,
            onClick = {
                val next = if (activeMode == NativeAppMode.NIGHT_CIRCADIAN) NativeAppMode.DAILY
                else NativeAppMode.NIGHT_CIRCADIAN
                onSelectMode(next)
            }
        )
    }
}

@Composable
private fun HeroLiquidPearlSection(
    state: BiolabUiState,
    voiceAmplitude: Float,
    isCircadian: Boolean,
    onSelectLens: (Int) -> Unit,
    onFiveTapVault: () -> Unit
) {
    val p = LocalLiquidPalette.current
    val today = state.dailyRows.lastOrNull()
    val readiness = today?.readiness ?: 88
    val focusScore = (readiness - 4).coerceIn(50, 96)
    val recoveryScore = (readiness + 2).coerceIn(50, 99)

    val shownScore = when (state.readinessLensIndex) {
        1 -> focusScore
        2 -> recoveryScore
        else -> readiness
    }
    val shownTitle = when (state.readinessLensIndex) {
        1 -> "KAPASITAS FOKUS"
        2 -> "PEMULIHAN OTONOM"
        else -> "KESIAPAN HARI INI"
    }

    GlassCard(padding = PaddingValues(16.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            LiquidPearlHeroOrb(
                orbSize = 224.dp,
                voiceAmplitude = voiceAmplitude,
                isCircadianNight = isCircadian,
                isLightTheme = !p.isDark,
                onFiveTapSupernovaVault = onFiveTapVault
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = shownTitle,
                        color = Color.White.copy(alpha = 0.88f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp
                    )
                    Text(
                        text = "$shownScore",
                        color = Color.White,
                        fontSize = 54.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "HRV ${"%.0f".format(today?.hrvMs ?: 64.0)} ms · RHR ${today?.rhrBpm ?: 53} bpm",
                        color = Color.White.copy(alpha = 0.92f),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            // 3 Readiness Lenses
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                UiPill(
                    text = "Prima · $readiness",
                    tone = SemanticTone.RECOVERY,
                    selected = state.readinessLensIndex == 0,
                    onClick = { onSelectLens(0) }
                )
                UiPill(
                    text = "Fokus · $focusScore",
                    tone = SemanticTone.SLEEP,
                    selected = state.readinessLensIndex == 1,
                    onClick = { onSelectLens(1) }
                )
                UiPill(
                    text = "Pulih · $recoveryScore",
                    tone = SemanticTone.SPORT,
                    selected = state.readinessLensIndex == 2,
                    onClick = { onSelectLens(2) }
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        Text(
            text = "Pemulihan otonom seimbang, ruang fokus arsitektur & sesi aerobik terbuka lebar",
            color = p.textPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 23.sp
        )

        Spacer(Modifier.height(10.dp))

        // 3 Color-Coded Short Top Action Recommendations
        ActionProtocolRow(
            badge = "Latihan",
            text = "Lari basis Z2 40 mnt atau tenis sore (selesai sebelum 21.00 WIB)",
            tone = SemanticTone.SPORT
        )
        Spacer(Modifier.height(6.dp))
        ActionProtocolRow(
            badge = "Kognitif",
            text = "Jendela kerja fokus puncak 08.30–14.30 WIB · Stop kafein pukul 14.00",
            tone = SemanticTone.CONTEXT
        )
        Spacer(Modifier.height(6.dp))
        ActionProtocolRow(
            badge = "Tidur Malam",
            text = "Kunci layar POCO F6 pukul 22.30 WIB untuk jaga fase Deep >105 mnt",
            tone = SemanticTone.SLEEP
        )
    }
}

@Composable
private fun ActionProtocolRow(badge: String, text: String, tone: SemanticTone) {
    val p = LocalLiquidPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(p.bgSecondary.copy(alpha = 0.65f))
            .border(1.dp, p.toneColor(tone).copy(alpha = 0.28f), RoundedCornerShape(13.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        UiPill(text = badge, tone = tone)
        Spacer(Modifier.width(9.dp))
        Text(
            text = text,
            color = p.textSecondary,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun CoreBiometricGrid6(state: BiolabUiState) {
    val today = state.dailyRows.lastOrNull()
    val b = state.baseline28
    val hrv = today?.hrvMs ?: 64.0
    val rhr = today?.rhrBpm ?: 53
    val slp = today?.sleepHours ?: 7.7
    val bb = today?.bodyBatteryWake ?: 91
    val stress = today?.stressAvg ?: 24

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BaselinePositionTile(
                title = "HRV Malam",
                valueText = "${"%.0f".format(hrv)} ms",
                badgeText = "+3 ms",
                baselineLabel = "Base 28H: ${"%.0f".format(b.hrvLow)}–${"%.0f".format(b.hrvHigh)} ms",
                markerFraction = 0.68f,
                tone = SemanticTone.RECOVERY,
                modifier = Modifier.weight(1f)
            )
            BaselinePositionTile(
                title = "Detak Istirahat",
                valueText = "$rhr bpm",
                badgeText = "Tenang",
                baselineLabel = "Base 28H: ${b.rhrLow}–${b.rhrHigh} bpm",
                markerFraction = 0.42f,
                tone = SemanticTone.RECOVERY,
                modifier = Modifier.weight(1f)
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BaselinePositionTile(
                title = "Tidur Bersih",
                valueText = "${"%.1f".format(slp).replace('.', ',')} jam",
                badgeText = "Skor ${today?.sleepScore ?: 85}",
                baselineLabel = "Base 28H: 7,2–7,8 jam",
                markerFraction = 0.66f,
                tone = SemanticTone.SLEEP,
                modifier = Modifier.weight(1f)
            )
            BaselinePositionTile(
                title = "Body Battery",
                valueText = "$bb / 100",
                badgeText = "Penuh",
                baselineLabel = "Base 28H: ${b.bbLow}–${b.bbHigh}",
                markerFraction = 0.74f,
                tone = SemanticTone.RECOVERY,
                modifier = Modifier.weight(1f)
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BaselinePositionTile(
                title = "Stres Harian",
                valueText = "$stress / 100",
                badgeText = "Rileks",
                baselineLabel = "Base 28H: ${b.stressLow}–${b.stressHigh}",
                markerFraction = 0.36f,
                tone = SemanticTone.CONTEXT,
                modifier = Modifier.weight(1f)
            )
            BaselinePositionTile(
                title = "Form TSB & ACWR",
                valueText = "+4 Segar",
                badgeText = "ACWR ${"%.2f".format(state.scientificRadar?.f06UncoupledAcwr ?: 1.04).replace('.', ',')}",
                baselineLabel = "Zona Aman 0,80–1,30",
                markerFraction = 0.56f,
                tone = SemanticTone.SPORT,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun DashboardWebParityDrawers(
    state: BiolabUiState,
    biolabBaseUrl: String,
    onUpdateSim: (String, String) -> Unit,
    onOpenPdfUrl: (String) -> Unit
) {
    val p = LocalLiquidPalette.current
    val ex = state.webExtra
    var openBrief by rememberSaveable { mutableStateOf(false) }
    var openPita by rememberSaveable { mutableStateOf(false) }
    var openSim by rememberSaveable { mutableStateOf(true) }

    Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
        // Active Signal Card (`Kotak Sinyal Aktif`: Pola Wawasan Keluarga W)
        GlassCard(accentTone = SemanticTone.RECOVERY, padding = PaddingValues(15.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Pola Wawasan Pribadi (N=1 Aktif)", color = p.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
                UiPill(text = "Kausalitas 28H", tone = SemanticTone.RECOVERY)
            }
            Spacer(Modifier.height(8.dp))
            ex.polaWawasanItems.forEach { line ->
                Text(
                    text = "• $line",
                    color = p.textSecondary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }
        }

        // FP-04 Interactive 3x3 Decision Simulator Drawer
        LiquidSpringDrawer(
            title = "Simulator Keputusan Latihan (FP-04)",
            subtitleBadge = "Proyeksi Kesiapan, TSB & ACWR Besok",
            tone = SemanticTone.SPORT,
            expanded = openSim,
            onToggle = { openSim = !openSim }
        ) {
            val todayReadiness = state.dailyRows.lastOrNull()?.readiness ?: 88
            val (projScore, projTsb, projAcwr) = ScienceEngineF01ToF08.projectTomorrowReadiness(
                todayReadiness,
                state.simLoadChoice,
                state.simSleepChoice
            )

            Text("1. Beban Latihan Hari Ini", color = p.textMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                UiPill("Istirahat", SemanticTone.RECOVERY, selected = state.simLoadChoice == "rest", onClick = { onUpdateSim("rest", state.simSleepChoice) })
                UiPill("Moderat Z2", SemanticTone.SPORT, selected = state.simLoadChoice == "mod", onClick = { onUpdateSim("mod", state.simSleepChoice) })
                UiPill("Berat / Tenis", SemanticTone.ALERT, selected = state.simLoadChoice == "hard", onClick = { onUpdateSim("hard", state.simSleepChoice) })
            }

            Spacer(Modifier.height(10.dp))
            Text("2. Rencana Durasi Tidur Malam Ini", color = p.textMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                UiPill("6,2 Jam", SemanticTone.ALERT, selected = state.simSleepChoice == "short", onClick = { onUpdateSim(state.simLoadChoice, "short") })
                UiPill("7,5 Jam Ideal", SemanticTone.SLEEP, selected = state.simSleepChoice == "opt", onClick = { onUpdateSim(state.simLoadChoice, "opt") })
                UiPill("8,3 Jam Pulih", SemanticTone.RECOVERY, selected = state.simSleepChoice == "long", onClick = { onUpdateSim(state.simLoadChoice, "long") })
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(p.bgSecondary.copy(alpha = 0.75f))
                    .border(1.dp, p.borderHighlight.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Kesiapan Besok", color = p.textMuted, fontSize = 10.5.sp)
                    Text("$projScore / 100", color = p.emeraldRecovery, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                Column {
                    Text("TSB Besok", color = p.textMuted, fontSize = 10.5.sp)
                    Text("${if (projTsb >= 0) "+" else ""}$projTsb", color = p.skySleep, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                Column {
                    Text("ACWR Besok", color = p.textMuted, fontSize = 10.5.sp)
                    Text("${"%.2f".format(projAcwr).replace('.', ',')}", color = p.indigoSport, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Laci Brief Malam, Pelatih Tidur & SRI (FP-01)
        LiquidSpringDrawer(
            title = "Brief Malam & Pelatih Tidur (FP-01)",
            subtitleBadge = "Target tidur ${ex.briefMalamTargetWib} · SRI ${"%.1f".format(ex.sri14Days).replace('.', ',')}",
            tone = SemanticTone.SLEEP,
            expanded = openBrief,
            onToggle = { openBrief = !openBrief }
        ) {
            Text(ex.briefMalamHeadline, color = p.textPrimary, fontSize = 12.5.sp, lineHeight = 18.sp)
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Kebutuhan tidur dasar: ${"%.1f".format(ex.pelatihTidurNeedHours).replace('.', ',')} jam · Social Jetlag ${ex.socialJetlagMinutes} menit · Layar POCO F6 semalam mati ${state.passiveTelemetry.lastNightScreenOffWib} WIB",
                color = p.textSecondary,
                fontSize = 11.5.sp,
                lineHeight = 16.sp
            )
        }

        // Laci Pita HRV 7-Malam, Detak Malam, Kerataan Minggu & Detektor Overreaching (FP-06)
        LiquidSpringDrawer(
            title = "Pita HRV, Detak Malam & Overreaching",
            subtitleBadge = "Gulir 7M ${"%.1f".format(ex.pitaHrv7NightAvgMs).replace('.', ',')} ms · HR Min ${ex.hrMalamLowestBpm} bpm",
            tone = SemanticTone.RECOVERY,
            expanded = openPita,
            onToggle = { openPita = !openPita }
        ) {
            Text(
                text = "• Pita HRV 7 Malam: ${"%.1f".format(ex.pitaHrv7NightAvgMs).replace('.', ',')} ms di dalam pita normal ${ex.pitaHrvNormalBand} (lnRMSSD ${"%.2f".format(ex.pitaHrvLnRmssd).replace('.', ',')} · CV ${"%.1f".format(ex.pitaHrvCvPct).replace('.', ',')}%)",
                color = p.textPrimary,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
            Spacer(Modifier.height(5.dp))
            Text(
                text = "• Detak Jantung Malam: Median ${ex.hrMalamMedianBpm} bpm · Terendah semalam ${ex.hrMalamLowestBpm} bpm",
                color = p.textSecondary,
                fontSize = 12.sp
            )
            Spacer(Modifier.height(5.dp))
            Text(
                text = "• Kerataan Minggu (Monotony): ${"%.2f".format(ex.kerataanMingguMonotony).replace('.', ',')} (${ex.kerataanPercentile})",
                color = p.textSecondary,
                fontSize = 12.sp
            )
            Spacer(Modifier.height(5.dp))
            Text(
                text = "• Detektor Overreaching (FP-06): ${ex.overreachingConditionsMet} — aman dari saturasi parasimpatik.",
                color = p.emeraldRecovery,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }

        // Laporan PDF HMAC Card (Web Dashboard Footer Parity)
        GlassCard(padding = PaddingValues(15.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PdfSealIcon(tint = p.skySleep, size = 20.dp)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("Laporan PDF Bertanda Tangan HMAC", color = p.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
                    Text("Unduh 3 laporan resmi dari Edge R2 Vault Gayuh BioLab", color = p.textMuted, fontSize = 11.sp)
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                UiPill("PDF Ringkasan", SemanticTone.SLEEP, onClick = { onOpenPdfUrl(biolabBaseUrl) })
                UiPill("PDF Klinis & MCU", SemanticTone.RECOVERY, onClick = { onOpenPdfUrl(biolabBaseUrl) })
                UiPill("PDF Olahraga FR965", SemanticTone.SPORT, onClick = { onOpenPdfUrl(biolabBaseUrl) })
            }
        }
    }
}

@Composable
private fun ScienceQuickOverlayCard(state: BiolabUiState) {
    val p = LocalLiquidPalette.current
    val r = state.scientificRadar ?: return
    GlassCard(accentTone = SemanticTone.SPORT, padding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Radar Sains F01–F08 Aktif", color = p.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
            UiPill(
                text = if (r.f01MultiSignalAlert) "Pantau Sinyal" else "0 Anomali Multi-Sinyal",
                tone = if (r.f01MultiSignalAlert) SemanticTone.ALERT else SemanticTone.RECOVERY
            )
        }
        Spacer(Modifier.height(8.dp))
        r.f01Signals.forEach { sig ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 2.5.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("${sig.name} (${sig.todayValue} vs med ${sig.median28})", color = p.textSecondary, fontSize = 11.8.sp)
                Text(
                    text = "Z = ${"%+.2f".format(sig.robustZ).replace('.', ',')}",
                    color = if (sig.adverseDirection) p.roseAlert else p.emeraldRecovery,
                    fontSize = 11.8.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

@Composable
private fun TrendsInteractiveSection(
    state: BiolabUiState,
    onSelectRange: (Int) -> Unit,
    onSelectMetric: (String) -> Unit
) {
    val rows = state.dailyRows.takeLast(state.trendRangeDays)
    val b = state.baseline28
    val journalDates = state.journalEvents.map { it.date }.toSet()

    val (title, unit, series, low, high, tone) = when (state.selectedTrendMetric) {
        "RHR" -> Sextuple("Detak Jantung Istirahat", "bpm", rows.map { it.date to it.rhrBpm.toDouble() }, b.rhrLow.toDouble(), b.rhrHigh.toDouble(), SemanticTone.RECOVERY)
        "TIDUR" -> Sextuple("Durasi Tidur Malam", "jam", rows.map { it.date to it.sleepHours }, b.sleepLow, b.sleepHigh, SemanticTone.SLEEP)
        "LANGKAH" -> Sextuple("Langkah per Hari", "langkah", rows.map { it.date to it.steps.toDouble() }, 8000.0, 11000.0, SemanticTone.SPORT)
        "STRES" -> Sextuple("Stres Rata-rata", "skor", rows.map { it.date to it.stressAvg.toDouble() }, b.stressLow.toDouble(), b.stressHigh.toDouble(), SemanticTone.CONTEXT)
        "BB" -> Sextuple("Body Battery Bangun", "skor", rows.map { it.date to it.bodyBatteryWake.toDouble() }, b.bbLow.toDouble(), b.bbHigh.toDouble(), SemanticTone.RECOVERY)
        else -> Sextuple("HRV Malam Hari", "ms", rows.map { it.date to it.hrvMs }, b.hrvLow, b.hrvHigh, SemanticTone.RECOVERY)
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(7, 14, 28).forEach { d ->
                    UiPill("${d}H", SemanticTone.SLEEP, selected = state.trendRangeDays == d, onClick = { onSelectRange(d) })
                }
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                listOf("HRV", "RHR", "TIDUR", "LANGKAH", "STRES", "BB").forEach { m ->
                    UiPill(m, SemanticTone.SPORT, selected = state.selectedTrendMetric == m, onClick = { onSelectMetric(m) })
                }
            }
        }

        ScrubbableTrendChart120fps(
            title = "$title (${state.trendRangeDays} Hari)",
            unit = unit,
            points = series,
            baselineLow = low,
            baselineHigh = high,
            tone = tone,
            journalDates = journalDates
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
    GlassCard(padding = PaddingValues(15.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Keteraturan Tidur & Rencana Pekan Ini", color = p.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
            UiPill("Hutang ${"%.2f".format(r?.f03ExponentialSleepDebtHours ?: 0.21).replace('.', ',')}j", SemanticTone.SLEEP)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "• SD Jam Tidur (F02): ±${r?.f02BedtimeSdMinutes ?: 19} mnt · Titik tengah tidur ${r?.f02MidSleepWib ?: "02.22 WIB"}",
            color = p.textSecondary,
            fontSize = 12.sp
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "• Peta Pengaruh Tidur: ${state.webExtra.petaPengaruhTidurSummary}",
            color = p.textSecondary,
            fontSize = 12.sp,
            lineHeight = 17.sp
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "• ${state.webExtra.rencanaPekanIniSummary}",
            color = p.emeraldRecovery,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            lineHeight = 17.sp
        )
    }
}

@Composable
private fun SportsListSection(
    state: BiolabUiState,
    onSelectFilter: (String) -> Unit,
    onOpenDetail: (SportSessionRecord) -> Unit
) {
    val p = LocalLiquidPalette.current
    val filtered = state.sportSessions.filter {
        state.sportCategoryFilter == "semua" || it.category == state.sportCategoryFilter
    }

    Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Sesi Olahraga Forerunner 965", color = p.textPrimary, fontSize = 15.5.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                UiPill("Semua", SemanticTone.SPORT, selected = state.sportCategoryFilter == "semua", onClick = { onSelectFilter("semua") })
                UiPill("Lari", SemanticTone.RECOVERY, selected = state.sportCategoryFilter == "lari", onClick = { onSelectFilter("lari") })
                UiPill("Tenis", SemanticTone.CONTEXT, selected = state.sportCategoryFilter == "tenis", onClick = { onSelectFilter("tenis") })
            }
        }

        filtered.forEach { session ->
            SportInsightCard(session = session, onOpenFullDetail = onOpenDetail)
        }
    }
}

@Composable
private fun MonthlyMediansAndAllTimeRecordsSection(state: BiolabUiState) {
    val p = LocalLiquidPalette.current
    var openRecords by rememberSaveable { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
        GlassCard(padding = PaddingValues(15.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Tren Median Bulanan (Layer 2)", color = p.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
                UiPill("Tahan Outlier", SemanticTone.SLEEP)
            }
            Spacer(Modifier.height(9.dp))
            state.webExtra.monthlyMedians.forEach { m ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${m.monthLabel} (${m.daysRecorded} hari)", color = p.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "HRV ${m.hrvMedianMs} ms · RHR ${m.rhrMedianBpm} bpm · Tidur ${"%.1f".format(m.sleepMedianHours).replace('.', ',')}j · ${m.stepsMedian} langkah",
                            color = p.textMuted,
                            fontSize = 11.sp
                        )
                    }
                    UiPill(m.deltaLabel, if (m.improved) SemanticTone.RECOVERY else SemanticTone.CONTEXT)
                }
            }
        }

        LiquidSpringDrawer(
            title = "Rekor Sepanjang Data (Layer 3 SQLite)",
            subtitleBadge = "${state.webExtra.allTimeRecords.size} pencapaian terbaik historis Garmin",
            tone = SemanticTone.RECOVERY,
            expanded = openRecords,
            onToggle = { openRecords = !openRecords }
        ) {
            val pairs = state.webExtra.allTimeRecords.chunked(2)
            pairs.forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowItems.forEach { rec ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(13.dp))
                                .background(p.bgSecondary.copy(alpha = 0.72f))
                                .border(1.dp, p.borderSubtle, RoundedCornerShape(13.dp))
                                .padding(10.dp)
                        ) {
                            Text(rec.label, color = p.textMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(rec.valueText, color = p.toneColor(rec.tone), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text(rec.dateText, color = p.textSecondary, fontSize = 10.sp)
                        }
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
    onIncrementN1: () -> Unit,
    onOpenUsageSettings: () -> Unit
) {
    val p = LocalLiquidPalette.current

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1-Tap Quick Context Presets (SI-39)
        GlassCard(accentTone = SemanticTone.CONTEXT, padding = PaddingValues(15.dp)) {
            Text("Catat Cepat Konteks Harian (1-Ketuk SI-39)", color = p.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text("Konteks non-Garmin langsung masuk ke SQLite & sidang 3-Cortex", color = p.textMuted, fontSize = 11.sp)
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                UiPill("Stop Kopi <14.00", SemanticTone.RECOVERY, onClick = {
                    onQuickPreset("Kafein Terkendali", "Stop kopi sebelum pukul 14.00 WIB", false)
                })
                UiPill("Tenis Malam", SemanticTone.SPORT, onClick = {
                    onQuickPreset("Tenis Malam", "Sesi tenis malam selesai <21.00 WIB + elektrolit", false)
                })
                UiPill("Kerja Fokus Berat", SemanticTone.SLEEP, onClick = {
                    onQuickPreset("Beban Kognitif", "Sesi arsitektur & coding intensif >4 jam", false)
                })
                UiPill("Kurang Fit (Kecualikan)", SemanticTone.ALERT, onClick = {
                    onQuickPreset("Sakit / Perjalanan", "Dikecualikan otomatis dari perhitungan Baseline 28H", true)
                })
            }
        }

        // Passive Android OS Screen-Off Sensor Card
        GlassCard(padding = PaddingValues(15.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Sensor Pasif Layar Mati POCO F6", color = p.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Layar terkunci terakhir: ${state.passiveTelemetry.lastNightScreenOffWib} WIB · Tanpa kamera PPG",
                        color = p.textSecondary,
                        fontSize = 11.5.sp
                    )
                }
                UiPill(
                    text = if (state.passiveTelemetry.hasUsagePermission) "Aktif" else "Izinkan Akses",
                    tone = if (state.passiveTelemetry.hasUsagePermission) SemanticTone.RECOVERY else SemanticTone.CONTEXT,
                    onClick = onOpenUsageSettings
                )
            }
        }

        // N=1 Self-Experiment Tracker (FP-05)
        GlassCard(accentTone = SemanticTone.RECOVERY, padding = PaddingValues(15.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Eksperimen Mandiri N=1 (FP-05)", color = p.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
                    Text("Protokol: Batas Kafein 14.00 WIB -> Efek HRV Malam", color = p.textSecondary, fontSize = 11.5.sp)
                }
                UiPill("+1 Hari Patuh", SemanticTone.RECOVERY, selected = true, onClick = onIncrementN1)
            }
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(p.borderSubtle)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth((state.n1ComplianceDays / 7f).coerceIn(0.1f, 1f))
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(p.emeraldRecovery)
                )
            }
            Spacer(Modifier.height(5.dp))
            Text(
                text = "Kepatuhan: ${state.n1ComplianceDays} dari 7 hari · Aturan anti-intip aktif menjaga objektivitas efek.",
                color = p.textMuted,
                fontSize = 11.sp
            )
        }

        // Journal Timeline
        GlassCard(padding = PaddingValues(15.dp)) {
            Text("Riwayat Jurnal Kejadian Hidup", color = p.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            state.journalEvents.take(8).forEach { ev ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${ev.date} · ${ev.category}", color = p.textPrimary, fontSize = 12.2.sp, fontWeight = FontWeight.SemiBold)
                        Text(ev.note, color = p.textSecondary, fontSize = 11.2.sp)
                    }
                    if (ev.excludeFromBaseline) {
                        UiPill("Non-Baseline", SemanticTone.ALERT)
                    } else if (ev.autoDetected) {
                        UiPill("Auto OS", SemanticTone.SLEEP)
                    }
                }
            }
        }
    }
}

@Composable
private fun LabMcuAndGlossarySection(
    state: BiolabUiState,
    onAddLab: (String, String, String) -> Unit
) {
    val p = LocalLiquidPalette.current
    var paramInput by remember { mutableStateOf("") }
    var valInput by remember { mutableStateOf("") }
    var openGlossary by rememberSaveable { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassCard(padding = PaddingValues(15.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Panel Biomarker Lab & MCU (FP-07)", color = p.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                UiPill("${state.labMarkers.size} Marker", SemanticTone.RECOVERY)
            }
            Spacer(Modifier.height(10.dp))

            state.labMarkers.forEach { m ->
                Column(modifier = Modifier.padding(bottom = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(m.parameter, color = p.textPrimary, fontSize = 12.8.sp, fontWeight = FontWeight.SemiBold)
                        Text(m.valueText, color = p.toneColor(m.tone), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    Text("${m.date} · ${m.referenceRange}", color = p.textMuted, fontSize = 10.8.sp)
                    Spacer(Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(p.borderSubtle)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth((m.normalizedPct / 100f).coerceIn(0.1f, 1f))
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(p.toneColor(m.tone))
                        )
                    }
                }
            }

            // Quick Add Lab Marker Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SimpleGlassField(
                    value = paramInput,
                    placeholder = "Nama marker (mis. Ferritin)",
                    onValueChange = { paramInput = it },
                    modifier = Modifier.weight(1.2f)
                )
                SimpleGlassField(
                    value = valInput,
                    placeholder = "Nilai (92 ng/mL)",
                    onValueChange = { valInput = it },
                    modifier = Modifier.weight(1f)
                )
                UiPill(
                    text = "Simpan",
                    tone = SemanticTone.RECOVERY,
                    selected = true,
                    onClick = {
                        if (paramInput.isNotBlank() && valInput.isNotBlank()) {
                            onAddLab(paramInput, valInput, "Input Manual POCO F6")
                            paramInput = ""
                            valInput = ""
                        }
                    }
                )
            }
        }

        LiquidSpringDrawer(
            title = "Arti Istilah & Glosarium Fisiologi",
            subtitleBadge = "Penjelasan bahasa sehari-hari untuk metrik Garmin & BioLab",
            tone = SemanticTone.SLEEP,
            expanded = openGlossary,
            onToggle = { openGlossary = !openGlossary }
        ) {
            state.webExtra.glossaryTerms.forEach { g ->
                Column(modifier = Modifier.padding(bottom = 8.dp)) {
                    Text(g.term, color = p.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    Text(g.plainMeaning, color = p.textSecondary, fontSize = 11.5.sp, lineHeight = 16.sp)
                }
            }
        }
    }
}

@Composable
private fun NativeEngineAndScienceTab(
    state: BiolabUiState,
    hasVaultAuth: Boolean,
    onOpenBiometricVault: () -> Unit,
    onOpenUsageSettings: () -> Unit,
    onOpenWebBiolab: () -> Unit,
    onOpenWebNexus: () -> Unit
) {
    val p = LocalLiquidPalette.current
    val r = state.scientificRadar

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Hardware Keystore AES-256-GCM Biometric Vault Card
        GlassCard(accentTone = SemanticTone.RECOVERY, padding = PaddingValues(15.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    VaultShieldIcon(tint = p.emeraldRecovery, size = 22.dp)
                    Spacer(Modifier.width(9.dp))
                    Column {
                        Text("Brankas Hardware Keystore POCO F6", color = p.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = if (hasVaultAuth) "Token WSS & HMAC tersimpan terenkripsi AES-256-GCM"
                            else "Ketuk Buka Vault atau ketuk 5x mutiara utama untuk isi token",
                            color = p.textMuted,
                            fontSize = 11.sp
                        )
                    }
                }
                UiPill("Buka Vault", SemanticTone.RECOVERY, selected = true, onClick = onOpenBiometricVault)
            }
        }

        // Complete On-Device Science Engine F01-F08 Breakdown
        GlassCard(accentTone = SemanticTone.SPORT, padding = PaddingValues(15.dp)) {
            Text("Mesin Sains On-Device F01–F08 (Snapdragon 8s Gen 3)", color = p.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text("• F01 Robust MAD Z-Score: memantau RHR, HRV, Respirasi & Tidur terhadap median 28 hari bersih.", color = p.textSecondary, fontSize = 12.sp)
            Text("• F02/F03 Sleep Debt Eksponensial: waktu paruh 14 hari -> saat ini ${"%.2f".format(r?.f03ExponentialSleepDebtHours ?: 0.21).replace('.', ',')} jam.", color = p.textSecondary, fontSize = 12.sp)
            Text("• F06 Uncoupled ACWR: beban akut 7H dibanding kronis 21H terpisah -> ${"%.2f".format(r?.f06UncoupledAcwr ?: 1.04).replace('.', ',')}.", color = p.textSecondary, fontSize = 12.sp)
            Text("• F07 Pemulihan Tenis H+1 / H+2: delta HRV ${"%+.1f".format(r?.f07TennisH1HrvDeltaMs ?: -1.2)} ms (H+1) & ${"%+.1f".format(r?.f07TennisH2HrvDeltaMs ?: 2.4)} ms (H+2).", color = p.textSecondary, fontSize = 12.sp)
            Text("• F08 Speed-Matched Biomekanika FR965: GCT ${r?.f08SpeedMatchedGctDeltaMs ?: -4} ms, EF ${"%+.1f".format(r?.f08SpeedMatchedEfDeltaPct ?: 2.4)}%.", color = p.textSecondary, fontSize = 12.sp)
        }

        // Native 120Hz GPU & SQLite Capabilities
        GlassCard(padding = PaddingValues(15.dp)) {
            Text("Kapabilitas Native Android Aktif", color = p.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text("• Layar terkunci 120Hz High-Refresh Mode + AGSL RuntimeShader 0-rekomposisi", color = p.textSecondary, fontSize = 12.sp)
            Text("• SQLite C++ Write-Ahead Logging (WAL) Offline-First (${state.dailyRows.size} hari aktif + riwayat olahraga)", color = p.textSecondary, fontSize = 12.sp)
            Text("• Share Sheet Android 0,2 detik untuk PDF Lab, Foto Nutrisi & Catatan Teks", color = p.textSecondary, fontSize = 12.sp)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                UiPill("Izin UsageStats", SemanticTone.CONTEXT, onClick = onOpenUsageSettings)
                UiPill("Web BioLab", SemanticTone.SLEEP, onClick = onOpenWebBiolab)
                UiPill("Konsol Nexus", SemanticTone.SPORT, onClick = onOpenWebNexus)
            }
        }
    }
}

@Composable
private fun PersistentBottom3CortexBar(
    state: BiolabUiState,
    voiceMode: VoiceOrbMode,
    isCircadian: Boolean,
    onSendQuestion: (String) -> Unit,
    onLaunchVoiceSanctuary: () -> Unit,
    onBargeIn: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalLiquidPalette.current
    var expandedChat by rememberSaveable { mutableStateOf(false) }
    var inputQuery by remember { mutableStateOf("") }
    val latestAssistant = state.chatTurns.lastOrNull { !it.isUser }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(p.surfaceElevated)
            .border(1.dp, p.borderHighlight.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
            .padding(11.dp)
    ) {
        // Expandable Multi-Turn 3-Cortex Direct Conversational Drawer
        AnimatedVisibility(
            visible = expandedChat,
            enter = fadeIn() + expandVertically(spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)),
            exit = fadeOut() + shrinkVertically()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 370.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        UiPill("3-Cortex Private Direct", SemanticTone.RECOVERY)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = state.monitoring.activeRoster.leadModel,
                            color = p.textMuted,
                            fontSize = 10.5.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    UiPill("Lipat", SemanticTone.SLEEP, onClick = { expandedChat = false })
                }

                state.chatTurns.takeLast(8).forEach { turn ->
                    if (turn.isUser) {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.CenterEnd
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp))
                                    .background(p.indigoSport.copy(alpha = 0.25f))
                                    .border(1.dp, p.indigoSport.copy(alpha = 0.5f), RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp))
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(turn.text, color = p.textPrimary, fontSize = 12.5.sp)
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(p.bgSecondary.copy(alpha = 0.75f))
                                .border(1.dp, p.borderSubtle, RoundedCornerShape(16.dp))
                                .padding(11.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UiPill(turn.badge, turn.tone)
                                if (turn.promptTokensEst + turn.completionTokensEst > 0) {
                                    Text(
                                        text = "${turn.promptTokensEst + turn.completionTokensEst} tok",
                                        color = p.textMuted,
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }
                            Text(
                                text = turn.text.ifBlank { "Menyusun analisis fisiologis..." },
                                color = p.textPrimary,
                                fontSize = 12.8.sp,
                                lineHeight = 18.sp
                            )
                            turn.visualBlock?.let { vb ->
                                ChatVisualBlockCard(block = vb)
                            }
                            if (turn.followUps.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    turn.followUps.forEach { chip ->
                                        UiPill(
                                            text = chip,
                                            tone = SemanticTone.SLEEP,
                                            onClick = { onSendQuestion(chip) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Compact Teaser Strip when Collapsed
        if (!expandedChat && latestAssistant != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidBounceClick { expandedChat = true }
                    .padding(horizontal = 4.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = latestAssistant.text,
                    color = p.textSecondary,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Buka Sidang",
                    color = p.skySleep,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(6.dp))
        }

        // Bottom Input Bar with 100% SOLID VOLUMETRIC MINI LIQUID PEARL ORB (Never a hollow black ring!)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier.liquidBounceClick(pressedScale = 0.90f) {
                    if (voiceMode == VoiceOrbMode.SPEAKING) onBargeIn() else onLaunchVoiceSanctuary()
                }
            ) {
                MiniSolidPearlOrb(
                    size = 40.dp,
                    isActiveListeningOrSpeaking = voiceMode != VoiceOrbMode.IDLE,
                    isCircadianNight = isCircadian
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .background(p.bgSecondary.copy(alpha = 0.85f))
                    .border(1.dp, p.borderSubtle, CircleShape)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                if (inputQuery.isEmpty()) {
                    Text(
                        text = "Tanya 3-Cortex soal HRV, lari, tenis, token...",
                        color = p.textMuted,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = inputQuery,
                    onValueChange = { inputQuery = it },
                    singleLine = true,
                    textStyle = TextStyle(color = p.textPrimary, fontSize = 13.sp),
                    cursorBrush = SolidColor(p.skySleep),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            UiPill(
                text = "Kirim",
                tone = SemanticTone.SPORT,
                selected = true,
                onClick = {
                    if (inputQuery.isNotBlank()) {
                        expandedChat = true
                        onSendQuestion(inputQuery)
                        inputQuery = ""
                    } else {
                        expandedChat = !expandedChat
                    }
                }
            )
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                UiPill("← Kembali", SemanticTone.SLEEP, onClick = onDismiss)
                UiPill(session.verdictBadge, session.verdictTone)
            }

            Text(session.title, color = p.textPrimary, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
            Text("${session.badge} · ${session.date} · ${session.startWib}", color = p.textMuted, fontSize = 12.sp)

            if (session.gpsTrackNormalized.isNotEmpty()) {
                GpsRouteVectorCard(track = session.gpsTrackNormalized)
            }

            // FR965 Biomechanics & Physiological Summary
            GlassCard(padding = PaddingValues(14.dp)) {
                Text("Metrik Fisiologis & Dinamika Forerunner 965", color = p.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text("• Durasi: ${"%.1f".format(session.durationMinutes).replace('.', ',')} mnt · TRIMP ${"%.0f".format(session.trimp)}", color = p.textSecondary, fontSize = 12.sp)
                if (session.distanceKm != null) {
                    Text("• Jarak & Pace: ${"%.2f".format(session.distanceKm).replace('.', ',')} km · ${session.pacePerKm} (Base 28H ${session.baselinePacePerKm})", color = p.textSecondary, fontSize = 12.sp)
                }
                Text("• Detak Jantung: Rata-rata ${session.avgHr} bpm · Puncak ${session.maxHr} bpm · Pemulihan 2 mnt -${session.hrDrop2Min} bpm", color = p.textSecondary, fontSize = 12.sp)
                if (session.avgPowerW != null) {
                    Text("• Dinamika Lari: Power ${session.avgPowerW} W · Cadence ${session.avgCadenceSpm} spm · GCT ${session.gctMs} ms · Stride ${session.strideMeters} m", color = p.textSecondary, fontSize = 12.sp)
                }
                if (session.efficiencyFactor != null) {
                    Text("• Efficiency Factor: ${"%.2f".format(session.efficiencyFactor).replace('.', ',')} · Decoupling ${"%.1f".format(session.decouplingPct ?: 1.8).replace('.', ',')}%", color = p.emeraldRecovery, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            if (session.splits.isNotEmpty()) {
                GlassCard(padding = PaddingValues(14.dp)) {
                    Text("Rincian Split Lap", color = p.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    session.splits.forEach { sp ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(sp.lapLabel, color = p.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text("${sp.paceOrDuration} · ${sp.avgHr} bpm${sp.powerW?.let { " · $it W" } ?: ""}", color = p.textSecondary, fontSize = 12.sp)
                        }
                    }
                }
            }

            // 1-Tap Post-Workout sRPE Logger (F11/F12)
            GlassCard(accentTone = SemanticTone.CONTEXT, padding = PaddingValues(14.dp)) {
                Text("Catat Beban Internal sRPE (Skala 1–10)", color = p.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text("sRPE Aktif: ${session.srpeRating ?: 5}/10 -> Beban sRPE ${((session.srpeRating ?: 5) * session.durationMinutes).toInt()} AU", color = p.textMuted, fontSize = 11.5.sp)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (2..9).forEach { rpe ->
                        UiPill(
                            text = "RPE $rpe",
                            tone = if (rpe >= 7) SemanticTone.ALERT else SemanticTone.SPORT,
                            selected = session.srpeRating == rpe,
                            onClick = { onUpdateSrpe(rpe) }
                        )
                    }
                }
            }

            GlassCard(accentTone = session.verdictTone, padding = PaddingValues(14.dp)) {
                Text("Analisis AI Pasca-Olahraga", color = p.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(session.insightExecution, color = p.textSecondary, fontSize = 12.5.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(4.dp))
                Text(session.insightRecovery, color = p.textSecondary, fontSize = 12.5.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(6.dp))
                Text(session.nextRecommendation, color = p.toneColor(session.verdictTone), fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun NeuralVoiceSanctuaryDialog(
    voiceMode: VoiceOrbMode,
    voiceAmplitude: Float,
    partialTranscript: String,
    spokenTeleprompter: String,
    ttsMuted: Boolean,
    activeLeadModel: String,
    wssConnected: Boolean,
    isCircadian: Boolean,
    onStartListening: () -> Unit,
    onBargeInInterrupt: () -> Unit,
    onToggleMute: () -> Unit,
    onClose: () -> Unit
) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF040812), Color(0xFF0A1428), Color(0xFF040812))
                    )
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                UiPill(
                    text = if (wssConnected) "WSS Full-Duplex · $activeLeadModel" else "Neural Voice Direct",
                    tone = SemanticTone.RECOVERY
                )
                UiPill(text = "Tutup", SemanticTone.CONTEXT, onClick = onClose)
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                LiquidPearlHeroOrb(
                    orbSize = 260.dp,
                    voiceAmplitude = if (voiceMode != VoiceOrbMode.IDLE) voiceAmplitude.coerceAtLeast(0.32f) else 0.05f,
                    isCircadianNight = isCircadian,
                    isLightTheme = false
                ) {
                    Text(
                        text = when (voiceMode) {
                            VoiceOrbMode.LISTENING -> "MENDENGARKAN"
                            VoiceOrbMode.SPEAKING -> "3-CORTEX BICARA"
                            VoiceOrbMode.IDLE -> "SIAP BICARA"
                        },
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    )
                }

                Spacer(Modifier.height(18.dp))

                Text(
                    text = when {
                        voiceMode == VoiceOrbMode.SPEAKING && spokenTeleprompter.isNotBlank() -> spokenTeleprompter
                        partialTranscript.isNotBlank() -> partialTranscript
                        else -> "Ketuk Bicara dan tanyakan kesiapan, HRV, pace cuaca Purwokerto, atau kuota token secara natural."
                    },
                    color = Color(0xFFE2E8F0),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    lineHeight = 22.sp,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UiPill(
                    text = if (ttsMuted) "Suara TTS Mati" else "Suara TTS Aktif",
                    tone = SemanticTone.SLEEP,
                    selected = !ttsMuted,
                    onClick = onToggleMute
                )
                UiPill(
                    text = if (voiceMode == VoiceOrbMode.SPEAKING) "Potong (Barge-In)" else "Mulai Bicara",
                    tone = if (voiceMode == VoiceOrbMode.SPEAKING) SemanticTone.ALERT else SemanticTone.RECOVERY,
                    selected = true,
                    onClick = {
                        if (voiceMode == VoiceOrbMode.SPEAKING) onBargeInInterrupt() else onStartListening()
                    }
                )
            }
        }
    }
}

@Composable
private fun SovereignKeystoreVaultDialog(
    initialNexusUrl: String,
    initialBiolabUrl: String,
    initialSyncToken: String,
    initialHmacSecret: String,
    onSave: (String, String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val p = LocalLiquidPalette.current
    var nexusUrl by remember { mutableStateOf(initialNexusUrl) }
    var biolabUrl by remember { mutableStateOf(initialBiolabUrl) }
    var syncToken by remember { mutableStateOf(initialSyncToken) }
    var hmacSecret by remember { mutableStateOf(initialHmacSecret) }

    Dialog(onDismissRequest = onDismiss) {
        GlassCard(accentTone = SemanticTone.RECOVERY, padding = PaddingValues(18.dp)) {
            Text("Brankas Kredensial AES-256-GCM", color = p.textPrimary, fontSize = 16.5.sp, fontWeight = FontWeight.Bold)
            Text("Tersimpan di chip Hardware Keystore POCO F6 — tidak pernah keluar perangkat.", color = p.textMuted, fontSize = 11.sp)
            Spacer(Modifier.height(12.dp))

            Text("Tri-Core Nexus Endpoint", color = p.textSecondary, fontSize = 11.sp)
            SimpleGlassField(nexusUrl, "https://tricore-nexus.pages.dev", { nexusUrl = it })
            Spacer(Modifier.height(8.dp))

            Text("Gayuh BioLab Endpoint", color = p.textSecondary, fontSize = 11.sp)
            SimpleGlassField(biolabUrl, "https://gayuh-biolab.pages.dev", { biolabUrl = it })
            Spacer(Modifier.height(8.dp))

            Text("BIOLAB_SYNC_TOKEN (WSS & Vault Monitor)", color = p.textSecondary, fontSize = 11.sp)
            SimpleGlassField(syncToken, "Tempel BIOLAB_SYNC_TOKEN", { syncToken = it }, isSecret = true)
            Spacer(Modifier.height(8.dp))

            Text("DEVICE_HMAC_SECRET (Opsional)", color = p.textSecondary, fontSize = 11.sp)
            SimpleGlassField(hmacSecret, "Tempel DEVICE_HMAC_SECRET", { hmacSecret = it }, isSecret = true)

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                UiPill("Batal", SemanticTone.CONTEXT, onClick = onDismiss)
                Spacer(Modifier.width(8.dp))
                UiPill(
                    text = "Enkripsi & Hubungkan WSS",
                    tone = SemanticTone.RECOVERY,
                    selected = true,
                    onClick = { onSave(nexusUrl, biolabUrl, syncToken, hmacSecret) }
                )
            }
        }
    }
}

@Composable
private fun SimpleGlassField(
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
            .clip(RoundedCornerShape(12.dp))
            .background(p.bgSecondary.copy(alpha = 0.85f))
            .border(1.dp, p.borderSubtle, RoundedCornerShape(12.dp))
            .padding(horizontal = 11.dp, vertical = 9.dp)
    ) {
        if (value.isEmpty()) {
            Text(placeholder, color = p.textMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            visualTransformation = if (isSecret) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
            textStyle = TextStyle(color = p.textPrimary, fontSize = 12.5.sp),
            cursorBrush = SolidColor(p.skySleep),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
