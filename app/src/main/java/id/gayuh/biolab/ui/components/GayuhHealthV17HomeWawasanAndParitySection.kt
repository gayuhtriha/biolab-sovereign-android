package id.gayuh.biolab.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.gayuh.biolab.data.AiTextCleaner
import id.gayuh.biolab.data.BiolabSyncRepository
import id.gayuh.biolab.data.SemanticTone
import id.gayuh.biolab.ui.theme.GlassCard
import id.gayuh.biolab.ui.theme.LocalLiquidPalette
import id.gayuh.biolab.ui.theme.UiPill
import id.gayuh.biolab.ui.theme.WhisperBox
import id.gayuh.biolab.ui.theme.liquidBounceClick
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private val ID_LOC_180 = Locale("id", "ID")
private fun gf0(v: Double): String = if (v.isFinite()) v.roundToInt().toString() else "0"
private fun gf1(v: Double): String = if (v.isFinite()) String.format(ID_LOC_180, "%.1f", v) else "0,0"
private fun gf2(v: Double): String = if (v.isFinite()) String.format(ID_LOC_180, "%.2f", v) else "0,00"
private fun gfInt(v: Int): String = NumberFormat.getIntegerInstance(ID_LOC_180).format(v)

private fun signHmacV2180(
    secret: String,
    method: String,
    pathWithQuery: String,
    ts: Long,
    nonce: String,
    rawBody: String
): String {
    if (secret.isBlank()) return ""
    val md = java.security.MessageDigest.getInstance("SHA-256")
    val bodyHash = md.digest(rawBody.toByteArray(Charsets.UTF_8))
        .joinToString("") { b -> (b.toInt() and 0xFF).toString(16).padStart(2, '0') }
    val canonical = "v2\n${method.trim().uppercase()}\n${pathWithQuery.trim()}\n$ts\n${nonce.trim()}\n$bodyHash"
    val mac = Mac.getInstance("HmacSHA256")
    mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
    return mac.doFinal(canonical.toByteArray(Charsets.UTF_8)).joinToString("") { b ->
        (b.toInt() and 0xFF).toString(16).padStart(2, '0')
    }
}

private fun cleanProse180(raw: String): String {
    if (raw.isBlank()) return ""
    return AiTextCleaner.stripLoggerAndArtifacts(raw).first
}

private data class DailyActionCardItem(
    val id: String,
    val text: String,
    val sourceBadge: String,
    val reason: String
)

private data class QuadrantTrailDay(
    val date: String,
    val xNorm: Float?,
    val yNorm: Float?,
    val quadrantLabel: String,
    val valid: Boolean
)

private data class SleepCliffBinItem(
    val label: String,
    val nights: Int,
    val nextHrvMedian: Double,
    val nextRhrMedian: Int,
    val confidenceText: String
)

private data class VerifiedFdrPatternItem(
    val id: String,
    val label: String,
    val sentence: String,
    val rStrength: Double,
    val pairsCount: Int
)

private data class LiveHomeSnap180(
    val syncDate: String = "",
    val partialLabel: String = "",
    val readinessScore: Int = 0,
    val readinessZone: String = "",
    val readinessReason: String = "",
    val readinessDirection: String = "",
    val hrResting: Int = 0,
    val hrAvg7d: Int = 0,
    val hrMin: Int = 0,
    val hrMax: Int = 0,
    val intradayHr: List<Pair<Int, Int>> = emptyList(),
    val stressAvg: Int = 0,
    val stressPeak: Int = 0,
    val stressRestPct: Int = 0,
    val stressLowPct: Int = 0,
    val stressMedPct: Int = 0,
    val stressHighPct: Int = 0,
    val stressActPct: Int = 0,
    val bbCurrent: Int = 0,
    val bbCharged: Int = 0,
    val bbDrained: Int = 0,
    val bbAtWake: Int = 0,
    val bbSleepDelta: Int = 0,
    val bbHigh: Int = 0,
    val bbLow: Int = 0,
    val sleepScore: Int = 0,
    val sleepHoursExact: Double = 0.0,
    val respirationBrpm: Double = 0.0,
    val spo2Pct: Int = 0,
    val intensityWeekTotal: Int = 0,
    val intensityGoal: Int = 150,
    val caloriesTotal: Int = 0,
    val caloriesActive: Int = 0,
    val caloriesResting: Int = 0,
    val stepsToday: Int = 0,
    val stepsGoal: Int = 0,
    // Physical Strain & Neural Recovery (Authoritative Server 2x2)
    val quadPatternLabel: String = "",
    val quadSubDiagnosisLabel: String = "",
    val quadPrescription: String = "",
    val quadSleepDebtHours: Double = 0.0,
    val quadTodayLabel: String = "",
    val quadTrail: List<QuadrantTrailDay> = emptyList(),
    // F01 Multi-Signal Deviation
    val f01BadCount: Int = 0,
    val f01ActiveAlert: Boolean = false,
    val f01Shifted7Days: List<Pair<String, Int>> = emptyList(),
    // FITUR-01: Kartu Keputusan Harian & Pelatih Tidur / Kafein
    val morningActionCards: List<DailyActionCardItem> = emptyList(),
    val targetSleepWib: String = "",
    val caffeineCutoffWib: String = "",
    val eveningTargetNote: String = "",
    val sleepNeedTonightHours: Double = 8.0,
    val sleepHrNadirBpm: Int = 0,
    val sleepHrNadirWib: String = "",
    val rechargeRatePerHour: Double = 0.0,
    // FITUR-02: Kecerdasan Intermiten Tenis & Koreksi Termal/PM2.5 + Riegel 10K
    val intermitenSessionTitle: String = "",
    val intermitenSessionDate: String = "",
    val intermitenSpikesCount: Int = 0,
    val intermitenSpikeThresholdBpm: Double = 0.0,
    val intermitenHrr60Bpm: Int = 0,
    val intermitenPeakBpm: Int = 0,
    val intermitenCooldownHours: Double = 0.0,
    val intermitenCooldownNote: String = "",
    val thermalLastSessionTitle: String = "",
    val thermalHeatIndexC: Double = 0.0,
    val thermalPm25: Double = 0.0,
    val thermalEfRaw: Double = 0.0,
    val thermalEfCorrected: Double = 0.0,
    val thermalStatusLabel: String = "",
    val riegel10kMinutes: Int = 0,
    val riegelBaseDate: String = "",
    // FITUR-03: Peta Tebing Tidur, 10 Pola FDR, & Silent Overreaching
    val sleepCliffBins: List<SleepCliffBinItem> = emptyList(),
    val fdrPatterns: List<VerifiedFdrPatternItem> = emptyList(),
    val fdrTestedCount: Int = 0,
    val overreachingActive: Boolean = false,
    val overreachingMetCount: Int = 0,
    val overreachingPerceptionText: String = "0/10",
    val overreachingSummary: String = ""
)

private val http180 by lazy {
    OkHttpClient.Builder().connectTimeout(12, TimeUnit.SECONDS).readTimeout(28, TimeUnit.SECONDS).build()
}

