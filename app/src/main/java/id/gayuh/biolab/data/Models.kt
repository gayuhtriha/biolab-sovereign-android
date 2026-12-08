package id.gayuh.biolab.data

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

enum class LiquidThemeMode { PEARL_DARK, PEARL_LIGHT }
enum class NativeAppMode { DAILY, SCIENCE_F01_F08, SRPE_WEATHER, NIGHT_CIRCADIAN }
enum class MainSegment { HARI_INI, TREN_OLAHRAGA, JURNAL_LAB, MONITORING, MESIN_NATIVE }
enum class SemanticTone { RECOVERY, SLEEP, SPORT, CONTEXT, ALERT }
enum class WeatherCondition { CERAH_BERAWAN, PANAS_TERIK, HUJAN_TROPIS, MALAM_SEJUK }

enum class DataOriginMode {
    UNCONFIGURED_PREVIEW,
    SQLITE_CACHED_REAL,
    LIVE_CLOUD_GARMIN
}

@Immutable
data class SyncProgressState(
    val originMode: DataOriginMode = DataOriginMode.UNCONFIGURED_PREVIEW,
    val isSyncing: Boolean = false,
    val stepIndex: Int = 0,
    val totalSteps: Int = 4,
    val stepDetailText: String = "Menunggu sinkronisasi BioLab",
    val pipelineRunningRemote: Boolean = false,
    val latestSyncId: Int = 0,
    val latestDataDate: String = "Belum tersinkron",
    val lastCheckedWib: String = "Belum sinkron",
    val errorBanner: String? = null
)

@Immutable
data class DailyBiometricRow(
    val date: String,
    val readiness: Int,
    val hrvMs: Double,
    val rhrBpm: Int,
    val sleepHours: Double,
    val sleepScore: Int,
    val deepSleepMinutes: Int,
    val remSleepMinutes: Int,
    val bodyBatteryWake: Int,
    val stressAvg: Int,
    val respirationSleep: Double,
    val steps: Int,
    val trimp: Double,
    val screenOffWib: String? = null,
    val excludedFromBaseline: Boolean = false,
    val offWristSleep: Boolean = false
)

@Immutable
data class Baseline28Window(
    val hrvMedian: Double,
    val hrvLow: Double,
    val hrvHigh: Double,
    val rhrMedian: Double,
    val rhrLow: Int,
    val rhrHigh: Int,
    val sleepMedian: Double,
    val sleepLow: Double,
    val sleepHigh: Double,
    val bbLow: Int,
    val bbHigh: Int,
    val stressLow: Int,
    val stressHigh: Int,
    val stepsMedian: Int
)

@Immutable
data class SimulatorScenarioCell(
    val loadKey: String,
    val loadLabel: String,
    val sleepHours: Double,
    val tsbTomorrow: Double,
    val acwrTomorrow: Double,
    val readinessCapTomorrow: Int,
    val zoneTomorrow: String
)

@Immutable
data class ServerPhysiologyOverrides(
    val readinessScore: Int? = null,
    val readinessZone: String? = null,
    val readinessReason: String? = null,
    val readinessDirection: String? = null,
    val ctl: Int? = null,
    val atl: Int? = null,
    val tsb: Int? = null,
    val acwr: Double? = null,
    val trimpToday: Double? = null,
    val monotony: Double? = null,
    val nadirHrBpm: Int? = null,
    val hrvCvPct: Double? = null,
    val lnRmssd: Double? = null,
    val sleepDebtHours: Double? = null,
    val simulatorMatrix: List<SimulatorScenarioCell> = emptyList()
)

@Immutable
data class GlobalVaultHabitItem(
    val id: String,
    val domainScope: String,
    val rawStatement: String,
    val cleanFact: String,
    val topicKey: String,
    val version: Int,
    val pinned: Boolean,
    val confidence: Double
)

@Immutable
data class GlobalVaultVectorItem(
    val id: String,
    val category: String,
    val title: String,
    val summary: String
)

@Immutable
data class GlobalVaultSnapshotState(
    val isLoading: Boolean = false,
    val summaryLine: String = "Ketuk Segarkan untuk memuat Brankas Memori Vektor Global v1.5.0",
    val statusMessage: String = "",
    val habits: List<GlobalVaultHabitItem> = emptyList(),
    val vectors: List<GlobalVaultVectorItem> = emptyList()
)

