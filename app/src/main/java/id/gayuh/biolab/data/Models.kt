package id.gayuh.biolab.data

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

enum class LiquidThemeMode { PEARL_DARK, PEARL_LIGHT }
enum class NativeAppMode { DAILY, SCIENCE_F01_F08, SRPE_WEATHER, NIGHT_CIRCADIAN }
enum class MainSegment { HARI_INI, TREN_OLAHRAGA, JURNAL_LAB, MONITORING, MESIN_NATIVE }
enum class SemanticTone { RECOVERY, SLEEP, SPORT, CONTEXT, ALERT }
enum class WeatherCondition { CERAH_BERAWAN, PANAS_TERIK, HUJAN_TROPIS, MALAM_SEJUK }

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
    val excludedFromBaseline: Boolean = false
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
    val category: String, // "lari" | "tenis" | "lainnya"
    val badge: String,
    val title: String,
    val durationMinutes: Double,
    val distanceKm: Double?, // null for racket/tennis per BioLab Step 0.7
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

// Live Animated Android Weather & Purwokerto Micro-Atmosphere Telemetry
@Immutable
data class LiveWeatherTelemetry(
    val locationName: String = "Purwokerto · Banyumas",
    val condition: WeatherCondition = WeatherCondition.CERAH_BERAWAN,
    val conditionLabel: String = "Cerah Berawan Tropis",
    val tempC: Double = 28.4,
    val feelsLikeHeatIndexC: Double = 31.2,
    val humidityPct: Int = 78,
    val windKmh: Double = 9.4,
    val uvIndex: Double = 6.2,
    val pm25UgM3: Int = 18,
    val hrDriftCorrectionBpm: Int = -3,
    val efWeatherAdjustedNote: String = "Koreksi termal FP-03 aktif: kompensasi -3 bpm pada HR lari & tenis luar ruang",
    val updatedAtWib: String = "Baru saja"
)