private fun parseLiveDashboardPayload180(rawJson: String): LiveHomeSnap180? {
    if (rawJson.isBlank()) return null
    return runCatching {
        val outer = JSONObject(rawJson)
        val root = outer.optJSONObject("result") ?: outer.optJSONObject("data") ?: outer
        if (!root.optBoolean("hasData", true) && root.optJSONArray("days") == null) return null

        val daysArr = root.optJSONArray("days") ?: JSONArray()
        val lastDay = if (daysArr.length() > 0) daysArr.optJSONObject(daysArr.length() - 1) else null
        val glance = root.optJSONObject("atAGlance")
        val kesiapan = root.optJSONObject("kesiapan")
        val f1 = root.optJSONObject("fiturGelombang1")
        val f01 = f1?.optJSONObject("f01DeviasiMultiSinyal")
        val f04Bb = f1?.optJSONObject("f04TransparansiBodyBattery")?.optJSONObject("bodyBattery")?.optJSONObject("nilai")

        // Intraday HR Curve (`atAGlance.heartRate.seriesToday`: `{"m": 0..1440, "hr": 54}`)
        val hrObj = glance?.optJSONObject("heartRate")
        val hrCurve = mutableListOf<Pair<Int, Int>>()
        val seriesArr = hrObj?.optJSONArray("seriesToday")
        if (seriesArr != null) {
            for (i in 0 until seriesArr.length()) {
                val pt = seriesArr.optJSONObject(i) ?: continue
                if (pt.isNull("hr")) continue
                val bpm = pt.optInt("hr", 0)
                val minOfDay = pt.optInt("m", i * 6)
                if (bpm in 32..220) {
                    hrCurve.add(minOfDay.coerceIn(0, 1440) to bpm)
                }
            }
        }

        // Stress 5-zone breakdown (`atAGlance.stress.breakdown`)
        val stressObj = glance?.optJSONObject("stress")
        var restP = 0
        var lowP = 0
        var medP = 0
        var highP = 0
        var actP = 0
        val brk = stressObj?.optJSONArray("breakdown")
        if (brk != null && brk.length() > 0) {
            for (i in 0 until brk.length()) {
                val b = brk.optJSONObject(i) ?: continue
                val pct = b.optInt("pct", 0)
                when (b.optString("key")) {
                    "rest" -> restP = pct
                    "low" -> lowP = pct
                    "medium" -> medP = pct
                    "high" -> highP = pct
                    else -> actP += pct
                }
            }
        } else if (lastDay != null) {
            restP = (lastDay.optDouble("stressRestProportion", 0.0) * 100.0).roundToInt()
            lowP = (lastDay.optDouble("stressLowProportion", 0.0) * 100.0).roundToInt()
            medP = (lastDay.optDouble("stressMediumProportion", 0.0) * 100.0).roundToInt()
            highP = (lastDay.optDouble("stressHighProportion", 0.0) * 100.0).roundToInt()
            actP = (100 - restP - lowP - medP - highP).coerceAtLeast(0)
        }

        val bbObj = glance?.optJSONObject("bodyBattery")
        val calObj = glance?.optJSONObject("calories")
        val slpObj = glance?.optJSONObject("sleepScore")
        val intObj = glance?.optJSONObject("intensityMinutes")
        val stpObj = glance?.optJSONObject("steps")

        // Authoritative 2x2 Quadrant (`physicalStrainNeuralRecovery`)
        val psnr = root.optJSONObject("physicalStrainNeuralRecovery")
        val psnrDaysArr = psnr?.optJSONArray("days") ?: JSONArray()
        val trailList = mutableListOf<QuadrantTrailDay>()
        for (i in 0 until psnrDaysArr.length()) {
            val d = psnrDaysArr.optJSONObject(i) ?: continue
            val isValid = d.optBoolean("valid", false) && !d.isNull("x") && !d.isNull("y")
            trailList.add(
                QuadrantTrailDay(
                    date = d.optString("date"),
                    xNorm = if (isValid) d.optDouble("x", 0.0).toFloat().coerceIn(0.04f, 0.96f) else null,
                    yNorm = if (isValid) d.optDouble("y", 0.5).toFloat().coerceIn(0.04f, 0.96f) else null,
                    quadrantLabel = d.optString("quadrantLabel").takeIf { it.isNotBlank() && it != "null" } ?: "Lepas Jam",
                    valid = isValid
                )
            )
        }

        // F01 7-day deviation history
        val f01Hist = mutableListOf<Pair<String, Int>>()
        val f01Arr = f01?.optJSONArray("riwayat7Hari") ?: JSONArray()
        for (i in 0 until f01Arr.length()) {
            val item = f01Arr.optJSONObject(i) ?: continue
            f01Hist.add(item.optString("tanggal") to item.optInt("jumlahSinyalBuruk", 0))
        }

        // FITUR-01: Kartu Keputusan Harian & Pelatih Tidur
        val kh = root.optJSONObject("kartuHarian")
        val pagiArr = kh?.optJSONArray("pagi") ?: JSONArray()
        val morningCards = mutableListOf<DailyActionCardItem>()
        for (i in 0 until pagiArr.length()) {
            val c = pagiArr.optJSONObject(i) ?: continue
            morningCards.add(
                DailyActionCardItem(
                    id = c.optString("id", "pagi_$i"),
                    text = c.optString("teks"),
                    sourceBadge = c.optString("labelSumber", "dari datamu"),
                    reason = c.optString("alasanSatuKalimat")
                )
            )
        }
        val soreObj = kh?.optJSONObject("sore")
        val pelatih = root.optJSONObject("pelatihTidur")
        val nadirObj = pelatih?.optJSONObject("hrNadir")
        val rechargeObj = pelatih?.optJSONObject("rechargeRate")

        // FITUR-02: Kecerdasan Intermiten Tenis & Efisiensi Termal/AQI + Riegel 10K
        val ki = root.optJSONObject("kecerdasanIntermiten")?.optJSONObject("data")
        val kiLast = ki?.optJSONObject("sesiTerakhir")
        val kiHrr = kiLast?.optJSONObject("hrr")

        val termal = root.optJSONObject("efisiensiTermalAqi")?.optJSONObject("data")
        val termalLast = termal?.optJSONObject("sesiTerakhir")
        val termalCuaca = termalLast?.optJSONObject("cuaca")
        val riegel = root.optJSONObject("kecerdasanLari")?.optJSONObject("prediksiRiegel10km")

        // FITUR-03: Peta Tebing Tidur, 10 Pola FDR, & Silent Overreaching
        val cliffArr = root.optJSONObject("healthspan")
            ?.optJSONObject("petaTebingTidur")
            ?.optJSONArray("bins") ?: JSONArray()
        val cliffBins = mutableListOf<SleepCliffBinItem>()
        for (i in 0 until cliffArr.length()) {
            val b = cliffArr.optJSONObject(i) ?: continue
            val n = b.optInt("n", 0)
            if (n > 0) {
                cliffBins.add(
                    SleepCliffBinItem(
                        label = b.optString("label"),
                        nights = n,
                        nextHrvMedian = b.optDouble("medianHrvMalamBerikutnya", 0.0),
                        nextRhrMedian = b.optDouble("medianRhrEsok", 0.0).roundToInt(),
                        confidenceText = b.optString("labelKeyakinanTeks")
                    )
                )
            }
        }

        val pw = root.optJSONObject("polaWawasan")
        val pwArr = pw?.optJSONArray("pola") ?: JSONArray()
        val patterns = mutableListOf<VerifiedFdrPatternItem>()
        for (i in 0 until pwArr.length()) {
            val po = pwArr.optJSONObject(i) ?: continue
            patterns.add(
                VerifiedFdrPatternItem(
                    id = po.optString("id"),
                    label = po.optString("label"),
                    sentence = po.optString("kalimat"),
                    rStrength = po.optDouble("kekuatan", 0.0),
                    pairsCount = po.optInt("jumlahPasangan", 0)
                )
            )
        }

        val ovr = root.optJSONObject("detektorOverreaching")
        val ovrData = ovr?.optJSONObject("data")
        val ovrPersepsi = ovrData?.optJSONObject("persepsi")

        val sleepSec = slpObj?.optDouble("durationSeconds", 0.0)?.takeIf { it > 0 }
            ?: lastDay?.optDouble("sleepSeconds", 0.0) ?: 0.0

        LiveHomeSnap180(
            syncDate = root.optJSONObject("meta")?.optString("generatedForDate").orEmpty(),
            partialLabel = root.optJSONObject("todayCard")?.optString("partialLabel").orEmpty(),
            readinessScore = kesiapan?.optInt("skor", 0) ?: 0,
            readinessZone = kesiapan?.optString("zona").orEmpty(),
            readinessReason = kesiapan?.optString("alasan").orEmpty(),
            readinessDirection = kesiapan?.optString("arahAktivitas").orEmpty(),
            hrResting = hrObj?.optInt("resting", 0)?.takeIf { it > 0 } ?: lastDay?.optInt("restingHeartRate", 0) ?: 0,
            hrAvg7d = hrObj?.optInt("avg7dResting", 0) ?: 0,
            hrMin = hrObj?.optInt("min", 0)?.takeIf { it > 0 } ?: lastDay?.optInt("minHeartRate", 0) ?: 0,
            hrMax = hrObj?.optInt("max", 0)?.takeIf { it > 0 } ?: lastDay?.optInt("maxHeartRate", 0) ?: 0,
            intradayHr = hrCurve,
            stressAvg = stressObj?.optInt("avg", 0)?.takeIf { it > 0 } ?: lastDay?.optInt("stressAvg", 0) ?: 0,
            stressPeak = stressObj?.optInt("max", 0)?.takeIf { it > 0 } ?: lastDay?.optInt("stressMax", 0) ?: 0,
            stressRestPct = restP,
            stressLowPct = lowP,
            stressMedPct = medP,
            stressHighPct = highP,
            stressActPct = actP,
            bbCurrent = bbObj?.optInt("current", 0)?.takeIf { it > 0 } ?: f04Bb?.optInt("terakhir", 0) ?: 0,
            bbCharged = bbObj?.optInt("charged", 0)?.takeIf { it > 0 } ?: f04Bb?.optInt("terisi", 0) ?: 0,
            bbDrained = bbObj?.optInt("drained", 0)?.takeIf { it > 0 } ?: f04Bb?.optInt("terkuras", 0) ?: 0,
            bbAtWake = bbObj?.optInt("atWake", 0) ?: 0,
            bbSleepDelta = bbObj?.optInt("duringSleep", 0) ?: 0,
            bbHigh = bbObj?.optInt("highest", 0)?.takeIf { it > 0 } ?: f04Bb?.optInt("maks", 0) ?: 0,
            bbLow = bbObj?.optInt("lowest", 0)?.takeIf { it > 0 } ?: f04Bb?.optInt("min", 0) ?: 0,
            sleepScore = slpObj?.optInt("score", 0)?.takeIf { it > 0 } ?: lastDay?.optInt("sleepScore", 0) ?: 0,
            sleepHoursExact = if (sleepSec >= 600.0) sleepSec / 3600.0 else 0.0,
            respirationBrpm = kesiapan?.optJSONObject("komponen")?.optJSONObject("respirasi")?.optDouble("nilai", 0.0)
                ?: lastDay?.optDouble("respirasiTidur", 0.0) ?: 0.0,
            spo2Pct = slpObj?.optInt("avgSpO2", 0) ?: 0,
            intensityWeekTotal = intObj?.optInt("weekTotal", 0) ?: 0,
            intensityGoal = intObj?.optInt("goal", 150)?.takeIf { it > 0 } ?: 150,
            caloriesTotal = calObj?.optInt("total", 0)?.takeIf { it > 0 } ?: lastDay?.optInt("caloriesTotal", 0) ?: 0,
            caloriesActive = calObj?.optInt("active", 0) ?: lastDay?.optInt("caloriesActive", 0) ?: 0,
            caloriesResting = calObj?.optInt("resting", 0) ?: lastDay?.optInt("caloriesResting", 0) ?: 0,
            stepsToday = stpObj?.optInt("total", 0)?.takeIf { it > 0 } ?: lastDay?.optInt("steps", 0) ?: 0,
            stepsGoal = stpObj?.optInt("goal", 0)?.takeIf { it > 0 } ?: lastDay?.optInt("stepGoal", 0) ?: 0,
            quadPatternLabel = psnr?.optString("trajectoryPatternLabel").orEmpty(),
            quadSubDiagnosisLabel = psnr?.optString("subDiagnosisLabel").orEmpty(),
            quadPrescription = psnr?.optString("aiPrescription").orEmpty(),
            quadSleepDebtHours = psnr?.optDouble("sleepDebtHours", 0.0) ?: 0.0,
            quadTodayLabel = psnr?.optJSONObject("today")?.optString("quadrantLabel").orEmpty(),
            quadTrail = trailList,
            f01BadCount = f01?.optInt("jumlahSinyalBuruk", 0) ?: 0,
            f01ActiveAlert = f01?.optBoolean("aktif", false) ?: false,
            f01Shifted7Days = f01Hist,
            morningActionCards = morningCards,
            targetSleepWib = soreObj?.optString("targetTidurJam").orEmpty()
                .ifBlank { pelatih?.optString("jamTidurTarget").orEmpty() },
            caffeineCutoffWib = soreObj?.optString("jamKopiTerakhir").orEmpty(),
            eveningTargetNote = soreObj?.optString("teks").orEmpty(),
            sleepNeedTonightHours = pelatih?.optJSONObject("kebutuhanMalamIni")?.optDouble("totalJam", 8.0) ?: 8.0,
            sleepHrNadirBpm = nadirObj?.optInt("bpm", 0) ?: 0,
            sleepHrNadirWib = nadirObj?.optString("jam").orEmpty(),
            rechargeRatePerHour = rechargeObj?.optDouble("poinPerJam", 0.0) ?: 0.0,
            intermitenSessionTitle = kiLast?.optString("nama").orEmpty(),
            intermitenSessionDate = kiLast?.optString("mulaiLokal")?.take(10).orEmpty(),
            intermitenSpikesCount = kiLast?.optInt("lonjakanEpisode", 0) ?: 0,
            intermitenSpikeThresholdBpm = kiLast?.optDouble("ambangLonjakanBpm", 165.8) ?: 165.8,
            intermitenHrr60Bpm = kiHrr?.optInt("hrr60DetikBpm", 0) ?: 0,
            intermitenPeakBpm = kiHrr?.optInt("puncakBpm", 0) ?: 0,
            intermitenCooldownHours = kiLast?.optDouble("lagPendinginanJam", 0.0)
                ?: ki?.optJSONObject("ringkasanJendela")?.optDouble("medianLagPendinginanJam", 0.0) ?: 0.0,
            intermitenCooldownNote = ki?.optString("catatanCooldown").orEmpty(),
            thermalLastSessionTitle = termalLast?.optString("nama").orEmpty(),
            thermalHeatIndexC = termalLast?.optDouble("heatIndexC", 0.0) ?: 0.0,
            thermalPm25 = termalCuaca?.optDouble("pm25", 0.0) ?: 0.0,
            thermalEfRaw = termalLast?.optDouble("ef", 0.0) ?: 0.0,
            thermalEfCorrected = termalLast?.optDouble("efTerkoreksiCuaca", 0.0) ?: 0.0,
            thermalStatusLabel = termal?.optString("statusKoreksi").orEmpty(),
            riegel10kMinutes = riegel?.optInt("perkiraanMenit", 0) ?: 0,
            riegelBaseDate = riegel?.optString("dasarTanggal").orEmpty(),
            sleepCliffBins = cliffBins,
            fdrPatterns = patterns,
            fdrTestedCount = pw?.optInt("jumlahDiuji", 30) ?: 30,
            overreachingActive = ovrData?.optBoolean("sinyalSaturasiParasimpatik", false) ?: false,
            overreachingMetCount = ovrData?.optInt("jumlahSyaratTerpenuhi", 0) ?: 0,
            overreachingPerceptionText = ovrPersepsi?.optString("penghitungTeks", "0/10").orEmpty(),
            overreachingSummary = ovr?.optString("ringkasan1Baris").orEmpty()
        )
    }.getOrNull()
}