@Immutable
data class LabMcuExtractedDraft(
    val id: String,
    val date: String,
    val parameter: String,
    val valueText: String,
    val referenceRange: String
)

@Immutable
data class SharedLabIntakeState(
    val isProcessing: Boolean = false,
    val sourceFileName: String = "",
    val r2Key: String? = null,
    val statusMessage: String = "",
    val drafts: List<LabMcuExtractedDraft> = emptyList()
)

@Immutable
data class AdvancedPhysiologyMetrics(
    val lnRmssd: Double = 0.0,
    val hrvCv7dPct: Double = 0.0,
    val autonomicStatus: String = "Menunggu data HRV",
    val nadirSleepHrBpm: Int = 0,
    val deepSleepMinutes: Int = 0,
    val remSleepMinutes: Int = 0,
    val lightSleepMinutes: Int = 0,
    val deepSleepPct: Int = 0,
    val remSleepPct: Int = 0,
    val lightSleepPct: Int = 0,
    val sleepReferenceDate: String? = null,
    val lastNightOffWrist: Boolean = false,
    val respirationSleepBrpm: Double = 0.0,
    val ctlFitness42d: Int = 0,
    val atlFatigue7d: Int = 0,
    val tsbForm: Int = 0,
    val monotony7d: Double = 0.0,
    val weeklyStrainTrimp: Int = 0,
    val estimatedVo2Max: Double = 0.0,
    val aerobicEfficiencyFactor: Double = 0.0
)

@Immutable
data class HeartRateLensData(
    val windowLabel: String,
    val totalSamples: Int,
    val calmestSummary: String?,
    val mostActiveSummary: String?,
    val medianBpmGrid: List<List<Int?>>,
    val sampleCountGrid: List<List<Int>>
)

@Immutable
data class HeartRateHeatmapMatrix(
    val isLiveFromServer: Boolean = false,
    val scaleThresholdsBpm: List<Int> = listOf(40, 75, 110),
    val lens30Days: HeartRateLensData? = null,
    val lensAllHistory: HeartRateLensData? = null
)

@Immutable
data class ActiveN1TrialState(
    val isActive: Boolean = false,
    val trialId: String? = null,
    val title: String = "",
    val completedDays: Int = 0,
    val targetDays: Int = 7,
    val statusText: String = "Tidak ada uji mandiri yang sedang berjalan saat ini."
)

@Immutable
data class PdfReportMeta(
    val id: String,
    val label: String,
    val periodText: String?,
    val fileName: String,
    val downloadUrl: String? = null
)

@Immutable
data class PdfDownloadCenterState(
    val lastPublishedText: String? = null,
    val activeDownloadingId: String? = null,
    val statusMessage: String = "",
    val lastDownloadedUriString: String? = null,
    val lastDownloadedFileName: String? = null,
    val reports: List<PdfReportMeta> = listOf(
        PdfReportMeta("mingguan", "Laporan 7 Hari", "7 hari terakhir", "Gayuh-BioLab-Laporan-7Hari.pdf"),
        PdfReportMeta("bulanan", "Laporan Sebulan", "Agregat 30 hari", "Gayuh-BioLab-Laporan-Bulanan.pdf"),
        PdfReportMeta("dokter", "Ringkasan Dokter", "Rekam fisiologi & MCU", "Gayuh-BioLab-Ringkasan-Dokter.pdf")
    )
)

@Immutable
data class LiveAnsweringLlmState(
    val modelId: String = "claude-haiku-5-5",
    val friendlyName: String = "Claude Haiku 5.5",
    val providerLabel: String = "ANTHROPIC CLAUDE",
    val routeLabel: String = "Siap",
    val isGenerating: Boolean = false,
    val isFallback: Boolean = false,
    val lastTtfbMs: Long = 0L,
    val liveTokPerSec: Double = 0.0
)

@Immutable
data class SportZoneSlice(
    val label: String,
    val percent: Int,
    val tone: SemanticTone
)

@Immutable
data class SportSplitLap(
    val lapLabel: String,
    val paceOrDuration: String,
    val avgHr: Int,
    val powerW: Int?
)

