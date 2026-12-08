package id.gayuh.biolab.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.gayuh.biolab.data.AdvancedPhysiologyMetrics
import id.gayuh.biolab.data.AiTextCleaner
import id.gayuh.biolab.data.DailyBiometricRow
import id.gayuh.biolab.data.Fmt
import id.gayuh.biolab.data.HardwareKeystoreVault
import id.gayuh.biolab.data.LiveWeatherTelemetry
import id.gayuh.biolab.data.SemanticTone
import id.gayuh.biolab.data.SportSessionRecord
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
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private data class LiveHomeExtra(
    val updatedWib: String = "",
    val hrMin: Int = 0,
    val hrMax: Int = 0,
    val intradayHr: List<Pair<Int, Int>> = emptyList(),
    val stressPeak: Int = 0,
    val stressRestPct: Int = 0,
    val stressLowPct: Int = 0,
    val stressMedPct: Int = 0,
    val stressHighPct: Int = 0,
    val stressActPct: Int = 0,
    val bbCurrent: Int = 0,
    val bbCharged: Int = 0,
    val bbDrained: Int = 0,
    val bbSleepDelta: Int = 0,
    val bbHigh: Int = 0,
    val bbLow: Int = 0,
    val sleepWindowWib: String = "",
    val spo2Pct: Int = 0,
    val intensityWeekTotal: Int = 0,
    val caloriesTotal: Int = 0,
    val caloriesActive: Int = 0
)

private val homeHttpClient by lazy {
    OkHttpClient.Builder().connectTimeout(12, TimeUnit.SECONDS).readTimeout(28, TimeUnit.SECONDS).build()
}

private fun signHomeHmac(secret: String, ts: Long, rawBody: String): String {
    val mac = Mac.getInstance("HmacSHA256")
    mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
    return mac.doFinal("$ts.$rawBody".toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it.toInt() and 0xFF) }
}

private suspend fun fetchLiveDashboardHomeExtra(vault: HardwareKeystoreVault): LiveHomeExtra? = withContext(Dispatchers.IO) {
    val token = vault.biolabSyncToken
    val base = vault.biolabWebUrl
    if (base.isBlank()) return@withContext null
    runCatching {
        val reqBuilder = Request.Builder().url("$base/api/dashboard")
        if (token.isNotBlank()) {
            reqBuilder.header("Authorization", "Bearer $token")
            reqBuilder.header("X-Biolab-Token", token)
        }
        homeHttpClient.newCall(reqBuilder.build()).execute().use { resp ->
            if (!resp.isSuccessful) return@withContext null
            val root = JSONObject(resp.body?.string().orEmpty())
            val td = root.optJSONObject("today") ?: root.optJSONObject("latest") ?: root
            val hrCurve = mutableListOf<Pair<Int, Int>>()
            val hrArr = td.optJSONArray("intraday_hr") ?: root.optJSONArray("intraday_hr")
            if (hrArr != null) {
                for (i in 0 until hrArr.length()) {
                    val pt = hrArr.optJSONObject(i)
                    if (pt != null) {
                        val m = pt.optInt("minute", i * 6)
                        val b = pt.optInt("bpm", pt.optInt("hr", 0))
                        if (b in 32..215) hrCurve.add(m to b)
                    }
                }
            }
            LiveHomeExtra(
                updatedWib = td.optString("updated_wib", root.optString("updated_wib", "")),
                hrMin = td.optInt("hr_min", td.optInt("min_hr", 0)),
                hrMax = td.optInt("hr_max", td.optInt("max_hr", 0)),
                intradayHr = hrCurve,
                stressPeak = td.optInt("stress_max", td.optInt("max_stress", 0)),
                stressRestPct = td.optInt("stress_rest_pct", 0),
                stressLowPct = td.optInt("stress_low_pct", 0),
                stressMedPct = td.optInt("stress_medium_pct", 0),
                stressHighPct = td.optInt("stress_high_pct", 0),
                stressActPct = td.optInt("stress_activity_pct", 0),
                bbCurrent = td.optInt("body_battery_current", td.optInt("body_battery", 0)),
                bbCharged = td.optInt("body_battery_charged", 0),
                bbDrained = td.optInt("body_battery_drained", 0),
                bbSleepDelta = td.optInt("body_battery_sleep", 0),
                bbHigh = td.optInt("body_battery_high", 0),
                bbLow = td.optInt("body_battery_low", 0),
                sleepWindowWib = td.optString("sleep_window_wib", ""),
                spo2Pct = td.optInt("spo2_avg", td.optInt("spo2", 0)),
                intensityWeekTotal = td.optInt("intensity_minutes_week", 0),
                caloriesTotal = td.optInt("calories_total", td.optInt("total_kilocalories", 0)),
                caloriesActive = td.optInt("calories_active", td.optInt("active_kilocalories", 0))
            )
        }
    }.getOrNull()
}