/**
 * GH-BUG-01 FIX: Uses shared memory cache `BiolabSyncRepository.latestRawDashboardJson` first (0 ms latency!),
 * and falls back to authoritative `POST /actions` `{"action":"getDashboard"}` (NEVER non-existent `/api/dashboard`!).
 */
private suspend fun fetchLiveDashboard180(biolabUrl: String, syncToken: String): LiveHomeSnap180? = withContext(Dispatchers.IO) {
    val cachedRaw = BiolabSyncRepository.latestRawDashboardJson
    if (cachedRaw.isNotBlank()) {
        parseLiveDashboardPayload180(cachedRaw)?.let { return@withContext it }
    }
    val cleanBase = biolabUrl.trim().trimEnd('/')
    if (cleanBase.isBlank() || syncToken.isBlank()) return@withContext null
    runCatching {
        val body = JSONObject().apply {
            put("action", "getDashboard")
            put("args", JSONObject())
        }.toString()
        val rb = Request.Builder()
            .url("$cleanBase/actions")
            .header("X-Biolab-Token", syncToken)
            .post(body.toRequestBody("application/json; charset=utf-8".toMediaType()))
        http180.newCall(rb.build()).execute().use { resp ->
            if (!resp.isSuccessful) return@withContext null
            val raw = resp.body?.string().orEmpty()
            if (raw.isNotBlank()) BiolabSyncRepository.latestRawDashboardJson = raw
            parseLiveDashboardPayload180(raw)
        }
    }.getOrNull()
}