@Immutable
data class SportSessionRecord(
    val id: String,
    val date: String,
    val startWib: String,
    val category: String,
    val badge: String,
    val title: String,
    val durationMinutes: Double,
    val distanceKm: Double?,
    val pacePerKm: String?,
    val baselinePacePerKm: String?,
    val avgHr: Int,
    val maxHr: Int,
    val hrDrop2Min: Int,
    val avgCadenceSpm: Int?,
    val avgPowerW: Int?,
    val gctMs: Int?,
    val strideMeters: Double?,
    val verticalOscCm: Double? = null,
    val verticalRatioPct: Double? = null,
    val elevationGainM: Int? = null,
    val caloriesKcal: Int? = null,
    val aerobicTe: Double? = null,
    val anaerobicTe: Double? = null,
    val efficiencyFactor: Double?,
    val decouplingPct: Double?,
    val trimp: Double,
    val srpeRating: Int?,
    val weatherTempC: Double?,
    val verdictBadge: String,
    val verdictTone: SemanticTone,
    val insightExecution: String,
    val insightRecovery: String,
    val nextRecommendation: String,
    val zones: List<SportZoneSlice>,
    val gpsTrackNormalized: List<Pair<Float, Float>> = emptyList(),
    val splits: List<SportSplitLap> = emptyList()
)

@Immutable
data class JournalEventRecord(
    val id: Long,
    val date: String,
    val category: String,
    val note: String,
    val excludeFromBaseline: Boolean,
    val autoDetected: Boolean
)

@Immutable
data class LabMarkerRecord(
    val id: Long,
    val date: String,
    val parameter: String,
    val valueText: String,
    val referenceRange: String,
    val normalizedPct: Int,
    val tone: SemanticTone
)

@Immutable
data class F01SignalZScore(
    val name: String,
    val todayValue: String,
    val median28: String,
    val robustZ: Double,
    val adverseDirection: Boolean
)

@Immutable
data class ScientificRadarSummary(
    val f01Signals: List<F01SignalZScore>,
    val f01MultiSignalAlert: Boolean,
    val f02BedtimeSdMinutes: Int,
    val f02MidSleepWib: String,
    val f03ExponentialSleepDebtHours: Double,
    val f06UncoupledAcwr: Double,
    val f07TennisH1HrvDeltaMs: Double,
    val f07TennisH2HrvDeltaMs: Double,
    val f08SpeedMatchedGctDeltaMs: Int,
    val f08SpeedMatchedEfDeltaPct: Double
)

@Immutable
data class LiveWeatherTelemetry(
    val locationName: String = "Purwokerto · Banyumas",
    val isLiveApiVerified: Boolean = false,
    val condition: WeatherCondition = WeatherCondition.CERAH_BERAWAN,
    val conditionLabel: String = "Memuat Cuaca Live...",
    val tempC: Double = 27.0,
    val feelsLikeHeatIndexC: Double = 31.0,
    val humidityPct: Int = 82,
    val precipMm: Double = 0.0,
    val windKmh: Double = 4.0,
    val uvIndex: Double = 1.0,
    val hrDriftCorrectionBpm: Int = -4,
    val paceAdjustmentSecPerKm: Int = 6,
    val hydrationMlPerHour: Int = 700,
    val courtAndRoadStatus: String = "Menunggu pembaruan cuaca live...",
    val sportImpactHeadline: String = "Menarik data suhu & kelembapan live Purwokerto dari Open-Meteo...",
    val updatedAtWib: String = "Memuat..."
)

@Immutable
data class StepsAndAmbientSummary(
    val stepsToday: Int = 0,
    val stepGoal: Int = 10000,
    val distanceKm: Double = 0.0,
    val caloriesTotal: Int = 0,
    val caloriesActive: Int = 0,
    val floorsAscended: Int = 0,
    val moderateMinutes: Int = 0,
    val vigorousMinutes: Int = 0,
    val ambientStrainScore: Double = 0.0,
    val ambientStatusLabel: String = "—",
    val nightCompleteness: String = "—",
    val dayCompletenessPct: Int = 0
)

@Immutable
data class MonthlyMedianRow(
    val monthLabel: String,
    val daysRecorded: Int,
    val hrvMedianMs: Int,
    val rhrMedianBpm: Int,
    val sleepMedianHours: Double,
    val stepsMedian: Int,
    val deltaLabel: String,
    val improved: Boolean
)

@Immutable
data class AllTimeRecordItem(
    val label: String,
    val valueText: String,
    val dateText: String,
    val tone: SemanticTone
)