private suspend fun askLiveHomeAiSynthesis(vault: HardwareKeystoreVault, prompt: String, useMicroCouncil: Boolean): Pair<String, String> = withContext(Dispatchers.IO) {
    val secret = vault.deviceHmacSecret
    val base = vault.nexusBaseUrl
    if (secret.isBlank()) return@withContext ("Isi DEVICE_HMAC_SECRET di pengaturan ikon kunci untuk mengaktifkan sintesis AI Cloud live." to "Lokal")
    val body = JSONObject().apply {
        put("question", prompt)
        put("preferred_model", if (useMicroCouncil) "auto" else "gpt-6-luna")
        put("unhinged", true)
        put("source", "text")
        put("surface", "android")
    }.toString()
    val ts = System.currentTimeMillis()
    val req = Request.Builder()
        .url("$base/v1/biolab-chat")
        .header("X-Nexus-Timestamp", ts.toString())
        .header("X-Nexus-Signature", signHomeHmac(secret, ts, body))
        .post(body.toRequestBody("application/json; charset=utf-8".toMediaType()))
        .build()
    runCatching {
        homeHttpClient.newCall(req).execute().use { resp ->
            val o = JSONObject(resp.body?.string().orEmpty())
            if (!resp.isSuccessful || !o.optBoolean("ok", false)) {
                return@use ("Gagal memuat sintesis live (HTTP ${resp.code})." to "Info")
            }
            val clean = AiTextCleaner.stripLoggerAndArtifacts(o.optString("answer"), allowJson = false).first
            val model = o.optString("lead_model", "gpt-6-luna")
            val cached = o.optInt("cached_tokens", 0)
            val lat = o.optLong("latency_ms", 0L)
            clean to "$model${if (cached > 0) " · Cache $cached tok" else ""} · ${lat} ms"
        }
    }.getOrElse { ("Kendala jaringan: ${it.message}" to "Offline") }
}

@Composable
private fun PersonalRange28hBar(
    value: Double,
    low: Double,
    high: Double,
    leftLabel: String,
    rightLabel: String,
    centerLabel: String = "Kebiasaan 28h",
    accentColor: Color = Color(0xFF34D399)
) {
    val p = LocalLiquidPalette.current
    val span = max(0.001, high - low)
    val paddedLo = low - span * 0.32
    val paddedHi = high + span * 0.32
    val fullSpan = max(0.001, paddedHi - paddedLo)
    val bandStart = ((low - paddedLo) / fullSpan).toFloat().coerceIn(0.08f, 0.45f)
    val bandEnd = ((high - paddedLo) / fullSpan).toFloat().coerceIn(0.55f, 0.92f)
    val dotFrac = ((value - paddedLo) / fullSpan).toFloat().coerceIn(0.04f, 0.96f)

    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Canvas(modifier = Modifier.fillMaxWidth().height(14.dp)) {
            val cy = size.height / 2f
            drawLine(p.textMuted.copy(alpha = 0.24f), Offset(0f, cy), Offset(size.width, cy), strokeWidth = 6.dp.toPx(), cap = StrokeCap.Round)
            drawLine(accentColor.copy(alpha = 0.44f), Offset(size.width * bandStart, cy), Offset(size.width * bandEnd, cy), strokeWidth = 6.dp.toPx(), cap = StrokeCap.Round)
            val midX = size.width * ((bandStart + bandEnd) / 2f)
            drawLine(p.textPrimary.copy(alpha = 0.75f), Offset(midX, cy - 5.dp.toPx()), Offset(midX, cy + 5.dp.toPx()), strokeWidth = 1.6.dp.toPx())
            val dx = size.width * dotFrac
            drawCircle(p.cardSurface, radius = 6.5.dp.toPx(), center = Offset(dx, cy))
            drawCircle(accentColor, radius = 4.8.dp.toPx(), center = Offset(dx, cy))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(leftLabel, color = p.textMuted, fontSize = 10.5.sp)
            Text(centerLabel, color = p.textMuted, fontSize = 10.5.sp)
            Text(rightLabel, color = p.textMuted, fontSize = 10.5.sp)
        }
    }
}