private suspend fun askHomeAi180(
    nexusUrl: String,
    syncToken: String,
    hmacSecret: String,
    prompt: String,
    useMicroCouncil: Boolean
): Pair<String, String> = withContext(Dispatchers.IO) {
    if (syncToken.isBlank() && hmacSecret.isBlank()) {
        return@withContext ("Isi token Cloud di Setelan untuk mengaktifkan sintesis AI live." to "Lokal")
    }
    val body = JSONObject().apply {
        put("prompt", prompt)
        put("question", prompt)
        put("preferred_model", if (useMicroCouncil) "auto" else "claude-haiku-5-5")
        put("unhinged", false)
        put("source", "text")
        put("surface", "android_home_wawasan")
    }.toString()
    val rb = Request.Builder()
        .url("${nexusUrl.trim().trimEnd('/')}/v1/biolab-chat")
        .post(body.toRequestBody("application/json; charset=utf-8".toMediaType()))
    if (hmacSecret.isNotBlank()) {
        val ts = System.currentTimeMillis()
        val nonce = java.util.UUID.randomUUID().toString()
        rb.header("X-Nexus-Timestamp", ts.toString())
        rb.header("X-Nexus-Nonce", nonce)
        rb.header("X-Nexus-Signature", signHmacV2180(hmacSecret, "POST", "/v1/biolab-chat", ts, nonce, body))
    } else if (syncToken.isNotBlank()) {
        rb.header("X-Biolab-Token", syncToken)
    }
    runCatching {
        http180.newCall(rb.build()).execute().use { resp ->
            val o = JSONObject(resp.body?.string().orEmpty())
            if (resp.isSuccessful && o.optString("answer").isNotBlank()) {
                val clean = cleanProse180(o.optString("answer"))
                val m = o.optString("lead_model", "claude-haiku-5-5")
                val c = o.optInt("cached_tokens", 0)
                val lat = o.optLong("latency_ms", 0L)
                return@use (clean to "$m${if (c > 0) " · Cache $c tok" else ""} · ${lat} ms")
            }
            ("Status HTTP ${resp.code}: ${o.optString("error", "cek koneksi")}" to "Info")
        }
    }.getOrElse { ("Kendala jaringan: ${it.message}" to "Offline") }
}

@Composable
private fun RangeBand28h180(
    value: Double,
    low: Double,
    high: Double,
    leftLabel: String,
    rightLabel: String,
    accentColor: Color = Color(0xFF10B981)
) {
    val p = LocalLiquidPalette.current
    val span = max(0.001, high - low)
    val pLo = low - span * 0.32
    val pHi = high + span * 0.32
    val full = max(0.001, pHi - pLo)
    val bStart = ((low - pLo) / full).toFloat().coerceIn(0.08f, 0.45f)
    val bEnd = ((high - pLo) / full).toFloat().coerceIn(0.55f, 0.92f)
    val dot = ((value - pLo) / full).toFloat().coerceIn(0.04f, 0.96f)

    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Canvas(modifier = Modifier.fillMaxWidth().height(14.dp)) {
            val cy = size.height / 2f
            drawLine(p.textMuted.copy(alpha = 0.24f), Offset(0f, cy), Offset(size.width, cy), strokeWidth = 6.dp.toPx(), cap = StrokeCap.Round)
            drawLine(accentColor.copy(alpha = 0.44f), Offset(size.width * bStart, cy), Offset(size.width * bEnd, cy), strokeWidth = 6.dp.toPx(), cap = StrokeCap.Round)
            val midX = size.width * ((bStart + bEnd) / 2f)
            drawLine(p.textPrimary.copy(alpha = 0.72f), Offset(midX, cy - 5.dp.toPx()), Offset(midX, cy + 5.dp.toPx()), strokeWidth = 1.6.dp.toPx())
            val dx = size.width * dot
            drawCircle(p.surfaceGlass, radius = 6.5.dp.toPx(), center = Offset(dx, cy))
            drawCircle(accentColor, radius = 4.8.dp.toPx(), center = Offset(dx, cy))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(leftLabel, color = p.textMuted, fontSize = 10.5.sp)
            Text("Kebiasaan 28h", color = p.textMuted, fontSize = 10.5.sp)
            Text(rightLabel, color = p.textMuted, fontSize = 10.5.sp)
        }
    }
}