@Immutable
data class WebParityExtraBundle(
    val stepsAmbient: StepsAndAmbientSummary = StepsAndAmbientSummary(),
    val heartRateMatrix: HeartRateHeatmapMatrix = HeartRateHeatmapMatrix(),
    val serverOverrides: ServerPhysiologyOverrides = ServerPhysiologyOverrides(),
    val n1Trial: ActiveN1TrialState = ActiveN1TrialState(),
    val briefMalamTargetWib: String = "",
    val briefMalamHeadline: String = "",
    val pelatihTidurNeedHours: Double = 7.5,
    val sri14Days: Double? = null,
    val socialJetlagMinutes: Int? = null,
    val pitaHrv7NightAvgMs: Double? = null,
    val pitaHrvNormalBand: String = "",
    val pitaHrvLnRmssd: Double? = null,
    val pitaHrvCvPct: Double? = null,
    val hrMalamMedianBpm: Int? = null,
    val hrMalamLowestBpm: Int? = null,
    val kerataanMingguMonotony: Double? = null,
    val kerataanPercentile: String = "",
    val rencanaPekanIniSummary: String = "",
    val monthlyMedians: List<MonthlyMedianRow> = emptyList(),
    val allTimeRecords: List<AllTimeRecordItem> = emptyList()
)

@Immutable
data class ActiveCortexRoster(
    val leadModel: String = "claude-haiku-5-5",
    val criticModel: String = "gpt-6-luna",
    val scoutModel: String = "gemini-3.5-flash-lite",
    val fallbackEdgeModel: String = "@cf/meta/llama-3.3-70b-instruct-fp8-fast",
    val embeddingModel: String = "@cf/baai/bge-m3 (1024-dim)",
    val protocol: String = "wss-3cortex-v1.5-global-vector"
)

@Immutable
data class FrontierModelTelemetry(
    val modelId: String,
    val provider: String,
    val tier: String,
    val personalElo: Int,
    val reasoningScore: Int,
    val speedScore: Int,
    val sEff: Double,
    val isActive: Boolean,
    val hasEncryptedKey: Boolean
)

@Immutable
data class ProviderTokenQuota(
    val provider: String,
    val tier: String,
    val tpmLimit: Int,
    val remainingTokens: Int,
    val hasEncryptedKey: Boolean,
    val active: Boolean,
    val cooldownUntil: String? = null
)

@Immutable
data class TurnTokenLedgerEntry(
    val id: String,
    val timestampWib: String,
    val traceId: String,
    val leadModel: String,
    val criticModel: String,
    val promptTokens: Int,
    val completionTokens: Int,
    val totalTokens: Int,
    val tokensPerSec: Double,
    val latencyMs: Long,
    val status: String,
    val verified: Boolean,
    val summary: String,
    val costUsd: Double = 0.0,
    val cachedTokens: Int = 0
)

@Immutable
data class SupabaseMonitorState(
    val projectRef: String = "nwuuyaknehmncknhxhih",
    val region: String = "ap-southeast-1 (Singapura)",
    val reachable: Boolean = false,
    val vaultUnlocked: Boolean = false,
    val rttMs: Long = 0L,
    val dnaVersion: Int = 3,
    val activeModelsCount: Int = 0,
    val providersEncryptedCount: Int = 0,
    val habitsCount: Int = 0,
    val entitiesCount: Int = 0,
    val biolabRowsRecent: Int = 0,
    val hnswVectorDim: Int = 1024,
    val lastCheckedWib: String = "Belum dicek"
)

@Immutable
data class CloudflareMonitorState(
    val edgeColo: String = "Memindai Edge...",
    val nexusPagesReachable: Boolean = false,
    val nexusRttMs: Long = 0L,
    val wssConnected: Boolean = false,
    val wssRttMs: Long = 0L,
    val wssRttHistory: List<Long> = emptyList(),
    val kvBiolabSynced: Boolean = false,
    val kvLastMetricDate: String = "—",
    val biolabPagesReachable: Boolean = false,
    val biolabRttMs: Long = 0L,
    val r2VaultBucket: String = "tricore-nexus-vault",
    val r2ManifestPresent: Boolean = false,
    val r2ManifestBytes: Long = 0L,
    val latestSyncId: Int = 0,
    val cronWorkerReachable: Boolean = false,
    val cronRttMs: Long = 0L,
    val cronDispatchReady: Boolean = false,
    val nextCronScheduleWib: String = "23:30 WIB",
    val nextCronCountdownText: String = "—"
)