// Complete Web Parity Cards Bundle (gayuh-biolab.pages.dev Full Feature Set)
@Immutable
data class StepsAndAmbientSummary(
    val stepsToday: Int = 9640,
    val stepGoal: Int = 10000,
    val distanceKm: Double = 7.42,
    val caloriesTotal: Int = 2340,
    val caloriesActive: Int = 580,
    val floorsAscended: Int = 9,
    val moderateMinutes: Int = 38,
    val vigorousMinutes: Int = 24,
    val ambientStrainScore: Double = 3.8,
    val ambientStatusLabel: String = "Terkendali · Rileks",
    val nightCompleteness: String = "PENUH",
    val dayCompletenessPct: Int = 96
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
data class GlossaryTermItem(
    val term: String,
    val plainMeaning: String
)

@Immutable
data class WebParityExtraBundle(
    val stepsAmbient: StepsAndAmbientSummary = StepsAndAmbientSummary(),
    val briefMalamTargetWib: String = "22.15 – 22.45 WIB",
    val briefMalamHeadline: String = "Hutang tidur sangat rendah (0,21 jam). Tidur sebelum 22.45 WIB menjaga fase Deep >105 mnt.",
    val pelatihTidurNeedHours: Double = 7.5,
    val sri14Days: Double = 88.4,
    val socialJetlagMinutes: Int = 18,
    val pitaHrv7NightAvgMs: Double = 62.4,
    val pitaHrvNormalBand: String = "58 – 65 ms",
    val pitaHrvLnRmssd: Double = 4.13,
    val pitaHrvCvPct: Double = 4.6,
    val hrMalamMedianBpm: Int = 51,
    val hrMalamLowestBpm: Int = 47,
    val kerataanMingguMonotony: Double = 1.24,
    val kerataanPercentile: String = "Persentil ke-38 pribadi (variasi sehat, tidak monoton)",
    val overreachingSaturationActive: Boolean = false,
    val overreachingConditionsMet: String = "0 dari 3 syarat kejenuhan parasimpatik",
    val polaWawasanItems: List<String> = listOf(
        "Stop kafein sebelum 14.00 WIB berkorelasi r = +0,62 dengan HRV malam +4,1 ms",
        "Tenis malam selesai sebelum 21.00 WIB menjaga RHR H+1 tetap <= 53 bpm",
        "Layar POCO F6 mati sebelum 22.40 WIB memangkas latensi tidur ke 11 menit"
    ),
    val rencanaPekanIniSummary: String = "Target pekan ini: 2x Lari Basis Z2 (35–45 mnt), 1x Tenis Malam (<21.00 WIB), 1x Lari Tempo Z3 (~85 TRIMP).",
    val petaPengaruhTidurSummary: String = "Tidur >= 7,4 jam menaikkan Efficiency Factor lari keesokan pagi rata-rata +2,6%.",
    val monthlyMedians: List<MonthlyMedianRow> = listOf(
        MonthlyMedianRow("Desember 2026", 7, 63, 53, 7.5, 9640, "HRV +2 ms · RHR -1 bpm", true),
        MonthlyMedianRow("November 2026", 30, 61, 54, 7.3, 9180, "HRV +2 ms · Tidur +0,2j", true),
        MonthlyMedianRow("Oktober 2026", 31, 59, 55, 7.1, 8740, "Baseline awal musim", true)
    ),
    val allTimeRecords: List<AllTimeRecordItem> = listOf(
        AllTimeRecordItem("HRV Malam Tertinggi", "71 ms", "18 Nov 2026", SemanticTone.RECOVERY),
        AllTimeRecordItem("Detak Istirahat Terendah", "49 bpm", "22 Nov 2026", SemanticTone.RECOVERY),
        AllTimeRecordItem("Skor Tidur Terbaik", "94 / 100", "15 Nov 2026", SemanticTone.SLEEP),
        AllTimeRecordItem("Langkah Harian Tertinggi", "18.420 langkah", "9 Okt 2026", SemanticTone.SPORT),
        AllTimeRecordItem("Efficiency Factor Lari", "1,54", "28 Nov 2026", SemanticTone.SPORT),
        AllTimeRecordItem("Body Battery Puncak", "98 / 100", "16 Nov 2026", SemanticTone.RECOVERY)
    ),
    val glossaryTerms: List<GlossaryTermItem> = listOf(
        GlossaryTermItem("HRV Malam (ms)", "Variasi jeda antar-detak jantung saat tidur; makin tinggi di dalam pita pribadimu menandakan sistem saraf makin pulih."),
        GlossaryTermItem("ACWR Uncoupled", "Perbandingan beban latihan 7 hari terakhir terhadap rata-rata 21 hari sebelumnya; zona aman berada di 0,80–1,30."),
        GlossaryTermItem("Efficiency Factor (EF)", "Kecepatan atau daya lari dibagi detak jantung; kenaikan EF berarti mesin aerobik makin hemat energi."),
        GlossaryTermItem("TSB (Form Latihan)", "Keseimbangan kebugaran dikurangi kelelahan akut; nilai positif berarti kaki segar untuk sesi kualitas."),
        GlossaryTermItem("Beban Luar Olahraga", "Akumulasi stres & aktivitas harian di luar sesi olahraga Garmin (kerja, jalan kaki, cuaca panas).")
    )
)

// ============================================================================
// DEDICATED MONITORING TAB MODELS (AI Models, Tokens, Supabase & Cloudflare)
// ============================================================================

@Immutable
data class ActiveCortexRoster(
    val leadModel: String = "gemini-2.5-pro",
    val criticModel: String = "claude-sonnet-4-20250514",
    val scoutModel: String = "gemini-2.5-flash",
    val fallbackEdgeModel: String = "@cf/meta/llama-3.3-70b-instruct-fp8-fast",
    val embeddingModel: String = "@cf/baai/bge-m3 (1024-dim)",
    val protocol: String = "wss-3cortex-direct-v1"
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
    val summary: String
)

@Immutable
data class SupabaseMonitorState(
    val projectRef: String = "nwuuyaknehmncknhxhih",
    val region: String = "ap-southeast-1 (Singapura)",
    val reachable: Boolean = true,
    val rttMs: Long = 38L,
    val antiPauseHeartbeat: Boolean = true,
    val dnaVersion: Int = 3,
    val activeModelsCount: Int = 5,
    val providersEncryptedCount: Int = 4,
    val auditRowsSampled: Int = 40,
    val habitsCount: Int = 12,
    val entitiesCount: Int = 8,
    val biolabRowsRecent: Int = 7,
    val hnswVectorDim: Int = 1024,
    val lastCheckedWib: String = "Baru saja"
)

@Immutable
data class CloudflareMonitorState(
    val accountTag: String = "35a5d74f...c1fc",
    val edgeColo: String = "SIN / CGK Edge",
    val nexusPagesReachable: Boolean = true,
    val nexusRttMs: Long = 29L,
    val wssConnected: Boolean = false,
    val wssRttMs: Long = 31L,
    val wssRttHistory: List<Long> = listOf(34L, 31L, 29L, 32L, 30L, 28L, 31L),
    val kvBiolabSynced: Boolean = true,
    val kvLastMetricDate: String = "2026-12-07",
    val biolabPagesReachable: Boolean = true,
    val biolabRttMs: Long = 33L,
    val r2VaultBucket: String = "tricore-nexus-vault",
    val r2ManifestPresent: Boolean = true,
    val r2ManifestBytes: Long = 184320L,
    val latestSyncId: Int = 93,
    val cronWorkerName: String = "tricore-nexus-cron",
    val cronWorkerReachable: Boolean = true,
    val cronRttMs: Long = 27L,
    val cronDispatchReady: Boolean = true,
    val cronSchedulesWib: List<String> = listOf("07:45 WIB", "12:30 WIB", "18:00 WIB", "23:30 WIB"),
    val nextCronScheduleWib: String = "18:00 WIB",
    val nextCronCountdownText: String = "3j 06m lagi"
)

@Immutable
data class EcosystemMonitoringSnapshot(
    val isProbing: Boolean = false,
    val lastProbeWib: String = "Baru saja",
    val activeRoster: ActiveCortexRoster = ActiveCortexRoster(),
    val sessionPromptTokens: Int = 1840,
    val sessionCompletionTokens: Int = 620,
    val total24hPromptTokens: Int = 14820,
    val total24hCompletionTokens: Int = 5390,
    val liveStreamTokensPerSec: Double = 48.5,
    val lastTurnTtfbMs: Long = 195L,
    val frontierModels: List<FrontierModelTelemetry> = listOf(
        FrontierModelTelemetry("gemini-2.5-pro", "gemini", "PRO_SCALE", 1365, 97, 91, 96.4, true, true),
        FrontierModelTelemetry("claude-sonnet-4-20250514", "claude", "PRO_SCALE", 1352, 96, 89, 95.1, true, true),
        FrontierModelTelemetry("gemini-2.5-flash", "gemini", "PRO_SCALE", 1318, 92, 99, 94.8, true, true),
        FrontierModelTelemetry("gpt-4.1", "openai", "HYBRID_CREDITS", 1330, 95, 90, 93.2, true, true),
        FrontierModelTelemetry("@cf/meta/llama-3.3-70b-instruct-fp8-fast", "cloudflare_ai", "EDGE_NATIVE", 1260, 88, 98, 90.5, true, true)
    ),
    val providerQuotas: List<ProviderTokenQuota> = listOf(
        ProviderTokenQuota("gemini", "PRO_SCALE", 1_000_000, 962_400, true, true, null),
        ProviderTokenQuota("claude", "PRO_SCALE", 400_000, 381_200, true, true, null),
        ProviderTokenQuota("openai", "HYBRID_CREDITS", 500_000, 474_900, true, true, null),
        ProviderTokenQuota("openrouter_fallback", "HYBRID_CREDITS", 300_000, 295_000, true, true, null)
    ),
    val turnLedger: List<TurnTokenLedgerEntry> = listOf(
        TurnTokenLedgerEntry(
            id = "led_1",
            timestampWib = "14:45 WIB",
            traceId = "wss_93f4a1",
            leadModel = "gemini-2.5-pro",
            criticModel = "claude-sonnet-4-20250514",
            promptTokens = 1840,
            completionTokens = 620,
            totalTokens = 2460,
            tokensPerSec = 51.2,
            latencyMs = 1420L,
            status = "OK",
            verified = true,
            summary = "Sidang 3-Cortex Direct: verifikasi kesiapan 88, HRV 64 ms, & jadwal latihan sore"
        ),
        TurnTokenLedgerEntry(
            id = "led_2",
            timestampWib = "12:30 WIB",
            traceId = "biocron_1230",
            leadModel = "tricore-nexus-cron",
            criticModel = "verification-gate",
            promptTokens = 0,
            completionTokens = 0,
            totalTokens = 0,
            tokensPerSec = 0.0,
            latencyMs = 310L,
            status = "OK",
            verified = true,
            summary = "Precision Cron 12:30 WIB -> workflow_dispatch Garmin Sync #93 lulus SHA-256"
        )
    ),
    val supabase: SupabaseMonitorState = SupabaseMonitorState(),
    val cloudflare: CloudflareMonitorState = CloudflareMonitorState()
)

// Dynamic Visual Blocks inside 3-Cortex Direct Conversational Card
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
    val badge: String = "3-Cortex Direct",
    val tone: SemanticTone = SemanticTone.SPORT,
    val isStreaming: Boolean = false,
    val visualBlock: ChatVisualBlock? = null,
    val followUps: List<String> = emptyList(),
    val councilBadge: String? = null,
    val leadModelUsed: String? = null,
    val criticModelUsed: String? = null,
    val promptTokensEst: Int = 0,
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
    val completion_tokens: Int? = null,
    val message: String? = null
)