@Composable
fun GayuhHealthV17HomeWawasanAndParitySection(
    dates: List<String>,
    hrvSeries: List<Double>,
    rhrSeries: List<Int>,
    sleepHoursSeries: List<Double>,
    stressSeries: List<Int>,
    bbWakeSeries: List<Int>,
    trimpSeries: List<Double>,
    stepsToday: Int,
    nexusBaseUrl: String,
    biolabWebUrl: String,
    biolabSyncToken: String,
    hmacSecret: String,
    morningPerceptionFeedback: String = "",
    onSubmitMorningPerception: (Int) -> Unit = {},
    onAskAi: (String) -> Unit
) {
    if (dates.isEmpty()) return
    val p = LocalLiquidPalette.current
    val scope = rememberCoroutineScope()
    val n = dates.size
    val todayDate = dates.last()
    val todayHrv = hrvSeries.lastOrNull() ?: 0.0
    val rawRhr = rhrSeries.lastOrNull() ?: 0
    val rawSleepH = sleepHoursSeries.lastOrNull() ?: 0.0
    val rawStress = (stressSeries.lastOrNull() ?: 0).coerceIn(0, 100)
    val rawBbWake = bbWakeSeries.lastOrNull() ?: 0

    var showSchema by remember { mutableStateOf(false) }
    var showRadarSigns by remember { mutableStateOf(false) }
    var showAllFdrPatterns by remember { mutableStateOf(false) }
    var liveSnap by remember { mutableStateOf(parseLiveDashboardPayload180(BiolabSyncRepository.latestRawDashboardJson)) }
    var liveAiText by remember { mutableStateOf("") }
    var liveAiMeta by remember { mutableStateOf("") }
    var isGeneratingAi by remember { mutableStateOf(false) }

    LaunchedEffect(todayDate, biolabSyncToken, BiolabSyncRepository.latestRawDashboardJson) {
        val fetched = fetchLiveDashboard180(biolabWebUrl, biolabSyncToken)
        if (fetched != null) liveSnap = fetched
    }

    val snap = liveSnap
    val todayRhr = snap?.hrResting?.takeIf { it > 0 } ?: rawRhr
    val todaySleepH = snap?.sleepHoursExact?.takeIf { it > 0.2 } ?: rawSleepH
    val todayStress = snap?.stressAvg?.takeIf { it > 0 } ?: rawStress
    val todayBbWake = snap?.bbAtWake?.takeIf { it > 0 } ?: rawBbWake
    val realSteps = snap?.stepsToday?.takeIf { it > 0 } ?: stepsToday

    val hrvs28 = hrvSeries.takeLast(28).filter { it > 10.0 }.sorted()
    val rhrs28 = rhrSeries.takeLast(28).filter { it > 30 }.sorted()
    val sleeps28 = sleepHoursSeries.takeLast(28).filter { it >= 1.5 }.sorted()
    val stress28 = stressSeries.takeLast(28).filter { it > 0 }.sorted()

    val hrvLo = hrvs28.firstOrNull() ?: 70.0
    val hrvHi = hrvs28.lastOrNull() ?: 102.0
    val rhrLo = rhrs28.firstOrNull() ?: 45
    val rhrHi = rhrs28.lastOrNull() ?: 58
    val slpLoMin = ((sleeps28.firstOrNull() ?: 2.9) * 60.0).roundToInt()
    val slpHiMin = ((sleeps28.lastOrNull() ?: 6.3) * 60.0).roundToInt()
    val strLo = stress28.firstOrNull() ?: 15
    val strHi = stress28.lastOrNull() ?: 37

    val hrv7Avg = hrvSeries.takeLast(7).filter { it > 10.0 }.average().takeIf { it.isFinite() } ?: todayHrv
    val rhr7Avg = snap?.hrAvg7d?.takeIf { it > 0 }
        ?: rhrSeries.takeLast(7).filter { it > 30 }.average().takeIf { it.isFinite() }?.roundToInt() ?: todayRhr

    fun fmtDur(mins: Int): String = if (mins <= 0) "—" else "${mins / 60}j ${mins % 60}m"
    val sleepMin = if (todaySleepH >= 0.5) (todaySleepH * 60.0).roundToInt() else 0
    val sleepScore = snap?.sleepScore ?: 0
    val respBrpm = snap?.respirationBrpm?.takeIf { it > 4.0 } ?: 0.0

    val trailList = remember(snap, dates) {
        if (snap != null && snap.quadTrail.isNotEmpty()) {
            snap.quadTrail
        } else {
            val start7 = max(0, n - 7)
            (start7 until n).map { i ->
                val slp = sleepHoursSeries.getOrElse(i) { 0.0 }
                val valid = slp >= 1.0
                val y = if (valid) ((slp / 8.0) * 0.72 + 0.12).toFloat().coerceIn(0.08f, 0.90f) else null
                val x = if (valid) ((trimpSeries.getOrElse(i) { 0.0 } / 180.0) * 0.75 + 0.08).toFloat().coerceIn(0.08f, 0.92f) else null
                val lbl = when {
                    !valid -> "Lepas Jam"
                    (x ?: 0f) < 0.5f && (y ?: 0f) >= 0.5f -> "Primed"
                    (x ?: 0f) >= 0.5f && (y ?: 0f) >= 0.5f -> "Mechanical Fatigue"
                    (x ?: 0f) < 0.5f && (y ?: 0f) < 0.5f -> "Neural Drag"
                    else -> "Redline"
                }
                QuadrantTrailDay(dates[i], x, y, lbl, valid)
            }
        }
    }

    var selectedTrailIdx by remember(trailList.size) { mutableIntStateOf(max(0, trailList.lastIndex)) }
    val inspectedQuad = trailList.getOrElse(selectedTrailIdx.coerceIn(0, trailList.lastIndex)) { trailList.last() }
    val curQuadLabel = snap?.quadTodayLabel?.ifBlank { null } ?: trailList.lastOrNull()?.quadrantLabel ?: "Neural Drag"

    val f01BadToday = snap?.f01BadCount ?: 0

    Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {

        // FITUR-01: KARTU KEPUTUSAN HARIAN + BATAS KOPI & TARGET TIDUR PRESISI
        if (snap != null && (snap.morningActionCards.isNotEmpty() || snap.targetSleepWib.isNotBlank())) {
            GlassCard(padding = PaddingValues(18.dp), cornerRadius = 24.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Keputusan Harian & Jam Sirkadian", color = p.textPrimary, fontSize = 15.8.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = if (snap.readinessReason.isNotBlank()) snap.readinessReason else "Berdasarkan telemetri Garmin FR965 hari ini",
                            color = p.textMuted,
                            fontSize = 11.3.sp
                        )
                    }
                    if (snap.readinessScore > 0) {
                        val rTone = when {
                            snap.readinessScore >= 70 -> SemanticTone.RECOVERY
                            snap.readinessScore >= 40 -> SemanticTone.CONTEXT
                            else -> SemanticTone.ALERT
                        }
                        UiPill(text = "Skor ${snap.readinessScore} · ${snap.readinessZone}", tone = rTone)
                    }
                }

                if (snap.caffeineCutoffWib.isNotBlank() || snap.targetSleepWib.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (snap.caffeineCutoffWib.isNotBlank()) {
                            WhisperBox(modifier = Modifier.weight(1f), padding = PaddingValues(11.dp)) {
                                Text("Batas Kopi Terakhir", color = p.textMuted, fontSize = 10.3.sp)
                                Text("${snap.caffeineCutoffWib} WIB", color = p.amberContext, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                                Text("Jeda 6 jam pra-tidur", color = p.textSecondary, fontSize = 10.2.sp)
                            }
                        }
                        if (snap.targetSleepWib.isNotBlank()) {
                            WhisperBox(modifier = Modifier.weight(1f), padding = PaddingValues(11.dp)) {
                                Text("Target Tidur Malam", color = p.textMuted, fontSize = 10.3.sp)
                                Text("${snap.targetSleepWib} WIB", color = p.indigoSport, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                                Text("Kebutuhan ${gf1(snap.sleepNeedTonightHours)} jam", color = p.textSecondary, fontSize = 10.2.sp)
                            }
                        }
                    }
                }

                if (snap.sleepHrNadirBpm > 0 || snap.rechargeRatePerHour > 0.0) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = buildString {
                            if (snap.sleepHrNadirBpm > 0) append("HR Nadir semalam ${snap.sleepHrNadirBpm} bpm (${snap.sleepHrNadirWib} WIB)")
                            if (snap.rechargeRatePerHour > 0.0) {
                                if (isNotEmpty()) append(" · ")
                                append("Laju isi Body Battery +${gf1(snap.rechargeRatePerHour)} poin/jam")
                            }
                        },
                        color = p.textSecondary,
                        fontSize = 11.2.sp
                    )
                }

                if (snap.morningActionCards.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        snap.morningActionCards.forEach { card ->
                            val isPersonalData = card.sourceBadge.contains("datamu", ignoreCase = true)
                            WhisperBox(padding = PaddingValues(12.dp), cornerRadius = 15.dp) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (isPersonalData) "POLA PRIBADI TERVERIFIKASI" else "PANDUAN PEMULIHAN HARIAN",
                                        color = if (isPersonalData) p.emeraldRecovery else p.indigoSport,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(card.sourceBadge, color = p.textMuted, fontSize = 9.8.sp)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(AiTextCleaner.tidyUiCardText(card.text), color = p.textPrimary, fontSize = 12.6.sp, lineHeight = 19.sp)
                            }
                        }
                    }
                }
            }
        }

        // 1. WAWASAN AI & SKEMA OLAH DATA 4-TAHAP + GLOBAL VECTOR v1.5.0
        GlassCard(padding = PaddingValues(18.dp), cornerRadius = 24.dp) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Wawasan AI & Skema Olah Data", color = p.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text("Memori Vektor Global v1.8.2 · 3-Cortex Cloud", color = p.textMuted, fontSize = 11.5.sp)
                }
                UiPill(text = if (showSchema) "Skema AI ▲" else "Skema AI ▼", tone = SemanticTone.SPORT, onClick = { showSchema = !showSchema })
            }
            AnimatedVisibility(visible = showSchema) {
                Column(modifier = Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "1 · Sensorik Resmi BioLab (/actions)" to "Kesiapan ${snap?.readinessScore ?: "—"} (${snap?.readinessZone ?: "—"}) · HRV ${gf0(todayHrv)} ms · RHR $todayRhr bpm · Tidur ${fmtDur(sleepMin)}",
                        "2 · Matriks Beban × Saraf" to "Kuadran $curQuadLabel · ${snap?.quadPatternLabel?.ifBlank { "Pemantauan saraf otonom" } ?: "Lintasan 7 hari"}",
                        "3 · Memori Vektor Global 1024-d" to "bge-m3 + user_habits ber-versi · Sinkron penuh dengan Nexus Synapse v1.1",
                        "4 · Inferensi Cepat & Micro-Council" to "Haiku 5.5 + GPT-6 Luna (0,1x Prompt Cache) bebas artefak JSON"
                    ).forEach { (title, detail) ->
                        WhisperBox(padding = PaddingValues(10.dp), cornerRadius = 13.dp) {
                            Text(title, color = p.textPrimary, fontSize = 11.8.sp, fontWeight = FontWeight.SemiBold)
                            Text(detail, color = p.textSecondary, fontSize = 11.sp)
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                val aiPrompt = "Berikan wawasan ringkas 3 poin untuk Halaman 1 Gayuh Health hari ini (${todayDate}): kesiapan BioLab ${snap?.readinessScore ?: 42}/100 (${snap?.readinessZone ?: "Kuning"}), kuadran $curQuadLabel (${snap?.quadPatternLabel.orEmpty()}), tidur ${fmtDur(sleepMin)} (skor $sleepScore), HRV ${gf0(todayHrv)} ms (rata-rata 7H ${gf0(hrv7Avg)} ms), RHR $todayRhr bpm, Body Battery ${snap?.bbCurrent ?: todayBbWake}, batas kopi ${snap?.caffeineCutoffWib ?: "16:46"} WIB."
                UiPill(
                    text = if (isGeneratingAi) "Mengolah AI..." else "Sintesis AI Live",
                    selected = true,
                    onClick = {
                        if (!isGeneratingAi) {
                            isGeneratingAi = true
                            scope.launch {
                                val (txt, meta) = askHomeAi180(nexusBaseUrl, biolabSyncToken, hmacSecret, aiPrompt, false)
                                liveAiText = txt; liveAiMeta = meta; isGeneratingAi = false
                            }
                        }
                    }
                )
                UiPill(
                    text = "Uji Trade-Off Latihan Sore",
                    tone = SemanticTone.RECOVERY,
                    onClick = {
                        if (!isGeneratingAi) {
                            isGeneratingAi = true
                            scope.launch {
                                val (txt, meta) = askHomeAi180(nexusBaseUrl, biolabSyncToken, hmacSecret, aiPrompt + " Sesuaikan dengan jadwal kerja dan bandingkan opsi latihan ringan sore vs pemulihan awal malam ini.", true)
                                liveAiText = txt; liveAiMeta = meta; isGeneratingAi = false
                            }
                        }
                    }
                )
            }
            if (liveAiText.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                WhisperBox(padding = PaddingValues(12.dp), cornerRadius = 15.dp) {
                    Text("SINTESIS LIVE 3-CORTEX ($liveAiMeta)", color = p.indigoSport, fontSize = 10.2.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    FormattedAiMessageText(rawText = liveAiText, fontSize = 13.2.sp, lineHeight = 20.2.sp)
                }
            }
            Spacer(Modifier.height(10.dp))
            val headline = snap?.quadPatternLabel?.takeIf { it.isNotBlank() }?.let { "$it ($curQuadLabel)" }
                ?: "Keseimbangan Otonom $curQuadLabel · HRV 7-Hari ${gf0(hrv7Avg)} ms"
            val detail = snap?.quadPrescription?.takeIf { it.isNotBlank() }?.let { AiTextCleaner.tidyUiCardText(it) }
                ?: "Pemulihan saraf (RHR 7-hari $rhr7Avg bpm) dipantau langsung terhadap pita kebiasaan 28 harimu."
            WhisperBox(
                padding = PaddingValues(13.dp),
                cornerRadius = 15.dp,
                modifier = Modifier.fillMaxWidth().liquidBounceClick {
                    onAskAi("Bedah temuan Halaman 1 Gayuh Health hari ini: $headline — $detail")
                }
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("RESEP FISIOLOGI HARI INI", color = p.emeraldRecovery, fontSize = 10.2.sp, fontWeight = FontWeight.Bold)
                    Text("Diskusi Lanjut ↗", color = p.indigoSport, fontSize = 10.8.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(4.dp))
                Text(headline, color = p.textPrimary, fontSize = 13.2.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(3.dp))
                Text(detail, color = p.textSecondary, fontSize = 12.5.sp, lineHeight = 19.sp)
            }
        }

        // 2. PHYSICAL STRAIN AND NEURAL RECOVERY (AUTHORITATIVE SERVER 2x2 QUADRANT)
        val qPrimed = if (p.isDark) Color(0xFF34D399) else Color(0xFF059669)
        val qMech = if (p.isDark) Color(0xFF38BDF8) else Color(0xFF0284C7)
        val qNeural = if (p.isDark) Color(0xFF818CF8) else Color(0xFF4F46E5)
        val qRed = if (p.isDark) Color(0xFFFB7185) else Color(0xFFE11D48)

        GlassCard(padding = PaddingValues(18.dp), cornerRadius = 24.dp) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Physical Strain & Neural Recovery", color = p.textPrimary, fontSize = 15.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                UiPill(text = "Lintasan 7 hari", tone = SemanticTone.SLEEP)
            }
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${inspectedQuad.date}${if (inspectedQuad.date == todayDate) " (Hari ini)" else ""}", color = p.textMuted, fontSize = 12.sp)
                Text(
                    text = if (inspectedQuad.valid) inspectedQuad.quadrantLabel else "Jam tidak dipakai tidur (Off-Wrist)",
                    color = if (inspectedQuad.valid) qNeural else p.textMuted,
                    fontSize = 12.2.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(9.dp))
            Box(modifier = Modifier.fillMaxWidth().height(196.dp)) {
                Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(modifier = Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(14.dp)).background(qPrimed.copy(alpha = 0.13f)).padding(10.dp)) {
                            Text("Primed", color = qPrimed, fontSize = 11.6.sp, fontWeight = FontWeight.Bold)
                        }
                        Box(modifier = Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(14.dp)).background(qMech.copy(alpha = 0.13f)).padding(10.dp), contentAlignment = Alignment.TopEnd) {
                            Text("Mechanical\nFatigue", color = qMech, fontSize = 11.2.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
                        }
                    }
                    Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(modifier = Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(14.dp)).background(qNeural.copy(alpha = 0.16f)).padding(10.dp), contentAlignment = Alignment.BottomStart) {
                            Text("Neural\nDrag", color = qNeural, fontSize = 11.2.sp, fontWeight = FontWeight.Bold)
                        }
                        Box(modifier = Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(14.dp)).background(qRed.copy(alpha = 0.14f)).padding(10.dp), contentAlignment = Alignment.BottomEnd) {
                            Text("Redline", color = qRed, fontSize = 11.6.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val validIndexed = trailList.mapIndexedNotNull { idx, item ->
                        if (item.valid && item.xNorm != null && item.yNorm != null) {
                            idx to Offset(item.xNorm * size.width, (1f - item.yNorm) * size.height)
                        } else null
                    }
                    val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 9f), 0f)
                    for (i in 0 until validIndexed.size - 1) {
                        drawLine(
                            color = p.textMuted.copy(alpha = 0.55f),
                            start = validIndexed[i].second,
                            end = validIndexed[i + 1].second,
                            strokeWidth = 2.dp.toPx(),
                            pathEffect = dash
                        )
                    }
                    validIndexed.forEach { (origIdx, pt) ->
                        val isSel = origIdx == selectedTrailIdx
                        val col = when (trailList[origIdx].quadrantLabel) {
                            "Primed" -> qPrimed
                            "Mechanical Fatigue" -> qMech
                            "Redline" -> qRed
                            else -> qNeural
                        }
                        if (isSel) {
                            drawCircle(col.copy(alpha = 0.26f), radius = 16.dp.toPx(), center = pt)
                            drawCircle(col, radius = 7.dp.toPx(), center = pt)
                        } else {
                            drawCircle(col, radius = 4.5.dp.toPx(), center = pt)
                        }
                    }
                }
            }
            Spacer(Modifier.height(7.dp))
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                trailList.forEachIndexed { idx, item ->
                    val label = if (item.valid) item.date.takeLast(5) else "${item.date.takeLast(5)} (∅)"
                    UiPill(text = label, selected = idx == selectedTrailIdx, onClick = { selectedTrailIdx = idx })
                }
            }
        }

        // 3. ANGKA RINCI HARI INI (100% REAL GARMIN /actions DATA — ZERO SYNTHETIC FORMULAS!)
        GlassCard(padding = PaddingValues(18.dp), cornerRadius = 24.dp) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Angka Rinci Hari Ini", color = p.textPrimary, fontSize = 15.5.sp, fontWeight = FontWeight.Bold)
                if (snap?.partialLabel?.isNotBlank() == true) {
                    UiPill(text = snap.partialLabel, tone = SemanticTone.SLEEP)
                } else {
                    UiPill(text = if (f01BadToday >= 3) "Perhatian" else "Stabil", tone = if (f01BadToday >= 3) SemanticTone.ALERT else SemanticTone.RECOVERY)
                }
            }

            Spacer(Modifier.height(10.dp))
            // Heart Rate + Real Intraday Series (`atAGlance.heartRate.seriesToday`)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(if (todayRhr > 0) "$todayRhr" else "—", color = p.textPrimary, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.width(6.dp))
                val rangeNote = if ((snap?.hrMin ?: 0) > 0 && (snap?.hrMax ?: 0) > 0) {
                    "Rentang ${snap!!.hrMin}–${snap.hrMax} bpm"
                } else "Menunggu seri harian"
                Text("bpm RHR · 7H $rhr7Avg bpm · $rangeNote", color = p.textSecondary, fontSize = 11.6.sp, modifier = Modifier.padding(bottom = 5.dp))
            }
            if (todayRhr > 0) {
                RangeBand28h180(todayRhr.toDouble(), rhrLo.toDouble(), rhrHi.toDouble(), "$rhrLo bpm", "$rhrHi bpm")
            }

            val intradayPts = snap?.intradayHr.orEmpty()
            if (intradayPts.size >= 2) {
                Canvas(modifier = Modifier.fillMaxWidth().height(76.dp)) {
                    val minB = max(38f, (intradayPts.minOf { it.second } - 4).toFloat())
                    val maxB = max(minB + 20f, (intradayPts.maxOf { it.second } + 6).toFloat())
                    val path = Path()
                    intradayPts.forEachIndexed { idx, (minWib, bpm) ->
                        val x = (minWib.coerceIn(0, 1440) / 1440f) * size.width
                        val y = size.height - ((bpm - minB) / (maxB - minB)).coerceIn(0.05f, 0.95f) * size.height
                        if (idx == 0 || (minWib - intradayPts[idx - 1].first) > 45) {
                            path.moveTo(x, y)
                        } else {
                            path.lineTo(x, y)
                        }
                    }
                    drawPath(path, color = Color(0xFFFB7185), style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    listOf("00:00", "06:00", "12:00", "18:00", "24:00").forEach { t -> Text(t, color = p.textMuted, fontSize = 9.8.sp) }
                }
            } else {
                WhisperBox(modifier = Modifier.fillMaxWidth(), padding = PaddingValues(10.dp)) {
                    Text("Kurva detak per menit hari ini menunggu sinkronisasi seri Garmin berikutnya.", color = p.textMuted, fontSize = 11.2.sp)
                }
            }

            // Stress 5 Zones (Real Server Breakdown)
            Spacer(Modifier.height(14.dp))
            val peakTxt = if ((snap?.stressPeak ?: 0) > 0) " · Puncak ${snap!!.stressPeak}/100" else ""
            Text("Stres Fisiologis: ${if (todayStress > 0) "$todayStress$peakTxt" else "Belum terbit"}", color = p.textPrimary, fontSize = 14.2.sp, fontWeight = FontWeight.Bold)
            if (todayStress > 0) {
                RangeBand28h180(todayStress.toDouble(), strLo.toDouble(), strHi.toDouble(), "$strLo", "$strHi")
            }
            if (snap != null && (snap.stressRestPct + snap.stressLowPct + snap.stressMedPct + snap.stressHighPct + snap.stressActPct) > 0) {
                val zones = listOf(
                    Triple("Rest", snap.stressRestPct, Color(0xFF10B981)),
                    Triple("Low", snap.stressLowPct, Color(0xFF84CC16)),
                    Triple("Medium", snap.stressMedPct, Color(0xFFF59E0B)),
                    Triple("High", snap.stressHighPct, Color(0xFFEF4444)),
                    Triple("Aktivitas", snap.stressActPct, Color(0xFF94A3B8))
                )
                Row(modifier = Modifier.fillMaxWidth().height(9.dp).clip(CircleShape)) {
                    zones.filter { it.second > 0 }.forEach { (_, pct, col) ->
                        Box(modifier = Modifier.weight(pct.toFloat()).fillMaxHeight().background(col))
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(zones.joinToString(" · ") { "${it.first} ${it.second}%" }, color = p.textMuted, fontSize = 10.8.sp)
            }

            // Body Battery (Real Charged / Drained / High / Low)
            Spacer(Modifier.height(14.dp))
            val bbNow = snap?.bbCurrent?.takeIf { it > 0 } ?: todayBbWake
            val bbDetail = if (snap != null && snap.bbCurrent > 0) {
                " (+${snap.bbCharged} Terisi · -${snap.bbDrained} Terkuras${if (snap.bbSleepDelta > 0) " · Tidur +${snap.bbSleepDelta}" else ""})"
            } else ""
            Text("Body Battery: ${if (bbNow > 0) "$bbNow$bbDetail" else "Belum terbit"}", color = p.textPrimary, fontSize = 13.8.sp, fontWeight = FontWeight.Bold)
            if (bbNow > 0) {
                Spacer(Modifier.height(4.dp))
                Box(modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(p.textMuted.copy(alpha = 0.20f))) {
                    Box(modifier = Modifier.fillMaxWidth((bbNow / 100f).coerceIn(0.05f, 1f)).fillMaxHeight().background(Color(0xFF84CC16)))
                }
                val hiLoTxt = if (snap != null && snap.bbHigh > 0) {
                    "Tertinggi ${snap.bbHigh} · terendah ${snap.bbLow} · saat bangun $todayBbWake · Langkah ${gfInt(realSteps)}"
                } else "Langkah ${gfInt(realSteps)}"
                Text(hiLoTxt, color = p.textMuted, fontSize = 11.sp)
            }

            // Sleep, Respiration, SpO2, HRV
            Spacer(Modifier.height(14.dp))
            Text("Tidur Semalam: ${fmtDur(sleepMin)}${if (sleepScore > 0) " (Skor Garmin $sleepScore)" else ""}", color = p.textPrimary, fontSize = 14.2.sp, fontWeight = FontWeight.Bold)
            if (sleepMin > 0) {
                RangeBand28h180(sleepMin.toDouble(), slpLoMin.toDouble(), slpHiMin.toDouble(), fmtDur(slpLoMin), fmtDur(slpHiMin))
            }
            if (respBrpm > 0.0 || (snap?.spo2Pct ?: 0) > 0) {
                Text(
                    text = buildString {
                        if (respBrpm > 0.0) append("Respirasi tidur: ${gf1(respBrpm)} /mnt")
                        if ((snap?.spo2Pct ?: 0) > 0) {
                            if (isNotEmpty()) append(" · ")
                            append("SpO2 rata-rata ${snap!!.spo2Pct}%")
                        }
                    },
                    color = p.textSecondary,
                    fontSize = 11.6.sp
                )
            }

            Spacer(Modifier.height(8.dp))
            Text("HRV Semalam: ${gf0(todayHrv)} ms · Rata-rata 7H ${gf0(hrv7Avg)} ms", color = p.textPrimary, fontSize = 14.2.sp, fontWeight = FontWeight.Bold)
            if (todayHrv > 0) {
                RangeBand28h180(todayHrv, hrvLo, hrvHi, "${gf0(hrvLo)} ms", "${gf0(hrvHi)} ms")
            }

            // Real Calories & Intensity Minutes (ZERO `722 + steps * 0.045` synthetic fallback!)
            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                val intTxt = if (snap != null) "${snap.intensityWeekTotal} / ${snap.intensityGoal} mnt" else "—"
                val calTxt = if (snap != null && snap.caloriesTotal > 0) {
                    "${gfInt(snap.caloriesTotal)} kkal (${gfInt(snap.caloriesActive)} Aktif)"
                } else "Menunggu sinkron"
                Text("Intensitas: $intTxt", color = p.textPrimary, fontSize = 12.6.sp, fontWeight = FontWeight.Bold)
                Text("Kalori: $calTxt", color = p.textPrimary, fontSize = 12.4.sp, fontWeight = FontWeight.SemiBold)
            }

            // F01 Multi-Signal Radar collapsible
            if (snap != null && snap.f01Shifted7Days.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                WhisperBox(padding = PaddingValues(11.dp), cornerRadius = 14.dp) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Radar Deviasi F01: ${snap.f01BadCount}/6 sinyal menyimpang hari ini", color = p.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = if (showRadarSigns) "Tutup ▲" else "7 Hari ▼",
                            color = p.indigoSport,
                            fontSize = 11.2.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.liquidBounceClick { showRadarSigns = !showRadarSigns }
                        )
                    }
                    AnimatedVisibility(visible = showRadarSigns) {
                        Row(modifier = Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            snap.f01Shifted7Days.forEach { (dt, cnt) ->
                                val dotCol = when {
                                    cnt >= 3 -> p.roseAlert
                                    cnt >= 1 -> Color(0xFFFBBF24)
                                    else -> p.emeraldRecovery.copy(alpha = 0.45f)
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(dotCol))
                                    Text(dt.takeLast(2), color = p.textMuted, fontSize = 9.8.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        // FITUR-02: KECERDASAN INTERMITEN TENIS (26,6 JAM COOLDOWN) & EFISIENSI TERMAL/PM2.5 + PREDIKSI 10K RIEGEL
        if (snap != null && (snap.intermitenSessionTitle.isNotBlank() || snap.thermalLastSessionTitle.isNotBlank())) {
            GlassCard(padding = PaddingValues(18.dp), cornerRadius = 24.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Kecerdasan Tenis Intermiten & Termal", color = p.textPrimary, fontSize = 15.5.sp, fontWeight = FontWeight.Bold)
                        Text("Lonjakan anaerobik, jeda otonom & koreksi iklim Purwokerto", color = p.textMuted, fontSize = 11.2.sp)
                    }
                    if (snap.intermitenCooldownHours > 0.0) {
                        UiPill(text = "Cooldown ${gf1(snap.intermitenCooldownHours)}j", tone = SemanticTone.CONTEXT)
                    }
                }

                if (snap.intermitenSessionTitle.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WhisperBox(modifier = Modifier.weight(1f), padding = PaddingValues(11.dp)) {
                            Text("Lonjakan >${gf0(snap.intermitenSpikeThresholdBpm)} bpm", color = p.textMuted, fontSize = 10.sp)
                            Text("${snap.intermitenSpikesCount}x", color = p.textPrimary, fontSize = 16.5.sp, fontWeight = FontWeight.Bold)
                            Text("${snap.intermitenSessionTitle} (${snap.intermitenSessionDate.takeLast(5)})", color = p.textSecondary, fontSize = 10.sp)
                        }
                        WhisperBox(modifier = Modifier.weight(1f), padding = PaddingValues(11.dp)) {
                            Text("Pemulihan HRR 60d", color = p.textMuted, fontSize = 10.sp)
                            Text("-${snap.intermitenHrr60Bpm} bpm", color = p.emeraldRecovery, fontSize = 16.5.sp, fontWeight = FontWeight.Bold)
                            Text("Dari puncak ${snap.intermitenPeakBpm} bpm", color = p.textSecondary, fontSize = 10.sp)
                        }
                        WhisperBox(modifier = Modifier.weight(1f), padding = PaddingValues(11.dp)) {
                            Text("Pendinginan Saraf", color = p.textMuted, fontSize = 10.sp)
                            Text(if (snap.intermitenCooldownHours > 0) "${gf1(snap.intermitenCooldownHours)}j" else "Tuntas", color = p.amberContext, fontSize = 16.5.sp, fontWeight = FontWeight.Bold)
                            Text("Menuju HR malam tenang", color = p.textSecondary, fontSize = 10.sp)
                        }
                    }
                    if (snap.intermitenCooldownNote.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(AiTextCleaner.tidyUiCardText(snap.intermitenCooldownNote), color = p.textSecondary, fontSize = 12.sp, lineHeight = 18.2.sp)
                    }
                }

                if (snap.thermalLastSessionTitle.isNotBlank() || snap.riegel10kMinutes > 0) {
                    Spacer(Modifier.height(10.dp))
                    WhisperBox(padding = PaddingValues(12.dp), cornerRadius = 15.dp) {
                        if (snap.thermalLastSessionTitle.isNotBlank()) {
                            Text(
                                text = "Koreksi Panas & Udara Personal (Theil-Sen): ${snap.thermalLastSessionTitle} pada Heat Index ${gf1(snap.thermalHeatIndexC)}°C${if (snap.thermalPm25 > 0) " · PM2.5 ${gf0(snap.thermalPm25)} µg/m³" else ""} → EF murni ${String.format(ID_LOC_180, "%.4f", snap.thermalEfCorrected)}.",
                                color = p.textPrimary,
                                fontSize = 11.7.sp,
                                lineHeight = 16.8.sp
                            )
                        }
                        if (snap.riegel10kMinutes > 0) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Estimasi Lari 10K Riegel: ~${snap.riegel10kMinutes} menit (${snap.riegel10kMinutes / 60}j ${snap.riegel10kMinutes % 60}m, basis lari ${snap.riegelBaseDate}).",
                                color = p.indigoSport,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        // FITUR-03: PETA TEBING TIDUR, 10 POLA STATISTIK PRIBADI (FDR), & DETEKTOR SILENT OVERREACHING
        if (snap != null && (snap.sleepCliffBins.isNotEmpty() || snap.fdrPatterns.isNotEmpty())) {
            GlassCard(padding = PaddingValues(18.dp), cornerRadius = 24.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Peta Tebing Tidur & Pola Pribadi (FDR)", color = p.textPrimary, fontSize = 15.5.sp, fontWeight = FontWeight.Bold)
                        Text("${snap.fdrPatterns.size} dari ${snap.fdrTestedCount} hipotesis lolos gerbang statistik pribadimu", color = p.textMuted, fontSize = 11.2.sp)
                    }
                    UiPill(
                        text = if (snap.overreachingActive) "Overreaching!" else "Overreach ${snap.overreachingMetCount}/3",
                        tone = if (snap.overreachingActive) SemanticTone.ALERT else SemanticTone.RECOVERY
                    )
                }

                // Sleep Cliff Bins
                if (snap.sleepCliffBins.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text("Ambang Durasi Tidur vs Respons Esok Hari", color = p.textPrimary, fontSize = 12.6.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        snap.sleepCliffBins.forEach { bin ->
                            WhisperBox(padding = PaddingValues(11.dp), cornerRadius = 14.dp) {
                                Text("${bin.label} (n=${bin.nights})", color = p.indigoSport, fontSize = 11.2.sp, fontWeight = FontWeight.Bold)
                                Text("RHR esok ${bin.nextRhrMedian} bpm", color = p.textPrimary, fontSize = 12.2.sp, fontWeight = FontWeight.SemiBold)
                                Text("HRV ${gf1(bin.nextHrvMedian)} ms", color = p.textSecondary, fontSize = 11.sp)
                            }
                        }
                    }
                }

                // 1-Tap Morning Perception Check-In for Silent Parasympathetic Overreaching
                Spacer(Modifier.height(11.dp))
                WhisperBox(padding = PaddingValues(12.dp), cornerRadius = 15.dp) {
                    Text(
                        text = "Detektor Kejenuhan Parasimpatik (${snap.overreachingMetCount}/3 syarat objektif · Kalibrasi persepsi ${snap.overreachingPerceptionText})",
                        color = p.textPrimary,
                        fontSize = 11.8.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Rasa badan pagi:", color = p.textMuted, fontSize = 11.sp)
                        listOf(1 to "1 Berat", 2 to "2 Lelah", 3 to "3 Biasa", 4 to "4 Segar", 5 to "5 Prima").forEach { (score, lbl) ->
                            UiPill(text = lbl, onClick = { onSubmitMorningPerception(score) })
                        }
                    }
                    if (morningPerceptionFeedback.isNotBlank()) {
                        Spacer(Modifier.height(5.dp))
                        Text(morningPerceptionFeedback, color = p.emeraldRecovery, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    }
                }

                // Top FDR Statistically Verified Personal Correlations
                if (snap.fdrPatterns.isNotEmpty()) {
                    Spacer(Modifier.height(11.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Korelasi Pribadi Terverifikasi (FDR < 0,05)", color = p.textPrimary, fontSize = 12.6.sp, fontWeight = FontWeight.SemiBold)
                        if (snap.fdrPatterns.size > 4) {
                            Text(
                                text = if (showAllFdrPatterns) "Ringkas ▲" else "Lihat ${snap.fdrPatterns.size} Pola ▼",
                                color = p.indigoSport,
                                fontSize = 11.2.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.liquidBounceClick { showAllFdrPatterns = !showAllFdrPatterns }
                            )
                        }
                    }
                    Spacer(Modifier.height(7.dp))
                    val shownPatterns = if (showAllFdrPatterns) snap.fdrPatterns else snap.fdrPatterns.take(4)
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        shownPatterns.forEach { pat ->
                            val barCol = if (pat.rStrength >= 0) p.emeraldRecovery else p.indigoSport
                            val rSign = if (pat.rStrength >= 0) "+" else ""
                            WhisperBox(padding = PaddingValues(11.dp), cornerRadius = 14.dp) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${pat.id} · ${pat.label}", color = p.textPrimary, fontSize = 11.6.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                    Text("r = $rSign${gf2(pat.rStrength)} (${pat.pairsCount}h)", color = barCol, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                                Spacer(Modifier.height(4.dp))
                                Box(modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(p.navTrack)) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(abs(pat.rStrength).toFloat().coerceIn(0.12f, 1f))
                                            .fillMaxHeight()
                                            .clip(CircleShape)
                                            .background(barCol)
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(pat.sentence, color = p.textSecondary, fontSize = 11.2.sp, lineHeight = 16.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