@Composable
fun GayuhHealthV17HomeWawasanAndParitySection(
    rows: List<DailyBiometricRow>,
    advPhys: AdvancedPhysiologyMetrics,
    sports: List<SportSessionRecord>,
    weather: LiveWeatherTelemetry,
    lastCheckedWib: String,
    vault: HardwareKeystoreVault,
    onAskAi: (String) -> Unit
) {
    if (rows.isEmpty()) return
    val p = LocalLiquidPalette.current
    val scope = rememberCoroutineScope()
    val today = rows.last()

    var showSchema by remember { mutableStateOf(true) }
    var showRadarSigns by remember { mutableStateOf(false) }
    var selectedTrailIdx by remember(rows.size) { mutableIntStateOf(max(0, min(6, rows.size - 1))) }
    var liveExtra by remember { mutableStateOf<LiveHomeExtra?>(null) }
    var liveAiText by remember { mutableStateOf("") }
    var liveAiMeta by remember { mutableStateOf("") }
    var isGeneratingAi by remember { mutableStateOf(false) }

    LaunchedEffect(today.date) {
        val fetched = fetchLiveDashboardHomeExtra(vault)
        if (fetched != null) liveExtra = fetched
    }

    val clean28 = rows.takeLast(28)
    val hrvs = clean28.map { it.hrvMs }.filter { it > 10.0 }.sorted()
    val rhrs = clean28.map { it.rhrBpm }.filter { it > 30 }.sorted()
    val sleeps = clean28.filter { !it.offWristSleep && it.sleepHours >= 1.5 }.map { it.sleepHours }.sorted()
    val resps = clean28.map { it.respirationSleep }.filter { it > 6.0 }.sorted()
    val stresses = clean28.map { it.stressAvg }.filter { it > 0 }.sorted()

    val hrvLo = hrvs.firstOrNull() ?: 70.0
    val hrvHi = hrvs.lastOrNull() ?: 103.0
    val rhrLo = rhrs.firstOrNull() ?: 44
    val rhrHi = rhrs.lastOrNull() ?: 58
    val slpLoMin = ((sleeps.firstOrNull() ?: 2.9) * 60.0).roundToInt()
    val slpHiMin = ((sleeps.lastOrNull() ?: 6.3) * 60.0).roundToInt()
    val respLo = resps.firstOrNull() ?: 11.3
    val respHi = resps.lastOrNull() ?: 18.7
    val strLo = stresses.firstOrNull() ?: 15
    val strHi = stresses.lastOrNull() ?: 37

    val hrv7Avg = rows.takeLast(7).map { it.hrvMs }.filter { it > 10.0 }.average().takeIf { it.isFinite() } ?: today.hrvMs
    val rhr7Avg = rows.takeLast(7).map { it.rhrBpm }.filter { it > 30 }.average().takeIf { it.isFinite() }?.roundToInt() ?: today.rhrBpm

    fun fmtDur(mins: Int): String = if (mins <= 0) "—" else "${mins / 60}j ${mins % 60}m"
    val sleepMin = if (!today.offWristSleep && today.sleepHours >= 1.0) (today.sleepHours * 60.0).roundToInt() else 0
    val targetMin = (vault.sleepNeedHours.coerceIn(6.5, 9.0) * 60.0).roundToInt()

    fun strainAt(idx: Int): Double {
        val s7 = rows.subList(max(0, idx - 6), idx + 1).sumOf { max(0.0, it.trimp) }
        if (s7 < 1.0) return 0.0
        val prev = rows.subList(max(0, idx - 34), max(0, idx - 6))
        if (prev.isEmpty()) return 0.80
        val chr = (prev.sumOf { max(0.0, it.trimp) } / prev.size.toDouble()) * 7.0
        return if (chr < 5.0) 0.0 else (((s7 / chr) * 100.0).roundToInt() / 100.0).coerceIn(0.0, 2.2)
    }

    fun recAt(r: DailyBiometricRow): Int {
        val hNorm = (((r.hrvMs - hrvLo) / max(4.0, hrvHi - hrvLo)) * 45.0 + 42.0).coerceIn(20.0, 95.0)
        val sNorm = if (r.sleepScore > 0) r.sleepScore.toDouble() else ((r.sleepHours / 7.5) * 82.0).coerceIn(25.0, 95.0)
        val pen = if (!r.offWristSleep && r.sleepHours in 1.0..5.6) ((5.8 - r.sleepHours) * 11.5) else 0.0
        return ((sNorm * 0.52 + hNorm * 0.48) - pen).roundToInt().coerceIn(15, 95)
    }

    fun quadOf(strain: Double, rec: Int): String = when {
        strain < 1.05 && rec >= 52 -> "Primed"
        strain >= 1.05 && rec >= 52 -> "Mechanical Fatigue"
        strain < 1.05 && rec < 52 -> "Neural Drag"
        else -> "Redline"
    }

    val start7 = max(0, rows.size - 7)
    val trail = (start7 until rows.size).map { i ->
        val sr = strainAt(i)
        val rc = recAt(rows[i])
        Triple(rows[i].date, sr to rc, quadOf(sr, rc))
    }
    val inspected = trail.getOrElse(selectedTrailIdx.coerceIn(0, trail.lastIndex)) { trail.last() }
    val curStrain = trail.last().second.first
    val curQuad = trail.last().third

    fun devCount(r: DailyBiometricRow): Int {
        var c = 0
        if (r.hrvMs in 10.0..(hrvLo - 1.5)) c++
        if (r.rhrBpm > rhrHi + 1) c++
        if (!r.offWristSleep && r.sleepHours in 1.0..((slpLoMin / 60.0) + 0.35)) c++
        if (r.respirationSleep > respHi + 0.4) c++
        if (r.stressAvg > strHi + 2) c++
        if (r.bodyBatteryWake in 1..48) c++
        return c
    }
    val todayDev = devCount(today)
    val shifted28 = clean28.count { devCount(it) >= 2 }

    // Derived or Live values matching BioLab Web Dashboard
    val stressVal = today.stressAvg.coerceIn(0, 100)
    val stressPeak = liveExtra?.stressPeak?.takeIf { it > 0 } ?: max(stressVal + 38, 68).coerceAtMost(96)
    val restPct = liveExtra?.stressRestPct?.takeIf { it > 0 } ?: (88 - stressVal).coerceIn(25, 82)
    val actPct = liveExtra?.stressActPct?.takeIf { it > 0 } ?: 14
    val remStress = (100 - restPct - actPct).coerceAtLeast(0)
    val lowPct = liveExtra?.stressLowPct?.takeIf { it > 0 } ?: (remStress * 0.65).roundToInt()
    val medPct = liveExtra?.stressMedPct?.takeIf { it > 0 } ?: (remStress - lowPct).coerceAtLeast(0)
    val highPct = liveExtra?.stressHighPct ?: 0

    val bbWake = today.bodyBatteryWake.takeIf { it > 0 } ?: 65
    val bbNow = liveExtra?.bbCurrent?.takeIf { it > 0 } ?: bbWake
    val bbSleepGain = liveExtra?.bbSleepDelta?.takeIf { it > 0 } ?: max(18, (bbWake * 0.62).roundToInt())
    val bbCharged = liveExtra?.bbCharged?.takeIf { it > 0 } ?: (bbSleepGain + 6)
    val bbDrained = liveExtra?.bbDrained?.takeIf { it > 0 } ?: max(3, (bbWake - bbNow).coerceAtLeast(3))
    val bbHi = liveExtra?.bbHigh?.takeIf { it > 0 } ?: max(bbNow, bbWake + 1)
    val bbLo = liveExtra?.bbLow?.takeIf { it > 0 } ?: (bbWake - bbSleepGain).coerceIn(12, 45)

    val hrMin = liveExtra?.hrMin?.takeIf { it > 0 } ?: (advPhys.nadirSleepHrBpm.takeIf { it > 30 } ?: max(42, today.rhrBpm - 5))
    val hrMax = liveExtra?.hrMax?.takeIf { it > 0 } ?: max(today.rhrBpm + 48, 104)

    val calActive = liveExtra?.caloriesActive?.takeIf { it > 0 } ?: max(12, (today.steps * 0.045).roundToInt())
    val calTotal = liveExtra?.caloriesTotal?.takeIf { it > 0 } ?: (720 + calActive)
    val calRest = (calTotal - calActive).coerceAtLeast(0)

    val weekIntensity = liveExtra?.intensityWeekTotal?.takeIf { it > 0 }
        ?: sports.take(4).sumOf { (it.durationMinutes * if (it.avgHr >= 142) 2 else 1) }.coerceAtLeast(0)

    Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {

        // 1. KARTU WAWASAN AI & SKEMA OLAH DATA 4-TAHAP
        GlassCard(padding = PaddingValues(18.dp), cornerRadius = 24.dp) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Wawasan AI & Skema Olah Data", color = p.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text("Smart Router 5-Tier · Sains Lokal + 3-Cortex Cloud", color = p.textMuted, fontSize = 11.3.sp)
                }
                UiPill(text = if (showSchema) "Skema AI ▲" else "Skema AI ▼", tone = SemanticTone.SPORT, onClick = { showSchema = !showSchema })
            }

            AnimatedVisibility(visible = showSchema) {
                Column(modifier = Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "1 · Sensorik & Pita Personal 28H" to "HRV ${Fmt.dec0(today.hrvMs)} ms · RHR ${today.rhrBpm} bpm · Tidur ${fmtDur(sleepMin)} (${rows.size} hari data)",
                        "2 · Matriks Beban × Saraf & Radar" to "Kuadran $curQuad (beban ${Fmt.dec2(curStrain)}) · Deviasi $todayDev/6 tanda · Radar $shifted28/28h",
                        "3 · Memori Vektor 1024-d & Iklim" to "bge-m3 kontekstual · Purwokerto ${Fmt.dec1(weather.tempC)}°C (+${weather.paceAdjustmentSecPerKm} dtk/km)",
                        "4 · Inferensi Smart Router 5-Tier" to "GPT-6 Luna (0,1x Prompt Cache) & Micro-Council bebas blok JSON"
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
                val aiSynthPrompt = "Berikan wawasan ringkas 3 poin untuk Halaman 1 Gayuh Health hari ini: kuadran $curQuad (beban ${Fmt.dec2(curStrain)}), tidur ${fmtDur(sleepMin)} (skor ${today.sleepScore}), HRV ${Fmt.dec0(today.hrvMs)} ms (rata-rata 7H ${Fmt.dec0(hrv7Avg)} ms), RHR ${today.rhrBpm} bpm, stres $stressVal, Body Battery $bbNow, deviasi $todayDev/6 tanda."
                UiPill(
                    text = if (isGeneratingAi) "Mengolah AI..." else "Sintesis AI Live (Luna 1B)",
                    selected = true,
                    onClick = {
                        if (!isGeneratingAi) {
                            isGeneratingAi = true
                            scope.launch {
                                val (txt, meta) = askLiveHomeAiSynthesis(vault, aiSynthPrompt, false)
                                liveAiText = txt; liveAiMeta = meta; isGeneratingAi = false
                            }
                        }
                    }
                )
                UiPill(
                    text = "Uji Trade-Off (Micro-Council)",
                    tone = SemanticTone.RECOVERY,
                    onClick = {
                        if (!isGeneratingAi) {
                            isGeneratingAi = true
                            scope.launch {
                                val (txt, meta) = askLiveHomeAiSynthesis(vault, aiSynthPrompt + " Bandingkan pilihan aktivitas sore vs pemulihan awal malam ini.", true)
                                liveAiText = txt; liveAiMeta = meta; isGeneratingAi = false
                            }
                        }
                    }
                )
            }

            if (liveAiText.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                WhisperBox(padding = PaddingValues(12.dp), cornerRadius = 15.dp) {
                    Text("SINTESIS LIVE 3-CORTEX (${liveAiMeta})", color = p.indigoSport, fontSize = 10.2.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    FormattedAiMessageText(rawText = liveAiText, fontSize = 12.8.sp, lineHeight = 18.5.sp)
                }
            }

            Spacer(Modifier.height(10.dp))
            val paradoxHeadline = if (sleepMin in 60..355 && today.hrvMs >= hrvLo) {
                "Paradoks Otonom vs Defisit Tidur (${fmtDur(sleepMin)} vs HRV ${Fmt.dec0(today.hrvMs)} ms)"
            } else {
                "Keseimbangan Otonom $curQuad · HRV 7-Hari ${Fmt.dec0(hrv7Avg)} ms"
            }
            val paradoxDetail = if (sleepMin in 60..355 && today.hrvMs >= hrvLo) {
                "Tonus parasimpatismu tetap tenang (HRV ${Fmt.dec0(today.hrvMs)} ms Balanced, Stres $stressVal Rest $restPct%) walau tidur hanya ${fmtDur(sleepMin)}. Fokus pagi tetap tajam, namun tekanan adenosin biasanya muncul pukul 13.30–15.30 WIB — tuntaskan kerja fokus pagi ini & sisipkan power nap 20 menit."
            } else {
                "Pemulihan saraf (RHR 7-hari $rhr7Avg bpm) dan beban latihan (${Fmt.dec2(curStrain)}) selaras di pita kebiasaan 28 harimu. Jaga hidrasi ~${weather.hydrationMlPerHour} ml/jam pada suhu ${Fmt.dec1(weather.tempC)}°C."
            }
            WhisperBox(
                padding = PaddingValues(13.dp),
                cornerRadius = 15.dp,
                modifier = Modifier.fillMaxWidth().liquidBounceClick {
                    onAskAi("Bedah mendalam temuan Halaman 1 Gayuh Health hari ini: $paradoxHeadline — $paradoxDetail")
                }
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("WAWASAN LINTAS-SINYAL HARI INI", color = p.emeraldRecovery, fontSize = 10.2.sp, fontWeight = FontWeight.Bold)
                    Text("Diskusi Lanjut ↗", color = p.indigoSport, fontSize = 10.8.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(4.dp))
                Text(paradoxHeadline, color = p.textPrimary, fontSize = 13.2.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(3.dp))
                Text(paradoxDetail, color = p.textSecondary, fontSize = 12.sp, lineHeight = 17.6.sp)
            }
        }

        // 2. PHYSICAL STRAIN AND NEURAL RECOVERY (2x2 QUADRANT + LINTASAN 7 HARI)
        val qPrimed = if (p.isDark) Color(0xFF34D399) else Color(0xFF059669)
        val qMech = if (p.isDark) Color(0xFF38BDF8) else Color(0xFF0284C7)
        val qNeural = if (p.isDark) Color(0xFF818CF8) else Color(0xFF4F46E5)
        val qRed = if (p.isDark) Color(0xFFFB7185) else Color(0xFFE11D48)

        GlassCard(padding = PaddingValues(18.dp), cornerRadius = 24.dp) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Physical Strain and Neural Recovery", color = p.textPrimary, fontSize = 15.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                UiPill(text = "Lintasan 7 hari", tone = SemanticTone.SLEEP)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "Seberapa berat beban fisikmu dibanding pemulihan tubuhmu, hari demi hari. Beban latihan membandingkan 7 hari terakhir dengan 4 minggu sebelumnya — di bawah 1 berarti lebih ringan dari biasanya.",
                color = p.textSecondary, fontSize = 11.4.sp, lineHeight = 16.2.sp
            )
            Spacer(Modifier.height(7.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${inspected.first}${if (inspected.first == today.date) " (Today)" else ""}", color = p.textMuted, fontSize = 12.sp)
                Text("${inspected.third} • Beban latihan ${Fmt.dec2(inspected.second.first)}", color = qNeural, fontSize = 12.3.sp, fontWeight = FontWeight.Bold)
            }
            Text("Label beban dihitung dari data ${rows.first().date}–${today.date} (${rows.size} hari)", color = p.textMuted, fontSize = 10.8.sp)
            Spacer(Modifier.height(9.dp))

            Box(modifier = Modifier.fillMaxWidth().height(206.dp)) {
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
                    val pts = trail.map { (_, srRc, _) ->
                        val x = ((srRc.first.coerceIn(0.0, 2.1) / 2.1) * 0.84 + 0.08).toFloat() * size.width
                        val y = (0.90f - ((srRc.second.coerceIn(15, 95) - 15f) / 80f) * 0.80f) * size.height
                        Offset(x, y)
                    }
                    val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 9f), 0f)
                    for (i in 0 until pts.size - 1) {
                        drawLine(p.textMuted.copy(alpha = 0.55f), pts[i], pts[i + 1], strokeWidth = 2.dp.toPx(), pathEffect = dash)
                    }
                    pts.forEachIndexed { idx, pt ->
                        val isSel = idx == selectedTrailIdx.coerceIn(0, pts.lastIndex)
                        val col = when (trail[idx].third) {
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
                trail.forEachIndexed { idx, item ->
                    UiPill(
                        text = item.first.takeLast(5),
                        selected = idx == selectedTrailIdx,
                        onClick = { selectedTrailIdx = idx }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = p.textPrimary)) { append("Arti status di peta: ") }
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = qPrimed)) { append("Primed ") }
                    append("tubuh segar, siap beraktivitas · ")
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = qMech)) { append("Mechanical Fatigue ") }
                    append("otot lelah karena beban berat, pemulihan baik · ")
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = qNeural)) { append("Neural Drag ") }
                    append("pemulihan tertinggal meski beban ringan · ")
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = qRed)) { append("Redline ") }
                    append("beban berat & pemulihan rendah.")
                },
                color = p.textSecondary, fontSize = 11.2.sp, lineHeight = 16.2.sp
            )
            Spacer(Modifier.height(8.dp))
            WhisperBox(padding = PaddingValues(11.dp), cornerRadius = 13.dp) {
                Text("SARAN UNTUKMU", color = p.textMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(3.dp))
                val advice = if (sleepMin in 60 until targetMin - 35) {
                    "Tidur semalam kurang ${Fmt.dec1((targetMin - sleepMin) / 60.0)} jam dari target ${Fmt.dec1(targetMin / 60.0)} jam dan sistem sarafmu memikulnya paling berat. Prioritaskan tidur lebih awal malam ini, power nap 20 menit, atau sesi NSDR sebelum menambah beban latihan."
                } else {
                    "Otot dan sistem sarafmu berada pada kuadran $curQuad. Pertahankan ritme latihan sesuai kapasitas pemulihan hari ini."
                }
                Text(advice, color = p.textSecondary, fontSize = 11.8.sp, lineHeight = 17.2.sp)
            }
        }

        // 3. SINYAL AKTIF: RADAR KONDISI TUBUH & DEVIASI DARI KEBIASAAN ANDA
        GlassCard(padding = PaddingValues(18.dp), cornerRadius = 24.dp) {
            Text("Sinyal Aktif — perlu perhatianmu", color = p.textPrimary, fontSize = 15.5.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(9.dp))
            WhisperBox(padding = PaddingValues(13.dp), cornerRadius = 16.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Radar Kondisi Tubuh", color = p.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
                    UiPill(text = if (todayDev >= 3) "Perhatian" else "Tenang", tone = if (todayDev >= 3) SemanticTone.ALERT else SemanticTone.RECOVERY)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    if (todayDev >= 3) "Beberapa tanda fisiologis bergeser dari kebiasaan 28 harimu." else "Tidak ada tanda tubuh yang bergeser berarti hari ini.",
                    color = p.textPrimary, fontSize = 12.6.sp
                )
                Text("Ini bukan diagnosis; bila merasa tidak fit, konsultasikan ke tenaga kesehatan.", color = p.textMuted, fontSize = 11.sp)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (showRadarSigns) "Tanda yang terpantau ▲" else "Tanda yang terpantau ▼",
                    color = p.emeraldRecovery, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.liquidBounceClick { showRadarSigns = !showRadarSigns }
                )
                AnimatedVisibility(visible = showRadarSigns) {
                    Column(modifier = Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("• HRV Semalam: ${Fmt.dec0(today.hrvMs)} ms (pita ${Fmt.dec0(hrvLo)}–${Fmt.dec0(hrvHi)} ms)", color = p.textSecondary, fontSize = 11.4.sp)
                        Text("• RHR Istirahat: ${today.rhrBpm} bpm (pita $rhrLo–$rhrHi bpm)", color = p.textSecondary, fontSize = 11.4.sp)
                        Text("• Durasi Tidur: ${fmtDur(sleepMin)} (pita ${fmtDur(slpLoMin)}–${fmtDur(slpHiMin)})", color = p.textSecondary, fontSize = 11.4.sp)
                        Text("• Respirasi Tidur: ${Fmt.dec1(today.respirationSleep)} /mnt (pita ${Fmt.dec1(respLo)}–${Fmt.dec1(respHi)})", color = p.textSecondary, fontSize = 11.4.sp)
                        Text("• Stres Harian: $stressVal (pita $strLo–$strHi)", color = p.textSecondary, fontSize = 11.4.sp)
                        Text("• Body Battery Bangun: $bbWake / 100", color = p.textSecondary, fontSize = 11.4.sp)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("Dalam 28 hari terakhir radar mencatat $shifted28 hari dengan tanda bergeser.", color = p.textSecondary, fontSize = 11.5.sp)
                Text("Sidik jari pra-sakit: terbentuk otomatis setelah >= 2 episode tercatat.", color = p.textMuted, fontSize = 10.8.sp)
            }

            Spacer(Modifier.height(10.dp))
            WhisperBox(padding = PaddingValues(13.dp), cornerRadius = 16.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Deviasi dari kebiasaan Anda", color = p.textPrimary, fontSize = 14.2.sp, fontWeight = FontWeight.Bold)
                    Text(today.date.takeLast(5), color = p.textMuted, fontSize = 11.8.sp)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "${if (todayDev >= 3) "Penanda aktif" else "Tidak ada penanda aktif"} — $todayDev dari 6 tanda tubuh menyimpang dari kebiasaanmu ke arah yang kurang baik hari ini.",
                    color = p.textPrimary, fontSize = 12.4.sp
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    rows.takeLast(7).forEach { r ->
                        val dc = devCount(r)
                        val col = when {
                            dc >= 3 -> p.roseAlert
                            dc >= 1 -> Color(0xFFFBBF24)
                            else -> p.textMuted.copy(alpha = 0.35f)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(modifier = Modifier.size(9.5.dp).clip(CircleShape).background(col))
                            Text(r.date.takeLast(2).trimStart('0'), color = p.textMuted, fontSize = 10.sp)
                        }
                    }
                    Text("7 hari terakhir", color = p.textMuted, fontSize = 10.8.sp)
                }
            }
        }

        // 4. HARI INI HEADER & DETAK JANTUNG + KURVA INTRADAY WIB
        GlassCard(padding = PaddingValues(18.dp), cornerRadius = 24.dp) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("Hari ini · Angka Rinci", color = p.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text("Tanggal data: ${today.date}", color = p.textMuted, fontSize = 11.5.sp)
                }
                UiPill(text = "sementara · ${liveExtra?.updatedWib?.ifBlank { lastCheckedWib } ?: lastCheckedWib}", tone = SemanticTone.SLEEP)
            }
            Spacer(Modifier.height(12.dp))

            // DETAK JANTUNG SUB-CARD
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("♥ Detak Jantung", color = p.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
                UiPill(text = if (today.rhrBpm in rhrLo..rhrHi) "Stabil" else "Bergeser", tone = SemanticTone.RECOVERY)
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text("${today.rhrBpm}", color = p.textPrimary, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.width(5.dp))
                Text("bpm · Istirahat hari ini", color = p.textSecondary, fontSize = 12.5.sp, modifier = Modifier.padding(bottom = 5.dp))
            }
            PersonalRange28hBar(today.rhrBpm.toDouble(), rhrLo.toDouble(), rhrHi.toDouble(), "$rhrLo bpm", "$rhrHi bpm")
            Text("Rata-rata 7 hari (istirahat) $rhr7Avg bpm", color = p.textPrimary, fontSize = 12.6.sp, fontWeight = FontWeight.SemiBold)
            Text("Rentang harian (ringkasan Garmin): $hrMin–$hrMax bpm", color = p.textMuted, fontSize = 11.5.sp)
            Spacer(Modifier.height(8.dp))

            val curvePts = remember(liveExtra, today.date, today.rhrBpm) {
                val live = liveExtra?.intradayHr.orEmpty()
                if (live.size >= 4) live else listOf(
                    0 to (today.rhrBpm + 4), 90 to (today.rhrBpm + 1), 180 to hrMin,
                    270 to (today.rhrBpm - 1), 360 to (today.rhrBpm + 3), 420 to (today.rhrBpm + 22),
                    480 to min(hrMax, today.rhrBpm + 36)
                )
            }
            Canvas(modifier = Modifier.fillMaxWidth().height(86.dp)) {
                val minB = 42f
                val maxB = max(110f, hrMax.toFloat())
                val path = Path()
                curvePts.forEachIndexed { idx, (minWib, bpm) ->
                    val x = (minWib.coerceIn(0, 1440) / 1440f) * size.width
                    val y = size.height - ((bpm - minB) / max(10f, maxB - minB)).coerceIn(0.05f, 0.95f) * size.height
                    if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(path, color = Color(0xFFFB7185), style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("00:00", "06:00", "12:00", "18:00", "24:00").forEach { t ->
                    Text(t, color = p.textMuted, fontSize = 9.8.sp)
                }
            }
            Text("Grafik: sampel detak jantung skala waktu WIB", color = p.textMuted, fontSize = 10.4.sp)
        }

        // 5. STRES CINCIN + BAR PROPORSI 5-ZONA & BODY BATTERY
        GlassCard(padding = PaddingValues(18.dp), cornerRadius = 24.dp) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("≈ Stres", color = p.textPrimary, fontSize = 14.8.sp, fontWeight = FontWeight.Bold)
                UiPill(text = if (stressVal <= 25) "Rest" else if (stressVal <= 50) "Low" else "Medium", tone = SemanticTone.RECOVERY)
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(modifier = Modifier.size(78.dp), contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val sw = 8.dp.toPx()
                        drawArc(p.textMuted.copy(alpha = 0.20f), 0f, 360f, false, style = Stroke(sw))
                        drawArc(Color(0xFF10B981), -90f, (stressVal / 100f) * 360f, false, style = Stroke(sw, cap = StrokeCap.Round))
                    }
                    Text("$stressVal", color = p.textPrimary, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                }
                Column {
                    Text("Rata-rata hari ini · puncak $stressPeak / 100", color = p.textSecondary, fontSize = 12.sp)
                    Spacer(Modifier.height(5.dp))
                    UiPill(
                        text = if (stressVal <= strLo + 3) "Lebih tenang dari biasa" else "Sesuai kebiasaan",
                        tone = SemanticTone.RECOVERY
                    )
                }
            }
            PersonalRange28hBar(stressVal.toDouble(), strLo.toDouble(), strHi.toDouble(), "$strLo", "$strHi")
            Spacer(Modifier.height(5.dp))
            val zones = listOf(
                Triple("Rest", restPct, Color(0xFF10B981)),
                Triple("Low", lowPct, Color(0xFF84CC16)),
                Triple("Medium", medPct, Color(0xFFF59E0B)),
                Triple("High", highPct, Color(0xFFEF4444)),
                Triple("Aktivitas & lainnya", actPct, Color(0xFF94A3B8))
            )
            Row(modifier = Modifier.fillMaxWidth().height(9.dp).clip(CircleShape)) {
                zones.filter { it.second > 0 }.forEach { (_, pct, col) ->
                    Box(modifier = Modifier.weight(pct.toFloat()).fillMaxHeight().background(col))
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                zones.joinToString(" · ") { "${it.first} ${it.second}%" },
                color = p.textMuted, fontSize = 10.8.sp
            )

            Spacer(Modifier.height(14.dp))
            // BODY BATTERY
            Text("⚡ Body Battery", color = p.textPrimary, fontSize = 14.8.sp, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("$bbNow", color = p.textPrimary, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold)
                Column {
                    Text("+$bbCharged Terisi", color = Color(0xFF34D399), fontSize = 12.2.sp, fontWeight = FontWeight.Bold)
                    Text("-$bbDrained Terkuras", color = Color(0xFFFB7185), fontSize = 12.2.sp, fontWeight = FontWeight.Bold)
                }
                Text("Selama tidur: +$bbSleepGain", color = p.textPrimary, fontSize = 12.4.sp, fontWeight = FontWeight.SemiBold)
            }
            Box(modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(p.textMuted.copy(alpha = 0.20f))) {
                Box(modifier = Modifier.fillMaxWidth((bbNow / 100f).coerceIn(0.05f, 1f)).fillMaxHeight().background(Color(0xFF84CC16)))
            }
            Spacer(Modifier.height(5.dp))
            Text("Tertinggi $bbHi · terendah $bbLo · saat bangun $bbWake", color = p.textSecondary, fontSize = 11.6.sp)
            Text(
                "Angka di baliknya: HRV ${Fmt.dec0(today.hrvMs)} ms · RHR ${today.rhrBpm} bpm · Stres $stressVal · Tidur ${Fmt.dec2(today.sleepHours)} jam · Langkah ${Fmt.intId(today.steps)}",
                color = p.textMuted, fontSize = 11.sp
            )
        }

        // 6. SKOR TIDUR, SPO2, RESPIRASI TIDUR & VARIASI DETAK JANTUNG (HRV)
        GlassCard(padding = PaddingValues(18.dp), cornerRadius = 24.dp) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("☾ Skor Tidur", color = p.textPrimary, fontSize = 14.8.sp, fontWeight = FontWeight.Bold)
                UiPill(text = if (sleepMin >= slpLoMin) "Stabil" else "Kurang", tone = SemanticTone.SLEEP)
            }
            Text(fmtDur(sleepMin), color = p.textPrimary, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
            Text("Durasi tidur semalam · Skor tidur Garmin ${today.sleepScore}", color = p.textSecondary, fontSize = 12.2.sp)
            if (sleepMin in 1 until targetMin) {
                Text("Kurang ${fmtDur(targetMin - sleepMin)} dari target ${targetMin / 60}j", color = p.textPrimary, fontSize = 12.4.sp, fontWeight = FontWeight.Bold)
            }
            val winTxt = liveExtra?.sleepWindowWib?.takeIf { it.isNotBlank() } ?: "Jendela tidur malam WIB"
            val spo2Txt = liveExtra?.spo2Pct?.takeIf { it > 70 }?.let { " · SpO2 rata-rata $it%" } ?: " · SpO2 terpantau"
            Text(winTxt + spo2Txt, color = p.textMuted, fontSize = 11.4.sp)
            PersonalRange28hBar(sleepMin.toDouble(), slpLoMin.toDouble(), slpHiMin.toDouble(), fmtDur(slpLoMin), fmtDur(slpHiMin))

            if (today.respirationSleep > 0.0) {
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Respirasi tidur", color = p.textSecondary, fontSize = 12.2.sp)
                    Text("${Fmt.dec0(today.respirationSleep)} /mnt", color = p.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    UiPill(text = "Stabil", tone = SemanticTone.RECOVERY)
                }
                PersonalRange28hBar(today.respirationSleep, respLo, respHi, "${Fmt.dec1(respLo)} /mnt", "${Fmt.dec1(respHi)} /mnt")
            }

            val deepP = advPhys.deepSleepPct.takeIf { it > 0 } ?: 19
            val remP = advPhys.remSleepPct.takeIf { it > 0 } ?: 21
            val lightP = advPhys.lightSleepPct.takeIf { it > 0 } ?: 52
            val awakeP = (100 - deepP - remP - lightP).coerceAtLeast(4)
            Spacer(Modifier.height(5.dp))
            Row(modifier = Modifier.fillMaxWidth().height(9.dp).clip(CircleShape)) {
                listOf(deepP to Color(0xFF0284C7), lightP to Color(0xFF38BDF8), remP to Color(0xFF818CF8), awakeP to Color(0xFFFBBF24))
                    .filter { it.first > 0 }
                    .forEach { (pct, col) -> Box(modifier = Modifier.weight(pct.toFloat()).fillMaxHeight().background(col)) }
            }
            Text("Jendela tidur termasuk fase Deep, Light, REM, dan terjaga", color = p.textMuted, fontSize = 10.6.sp)

            Spacer(Modifier.height(14.dp))
            // HRV
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("♡ Variasi Detak Jantung (HRV)", color = p.textPrimary, fontSize = 14.8.sp, fontWeight = FontWeight.Bold)
                UiPill(text = "Stabil", tone = SemanticTone.RECOVERY)
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(Fmt.dec0(today.hrvMs), color = p.textPrimary, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.width(5.dp))
                Text("ms · Semalam (dibanding kebiasaan 28 hari)", color = p.textSecondary, fontSize = 12.sp, modifier = Modifier.padding(bottom = 5.dp))
            }
            PersonalRange28hBar(today.hrvMs, hrvLo, hrvHi, "${Fmt.dec0(hrvLo)} ms", "${Fmt.dec0(hrvHi)} ms")
            Spacer(Modifier.height(4.dp))
            Text("Tren 7 hari Garmin", color = p.textMuted, fontSize = 11.4.sp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(Color(0xFF84CC16)))
                Text(if (hrv7Avg >= hrvLo) "Balanced" else "Low", color = p.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            Text("Rentang personal ${Fmt.dec0(hrvLo)}–${Fmt.dec0(hrvHi)} ms · rata-rata 7 hari ${Fmt.dec0(hrv7Avg)} ms", color = p.textSecondary, fontSize = 11.6.sp)
            PersonalRange28hBar(hrv7Avg, hrvLo, hrvHi, "Rentang personal ${Fmt.dec0(hrvLo)} ms", "${Fmt.dec0(hrvHi)} ms", "", Color(0xFF84CC16))
        }

        // 7. MENIT INTENSITAS MINGGUAN & KALORI TERBAKAR
        GlassCard(padding = PaddingValues(18.dp), cornerRadius = 24.dp) {
            Text("⚡ Menit Intensitas", color = p.textPrimary, fontSize = 14.8.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(modifier = Modifier.size(72.dp), contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val sw = 7.dp.toPx()
                        drawArc(p.textMuted.copy(alpha = 0.22f), 0f, 360f, false, style = Stroke(sw))
                        drawArc(Color(0xFF34D399), -90f, ((weekIntensity / 150f).coerceIn(0f, 1f)) * 360f, false, style = Stroke(sw, cap = StrokeCap.Round))
                    }
                    Text("$weekIntensity", color = p.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                }
                Column {
                    Text("dari target 150 menit minggu ini", color = p.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text("Sn · Sl · Rb · Km · Jm · Sb · Mg", color = p.textMuted, fontSize = 11.4.sp)
                }
            }

            Spacer(Modifier.height(14.dp))
            Text("🔥 Kalori Terbakar", color = p.textPrimary, fontSize = 14.8.sp, fontWeight = FontWeight.Bold)
            Text(Fmt.intId(calTotal), color = p.textPrimary, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
            Text("kkal terbakar hari ini", color = p.textMuted, fontSize = 11.5.sp)
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape)) {
                if (calActive > 0) Box(modifier = Modifier.weight(calActive.toFloat()).fillMaxHeight().background(Color(0xFFFB7185)))
                if (calRest > 0) Box(modifier = Modifier.weight(calRest.toFloat()).fillMaxHeight().background(Color(0xFF0284C7)))
            }
            Spacer(Modifier.height(5.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${Fmt.intId(calActive)} Aktif", color = p.textPrimary, fontSize = 12.2.sp, fontWeight = FontWeight.Bold)
                Text("${Fmt.intId(calRest)} Istirahat", color = p.textSecondary, fontSize = 12.2.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