@Immutable
data class EcosystemMonitoringSnapshot(
    val isProbing: Boolean = false,
    val lastProbeWib: String = "Belum dipindai",
    val activeRoster: ActiveCortexRoster = ActiveCortexRoster(),
    val sessionPromptTokens: Int = 0,
    val sessionCachedTokens: Int = 0,
    val sessionCompletionTokens: Int = 0,
    val total24hPromptTokens: Int = 0,
    val total24hCachedTokens: Int = 0,
    val total24hCompletionTokens: Int = 0,
    val sessionCostUsd: Double = 0.0,
    val cumulativeCostUsd: Double = 0.0,
    val liveStreamTokensPerSec: Double = 0.0,
    val lastTurnTtfbMs: Long = 0L,
    val diagnosticIssues: List<String> = emptyList(),
    val frontierModels: List<FrontierModelTelemetry> = emptyList(),
    val providerQuotas: List<ProviderTokenQuota> = emptyList(),
    val turnLedger: List<TurnTokenLedgerEntry> = emptyList(),
    val supabase: SupabaseMonitorState = SupabaseMonitorState(),
    val cloudflare: CloudflareMonitorState = CloudflareMonitorState()
)

sealed class ChatVisualBlock {
    @Immutable
    data class CorrelationBars(
        val title: String,
        val sampleLabel: String,
        val items: List<CorrelationItem>
    ) : ChatVisualBlock()

    @Immutable
    data class ComparisonTable(
        val title: String?,
        val headers: List<String>,
        val rows: List<List<String>>
    ) : ChatVisualBlock()

    @Immutable
    data class TrendSeries(
        val title: String,
        val unit: String,
        val baselineLow: Double?,
        val baselineHigh: Double?,
        val deltaBadge: String?,
        val points: List<Pair<String, Double>>
    ) : ChatVisualBlock()

    @Immutable
    data class KpiGrid(
        val items: List<KpiItem>
    ) : ChatVisualBlock()
}

@Immutable
data class CorrelationItem(
    val label: String,
    val rValue: String,
    val pct: Int,
    val positive: Boolean,
    val note: String
)

@Immutable
data class KpiItem(
    val label: String,
    val value: String,
    val sub: String?,
    val tone: SemanticTone
)

@Immutable
data class ChatTurnUiModel(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val ttsPlain: String = "",
    val badge: String = "Claude Haiku 5.5",
    val routeTag: String = "",
    val tone: SemanticTone = SemanticTone.SPORT,
    val isStreaming: Boolean = false,
    val requiresVaultSetup: Boolean = false,
    val loggedContextTag: String? = null,
    val memoryBadge: String? = null,
    val visualBlock: ChatVisualBlock? = null,
    val followUps: List<String> = emptyList(),
    val councilBadge: String? = null,
    val leadModelUsed: String? = null,
    val criticModelUsed: String? = null,
    val promptTokensEst: Int = 0,
    val cachedTokensEst: Int = 0,
    val completionTokensEst: Int = 0
)

@Serializable
data class WsGenericIncoming(
    val type: String,
    val session_id: String? = null,
    val turn_id: String? = null,
    val trace_id: String? = null,
    val delta: String? = null,
    val index: Int? = null,
    val sentence: String? = null,
    val answer: String? = null,
    val tts_summary: String? = null,
    val lead_model: String? = null,
    val critic_model: String? = null,
    val stream_model: String? = null,
    val council: JsonObject? = null,
    val council_badge: String? = null,
    val verified: Boolean? = null,
    val critic_adjusted: Boolean? = null,
    val corrected_answer: String? = null,
    val tone: String? = null,
    val badge: String? = null,
    val visual_block: JsonObject? = null,
    val follow_ups: List<String>? = null,
    val readiness_index: Int? = null,
    val biolab_metric_date: String? = null,
    val client_ts: Long? = null,
    val server_ts: Long? = null,
    val latency_ms: Long? = null,
    val prompt_tokens: Int? = null,
    val cached_tokens: Int? = null,
    val completion_tokens: Int? = null,
    val memory_saved: Boolean? = null,
    val memory_ops: JsonArray? = null,
    val message: String? = null
)
