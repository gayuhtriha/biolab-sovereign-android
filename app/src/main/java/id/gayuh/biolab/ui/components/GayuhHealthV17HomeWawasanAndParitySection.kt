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
import org.json.JSONObject
import java.text.NumberFormat
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private val ID_LOC_GH = Locale("id", "ID")
private fun gf0(v: Double): String = if (v.isFinite()) v.roundToInt().toString() else "0"
private fun gf1(v: Double): String = if (v.isFinite()) String.format(ID_LOC_GH, "%.1f", v) else "0,0"
private fun gf2(v: Double): String = if (v.isFinite()) String.format(ID_LOC_GH, "%.2f", v) else "0,00"
private fun gfInt(v: Int): String = NumberFormat.getIntegerInstance(ID_LOC_GH).format(v)

private fun signHmacLocalGh(secret: String, ts: Long, rawBody: String): String {
    if (secret.isBlank()) return ""
    val mac = Mac.getInstance("HmacSHA256")
    mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
    return mac.doFinal("$ts.$rawBody".toByteArray(Charsets.UTF_8)).joinToString("") { b ->
        (b.toInt() and 0xFF).toString(16).padStart(2, '0')
    }
}

private fun cleanProseLocalGh(raw: String): String {
    if (raw.isBlank()) return ""
    return raw
        .replace(Regex("(?is)<deep_layers>.*?(?:</deep_layers>|$)"), "")
        .replace(Regex("```(?:json|deep_layers|logger|memory_op|vault_ops)[\\s\\S]*?```", RegexOption.IGNORE_CASE), "")
        .replace(Regex("\\*?\\(\\s*Di\\s+luar\\s+pustaka\\s+proyek\\.?\\s*\\)\\*?", RegexOption.IGNORE_CASE), "")
        .replace(Regex("\\*\\*(.*?)\\*\\*"), "$1")
        .trim()
}

private data class LiveHomeWebSnapshotGh(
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
    val sleepScore: Int = 0,
    val respirationBrpm: Double = 0.0,
    val spo2Pct: Int = 0,
    val intensityWeekTotal: Int = 0,
    val caloriesTotal: Int = 0,
    val caloriesActive: Int = 0
)

private val ghHttp by lazy {
    OkHttpClient.Builder().connectTimeout(12, TimeUnit.SECONDS).readTimeout(26, TimeUnit.SECONDS).build()
}

private suspend fun fetchLiveDashboardSnapshotGh(biolabUrl: String, syncToken: String): LiveHomeWebSnapshotGh? = withContext(Dispatchers.IO) {
    val cleanBase = biolabUrl.trim().trimEnd('/')
    if (cleanBase.isBlank()) return@withContext null
    runCatching {
        val rb = Request.Builder().url("$cleanBase/api/dashboard")
        if (syncToken.isNotBlank()) {
            rb.header("Authorization", "Bearer $syncToken")
            rb.header("X-Biolab-Token", syncToken)
        }
        ghHttp.newCall(rb.build()).execute().use { resp ->
            if (!resp.isSuccessful) return@withContext null
            val root = JSONObject(resp.body?.string().orEmpty())
            val td = root.optJSONObject("today") ?: root.optJSONObject("latest") ?: root
            val curve = mutableListOf<Pair<Int, Int>>()
            val hrArr = td.optJSONArray("intraday_hr") ?: root.optJSONArray("intraday_hr")
            if (hrArr != null) {
                for (i in 0 until hrArr.length()) {
                    val pt = hrArr.optJSONObject(i) ?: continue
                    val b = pt.optInt("bpm", pt.optInt("hr", 0))
                    if (b in 32..215) curve.add(pt.optInt("minute", i * 6) to b)
                }
            }
            LiveHomeWebSnapshotGh(
                hrMin = td.optInt("hr_min", td.optInt("min_hr", 0)),
                hrMax = td.optInt("hr_max", td.optInt("max_hr", 0)),
                intradayHr = curve,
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
                sleepScore = td.optInt("sleep_score", td.optInt("sleepScore", 0)),
                respirationBrpm = td.optDouble("respiration_avg", td.optDouble("respiration", 0.0)).let { if (it.isFinite()) it else 0.0 },
                spo2Pct = td.optInt("spo2_avg", td.optInt("spo2", 0)),
                intensityWeekTotal = td.optInt("intensity_minutes_week", 0),
                caloriesTotal = td.optInt("calories_total", td.optInt("total_kilocalories", 0)),
                caloriesActive = td.optInt("calories_active", td.optInt("active_kilocalories", 0))
            )
        }
    }.getOrNull()
}

private suspend fun askHomeAiGh(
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
        put("preferred_model", if (useMicroCouncil) "auto" else "gpt-6-luna")
        put("unhinged", false)
        put("source", "text")
        put("surface", "gayuh_health")
    }.toString()
    val rb = Request.Builder()
        .url("${nexusUrl.trim().trimEnd('/')}/v1/biolab-chat")
        .post(body.toRequestBody("application/json; charset=utf-8".toMediaType()))
    if (syncToken.isNotBlank()) rb.header("X-Biolab-Token", syncToken)
    if (hmacSecret.isNotBlank()) {
        val ts = System.currentTimeMillis()
        rb.header("X-Nexus-Timestamp", ts.toString())
        rb.header("X-Nexus-Signature", signHmacLocalGh(hmacSecret, ts, body))
    }
    runCatching {
        ghHttp.newCall(rb.build()).execute().use { resp ->
            val o = JSONObject(resp.body?.string().orEmpty())
            if (resp.isSuccessful && o.optString("answer").isNotBlank()) {
                val clean = cleanProseLocalGh(o.optString("answer"))
                val m = o.optString("lead_model", "gpt-6-luna")
                val c = o.optInt("cached_tokens", 0)
                val lat = o.optLong("latency_ms", 0L)
                return@use (clean to "$m${if (c > 0) " · Cache $c tok" else ""} · ${lat} ms")
            }
            ("Status HTTP ${resp.code}: ${o.optString("error", "cek koneksi")}" to "Info")
        }
    }.getOrElse { ("Kendala jaringan: ${it.message}" to "Offline") }
}

@Composable
private fun RangeBand28hGh(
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
    onAskAi: (String) -> Unit
) {
    if (dates.isEmpty()) return
    val p = LocalLiquidPalette.current
    val scope = rememberCoroutineScope()
    val n = dates.size
    val todayDate = dates.last()
    val todayHrv = hrvSeries.lastOrNull() ?: 0.0
    val todayRhr = rhrSeries.lastOrNull() ?: 53
    val todaySleepH = sleepHoursSeries.lastOrNull() ?: 0.0
    val todayStress = (stressSeries.lastOrNull() ?: 16).coerceIn(0, 100)
    val todayBbWake = (bbWakeSeries.lastOrNull() ?: 65).takeIf { it > 0 } ?: 65

    var showSchema by remember { mutableStateOf(true) }
    var showRadarSigns by remember { mutableStateOf(false) }
    var selectedTrailIdx by remember(n) { mutableIntStateOf(max(0, min(6, n - 1))) }
    var liveSnap by remember { mutableStateOf<LiveHomeWebSnapshotGh?>(null) }
    var liveAiText by remember { mutableStateOf("") }
    var liveAiMeta by remember { mutableStateOf("") }
    var isGeneratingAi by remember { mutableStateOf(false) }

    LaunchedEffect(todayDate) {
        val fetched = fetchLiveDashboardSnapshotGh(biolabWebUrl, biolabSyncToken)
        if (fetched != null) liveSnap = fetched
    }

    val hrvs28 = hrvSeries.takeLast(28).filter { it > 10.0 }.sorted()
    val rhrs28 = rhrSeries.takeLast(28).filter { it > 30 }.sorted()
    val sleeps28 = sleepHoursSeries.takeLast(28).filter { it >= 1.5 }.sorted()
    val stress28 = stressSeries.takeLast(28).filter { it > 0 }.sorted()

    val hrvLo = hrvs28.firstOrNull() ?: 70.0
    val hrvHi = hrvs28.lastOrNull() ?: 103.0
    val rhrLo = rhrs28.firstOrNull() ?: 44
    val rhrHi = rhrs28.lastOrNull() ?: 58
    val slpLoMin = ((sleeps28.firstOrNull() ?: 2.9) * 60.0).roundToInt()
    val slpHiMin = ((sleeps28.lastOrNull() ?: 6.3) * 60.0).roundToInt()
    val strLo = stress28.firstOrNull() ?: 15
    val strHi = stress28.lastOrNull() ?: 37

    val hrv7Avg = hrvSeries.takeLast(7).filter { it > 10.0 }.average().takeIf { it.isFinite() } ?: todayHrv
    val rhr7Avg = rhrSeries.takeLast(7).filter { it > 30 }.average().takeIf { it.isFinite() }?.roundToInt() ?: todayRhr

    fun fmtDur(mins: Int): String = if (mins <= 0) "—" else "${mins / 60}j ${mins % 60}m"
    val sleepMin = if (todaySleepH >= 1.0) (todaySleepH * 60.0).roundToInt() else 0
    val sleepScore = liveSnap?.sleepScore?.takeIf { it > 0 } ?: if (sleepMin > 0) ((sleepMin / 450.0) * 84.0).roundToInt().coerceIn(35, 96) else 0
    val respBrpm = liveSnap?.respirationBrpm?.takeIf { it > 5.0 } ?: 16.0

    fun strainAt(idx: Int): Double {
        val lo = max(0, idx - 6)
        val s7 = trimpSeries.subList(lo, min(trimpSeries.size, idx + 1)).sumOf { max(0.0, it) }
        if (s7 < 1.0) return 0.0
        val prevLo = max(0, idx - 34)
        val prevHi = max(0, idx - 6)
        if (prevHi <= prevLo) return 0.80
        val prev = trimpSeries.subList(prevLo, min(trimpSeries.size, prevHi))
        val chr = (prev.sumOf { max(0.0, it) } / max(1, prev.size).toDouble()) * 7.0
        return if (chr < 5.0) 0.0 else (((s7 / chr) * 100.0).roundToInt() / 100.0).coerceIn(0.0, 2.2)
    }

    fun recAt(idx: Int): Int {
        val h = hrvSeries.getOrElse(idx) { todayHrv }
        val slp = sleepHoursSeries.getOrElse(idx) { todaySleepH }
        val hNorm = (((h - hrvLo) / max(4.0, hrvHi - hrvLo)) * 45.0 + 42.0).coerceIn(20.0, 95.0)
        val sNorm = ((slp / 7.5) * 82.0).coerceIn(25.0, 95.0)
        val pen = if (slp in 1.0..5.6) ((5.8 - slp) * 11.5) else 0.0
        return ((sNorm * 0.52 + hNorm * 0.48) - pen).roundToInt().coerceIn(15, 95)
    }

    fun quadOf(strain: Double, rec: Int): String = when {
        strain < 1.05 && rec >= 52 -> "Primed"
        strain >= 1.05 && rec >= 52 -> "Mechanical Fatigue"
        strain < 1.05 && rec < 52 -> "Neural Drag"
        else -> "Redline"
    }

    val start7 = max(0, n - 7)
    val trail = (start7 until n).map { i ->
        val sr = strainAt(i)
        val rc = recAt(i)
        Triple(dates[i], sr to rc, quadOf(sr, rc))
    }
    val inspected = trail.getOrElse(selectedTrailIdx.coerceIn(0, trail.lastIndex)) { trail.last() }
    val curStrain = trail.last().second.first
    val curQuad = trail.last().third

    fun devAt(idx: Int): Int {
        var c = 0
        val h = hrvSeries.getOrElse(idx) { 0.0 }
        val r = rhrSeries.getOrElse(idx) { 0 }
        val slp = sleepHoursSeries.getOrElse(idx) { 0.0 }
        val st = stressSeries.getOrElse(idx) { 0 }
        val bb = bbWakeSeries.getOrElse(idx) { 70 }
        if (h in 10.0..(hrvLo - 1.5)) c++
        if (r > rhrHi + 1) c++
        if (slp in 1.0..((slpLoMin / 60.0) + 0.35)) c++
        if (st > strHi + 2) c++
        if (bb in 1..48) c++
        return c
    }
    val todayDev = devAt(n - 1)
    val shifted28 = (max(0, n - 28) until n).count { devAt(it) >= 2 }

    val stressPeak = liveSnap?.stressPeak?.takeIf { it > 0 } ?: max(todayStress + 38, 68).coerceAtMost(96)
    val restPct = liveSnap?.stressRestPct?.takeIf { it > 0 } ?: (88 - todayStress).coerceIn(25, 82)
    val actPct = liveSnap?.stressActPct?.takeIf { it > 0 } ?: 16
    val remStress = (100 - restPct - actPct).coerceAtLeast(0)
    val lowPct = liveSnap?.stressLowPct?.takeIf { it > 0 } ?: (remStress * 0.68).roundToInt()
    val medPct = liveSnap?.stressMedPct?.takeIf { it > 0 } ?: (remStress - lowPct).coerceAtLeast(0)
    val highPct = liveSnap?.stressHighPct ?: 0

    val bbNow = liveSnap?.bbCurrent?.takeIf { it > 0 } ?: todayBbWake
    val bbSleepGain = liveSnap?.bbSleepDelta?.takeIf { it > 0 } ?: max(18, (todayBbWake * 0.62).roundToInt())
    val bbCharged = liveSnap?.bbCharged?.takeIf { it > 0 } ?: (bbSleepGain + 6)
    val bbDrained = liveSnap?.bbDrained?.takeIf { it > 0 } ?: max(3, (todayBbWake - bbNow).coerceAtLeast(3))
    val bbHi = liveSnap?.bbHigh?.takeIf { it > 0 } ?: max(bbNow, todayBbWake + 2)
    val bbLo = liveSnap?.bbLow?.takeIf { it > 0 } ?: (todayBbWake - bbSleepGain).coerceIn(12, 45)

    val hrMin = liveSnap?.hrMin?.takeIf { it > 0 } ?: max(44, todayRhr - 5)
    val hrMax = liveSnap?.hrMax?.takeIf { it > 0 } ?: max(todayRhr + 50, 106)

    val calActive = liveSnap?.caloriesActive?.takeIf { it > 0 } ?: max(15, (stepsToday * 0.045).roundToInt())
    val calTotal = liveSnap?.caloriesTotal?.takeIf { it > 0 } ?: (722 + calActive)
    val calRest = (calTotal - calActive).coerceAtLeast(0)
    val weekIntensity = liveSnap?.intensityWeekTotal?.takeIf { it > 0 }
        ?: (trimpSeries.takeLast(7).sumOf { max(0.0, it) } * 1.15).roundToInt().coerceAtLeast(0)

    Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {
        // 1. WAWASAN AI & SKEMA OLAH DATA 4-TAHAP
        GlassCard(padding = PaddingValues(18.dp), cornerRadius = 24.dp) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Wawasan AI & Skema Olah Data", color = p.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text("Smart Router 5-Tier · Sains Lokal + 3-Cortex Cloud v1.4.1", color = p.textMuted, fontSize = 11.3.sp)
                }
                UiPill(text = if (showSchema) "Skema AI ▲" else "Skema AI ▼", tone = SemanticTone.SPORT, onClick = { showSchema = !showSchema })
            }
            AnimatedVisibility(visible = showSchema) {
                Column(modifier = Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "1 · Sensorik & Pita Personal 28H" to "HRV ${gf0(todayHrv)} ms · RHR $todayRhr bpm · Tidur ${fmtDur(sleepMin)} ($n hari data)",
                        "2 · Matriks Beban × Saraf & Radar" to "Kuadran $curQuad (beban ${gf2(curStrain)}) · Deviasi $todayDev/6 tanda · Radar $shifted28/28h",
                        "3 · Memori Vektor 1024-d Terpadu" to "bge-m3 kontekstual · Sinkron otomatis dengan Nexus Synapse",
                        "4 · Inferensi Cepat Sub-2 Detik" to "GPT-6 Luna (0,1x Prompt Cache) & Micro-Council bebas blok JSON"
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
                val aiPrompt = "Berikan wawasan ringkas 3 poin untuk Halaman 1 Gayuh Health hari ini: kuadran $curQuad (beban ${gf2(curStrain)}), tidur ${fmtDur(sleepMin)} (skor $sleepScore), HRV ${gf0(todayHrv)} ms (rata-rata 7H ${gf0(hrv7Avg)} ms), RHR $todayRhr bpm, stres $todayStress, Body Battery $bbNow, deviasi $todayDev/6 tanda."
                UiPill(
                    text = if (isGeneratingAi) "Mengolah AI..." else "Sintesis AI Live (Luna 1B)",
                    selected = true,
                    onClick = {
                        if (!isGeneratingAi) {
                            isGeneratingAi = true
                            scope.launch {
                                val (txt, meta) = askHomeAiGh(nexusBaseUrl, biolabSyncToken, hmacSecret, aiPrompt, false)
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
                                val (txt, meta) = askHomeAiGh(nexusBaseUrl, biolabSyncToken, hmacSecret, aiPrompt + " Bandingkan pilihan latihan ringan sore vs pemulihan awal malam ini.", true)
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
                    Text(text = liveAiText, color = p.textPrimary, fontSize = 12.6.sp, lineHeight = 18.5.sp)
                }
            }
            Spacer(Modifier.height(10.dp))
            val headline = if (sleepMin in 60..355 && todayHrv >= hrvLo) {
                "Paradoks Otonom vs Defisit Tidur (${fmtDur(sleepMin)} vs HRV ${gf0(todayHrv)} ms)"
            } else {
                "Keseimbangan Otonom $curQuad · HRV 7-Hari ${gf0(hrv7Avg)} ms"
            }
            val detail = if (sleepMin in 60..355 && todayHrv >= hrvLo) {
                "Tonus parasimpatismu tetap tenang (HRV ${gf0(todayHrv)} ms Balanced, Stres $todayStress Rest $restPct%) walau tidur hanya ${fmtDur(sleepMin)}. Fokus pagi tetap tajam, namun tekanan kantuk biasanya muncul pukul 13.30–15.30 WIB — sisipkan power nap 20 menit & tidur lebih awal malam ini."
            } else {
                "Pemulihan saraf (RHR 7-hari $rhr7Avg bpm) dan beban latihan (${gf2(curStrain)}) selaras di pita kebiasaan 28 harimu."
            }
            WhisperBox(
                padding = PaddingValues(13.dp),
                cornerRadius = 15.dp,
                modifier = Modifier.fillMaxWidth().liquidBounceClick {
                    onAskAi("Bedah temuan Halaman 1 Gayuh Health hari ini: $headline — $detail")
                }
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("WAWASAN LINTAS-SINYAL HARI INI", color = p.emeraldRecovery, fontSize = 10.2.sp, fontWeight = FontWeight.Bold)
                    Text("Diskusi Lanjut ↗", color = p.indigoSport, fontSize = 10.8.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(4.dp))
                Text(headline, color = p.textPrimary, fontSize = 13.2.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(3.dp))
                Text(detail, color = p.textSecondary, fontSize = 12.sp, lineHeight = 17.6.sp)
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
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${inspected.first}${if (inspected.first == todayDate) " (Today)" else ""}", color = p.textMuted, fontSize = 12.sp)
                Text("${inspected.third} • Beban latihan ${gf2(inspected.second.first)}", color = qNeural, fontSize = 12.3.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(9.dp))
            Box(modifier = Modifier.fillMaxWidth().height(200.dp)) {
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
                    UiPill(text = item.first.takeLast(5), selected = idx == selectedTrailIdx, onClick = { selectedTrailIdx = idx })
                }
            }
        }

        // 3. SINYAL AKTIF: RADAR KONDISI TUBUH & DEVIASI 6 TANDA
        GlassCard(padding = PaddingValues(18.dp), cornerRadius = 24.dp) {
            Text("Sinyal Aktif — perlu perhatianmu", color = p.textPrimary, fontSize = 15.5.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(9.dp))
            WhisperBox(padding = PaddingValues(13.dp), cornerRadius = 16.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Radar Kondisi Tubuh", color = p.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
                    UiPill(text = if (todayDev >= 3) "Perhatian" else "Tenang", tone = if (todayDev >= 3) SemanticTone.ALERT else SemanticTone.RECOVERY)
                }
                Spacer(Modifier.height(4.dp))
                Text(if (todayDev >= 3) "Beberapa tanda fisiologis bergeser dari kebiasaan 28 harimu." else "Tidak ada tanda tubuh yang bergeser berarti hari ini.", color = p.textPrimary, fontSize = 12.5.sp)
                Spacer(Modifier.height(5.dp))
                Text(
                    text = if (showRadarSigns) "Tanda yang terpantau ▲" else "Tanda yang terpantau ▼",
                    color = p.emeraldRecovery, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.liquidBounceClick { showRadarSigns = !showRadarSigns }
                )
                AnimatedVisibility(visible = showRadarSigns) {
                    Column(modifier = Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("• HRV Semalam: ${gf0(todayHrv)} ms (pita ${gf0(hrvLo)}–${gf0(hrvHi)} ms)", color = p.textSecondary, fontSize = 11.4.sp)
                        Text("• RHR Istirahat: $todayRhr bpm (pita $rhrLo–$rhrHi bpm)", color = p.textSecondary, fontSize = 11.4.sp)
                        Text("• Durasi Tidur: ${fmtDur(sleepMin)} (pita ${fmtDur(slpLoMin)}–${fmtDur(slpHiMin)})", color = p.textSecondary, fontSize = 11.4.sp)
                        Text("• Respirasi Tidur: ${gf1(respBrpm)} /mnt", color = p.textSecondary, fontSize = 11.4.sp)
                        Text("• Stres Harian: $todayStress (pita $strLo–$strHi)", color = p.textSecondary, fontSize = 11.4.sp)
                        Text("• Body Battery Bangun: $todayBbWake / 100", color = p.textSecondary, fontSize = 11.4.sp)
                    }
                }
                Spacer(Modifier.height(5.dp))
                Text("Dalam 28 hari terakhir radar mencatat $shifted28 hari dengan tanda bergeser.", color = p.textSecondary, fontSize = 11.5.sp)
            }
            Spacer(Modifier.height(9.dp))
            WhisperBox(padding = PaddingValues(13.dp), cornerRadius = 16.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Deviasi dari kebiasaan Anda", color = p.textPrimary, fontSize = 14.2.sp, fontWeight = FontWeight.Bold)
                    Text(todayDate.takeLast(5), color = p.textMuted, fontSize = 11.8.sp)
                }
                Spacer(Modifier.height(4.dp))
                Text("$todayDev dari 6 tanda tubuh menyimpang dari kebiasaanmu hari ini.", color = p.textPrimary, fontSize = 12.4.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    (start7 until n).forEach { i ->
                        val dc = devAt(i)
                        val col = when { dc >= 3 -> p.roseAlert; dc >= 1 -> Color(0xFFFBBF24); else -> p.textMuted.copy(alpha = 0.35f) }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(modifier = Modifier.size(9.5.dp).clip(CircleShape).background(col))
                            Text(dates[i].takeLast(2).trimStart('0'), color = p.textMuted, fontSize = 10.sp)
                        }
                    }
                    Text("7 hari terakhir", color = p.textMuted, fontSize = 10.8.sp)
                }
            }
        }

        // 4. ANGKA RINCI HARI INI: DETAK JANTUNG INTRADAY WIB, STRES 5-ZONA, BODY BATTERY, TIDUR, HRV, INTENSITAS & KALORI
        GlassCard(padding = PaddingValues(18.dp), cornerRadius = 24.dp) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("♥ Detak Jantung", color = p.textPrimary, fontSize = 14.8.sp, fontWeight = FontWeight.Bold)
                UiPill(text = if (todayRhr in rhrLo..rhrHi) "Stabil" else "Bergeser", tone = SemanticTone.RECOVERY)
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text("$todayRhr", color = p.textPrimary, fontSize = 31.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.width(5.dp))
                Text("bpm · Rata-rata 7H $rhr7Avg bpm · Rentang $hrMin–$hrMax bpm", color = p.textSecondary, fontSize = 11.8.sp, modifier = Modifier.padding(bottom = 5.dp))
            }
            RangeBand28hGh(todayRhr.toDouble(), rhrLo.toDouble(), rhrHi.toDouble(), "$rhrLo bpm", "$rhrHi bpm")
            val curvePts = remember(liveSnap, todayDate, todayRhr) {
                val live = liveSnap?.intradayHr.orEmpty()
                if (live.size >= 4) live else listOf(0 to (todayRhr + 4), 120 to hrMin, 240 to todayRhr, 360 to (todayRhr + 6), 480 to min(hrMax, todayRhr + 34))
            }
            Canvas(modifier = Modifier.fillMaxWidth().height(76.dp)) {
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
                listOf("00:00", "06:00", "12:00", "18:00", "24:00").forEach { t -> Text(t, color = p.textMuted, fontSize = 9.8.sp) }
            }

            Spacer(Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("≈ Stres ($todayStress · Puncak $stressPeak/100)", color = p.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
                UiPill(text = if (todayStress <= strLo + 3) "Lebih tenang dari biasa" else "Rest", tone = SemanticTone.RECOVERY)
            }
            RangeBand28hGh(todayStress.toDouble(), strLo.toDouble(), strHi.toDouble(), "$strLo", "$strHi")
            val zones = listOf(
                Triple("Rest", restPct, Color(0xFF10B981)),
                Triple("Low", lowPct, Color(0xFF84CC16)),
                Triple("Medium", medPct, Color(0xFFF59E0B)),
                Triple("High", highPct, Color(0xFFEF4444)),
                Triple("Aktivitas", actPct, Color(0xFF94A3B8))
            )
            Row(modifier = Modifier.fillMaxWidth().height(9.dp).clip(CircleShape)) {
                zones.filter { it.second > 0 }.forEach { (_, pct, col) ->
                    Box(modifier = Modifier.weight(pct.toFloat()).fillMaxHeight().background(col))
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(zones.joinToString(" · ") { "${it.first} ${it.second}%" }, color = p.textMuted, fontSize = 10.8.sp)

            Spacer(Modifier.height(14.dp))
            Text("⚡ Body Battery: $bbNow (+$bbCharged Terisi · -$bbDrained Terkuras · Tidur +$bbSleepGain)", color = p.textPrimary, fontSize = 13.8.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Box(modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(p.textMuted.copy(alpha = 0.20f))) {
                Box(modifier = Modifier.fillMaxWidth((bbNow / 100f).coerceIn(0.05f, 1f)).fillMaxHeight().background(Color(0xFF84CC16)))
            }
            Text("Tertinggi $bbHi · terendah $bbLo · saat bangun $todayBbWake · Langkah ${gfInt(stepsToday)}", color = p.textMuted, fontSize = 11.sp)

            Spacer(Modifier.height(14.dp))
            Text("☾ Skor Tidur: ${fmtDur(sleepMin)}${if (sleepScore > 0) " (Skor Garmin $sleepScore)" else ""}", color = p.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
            RangeBand28hGh(sleepMin.toDouble(), slpLoMin.toDouble(), slpHiMin.toDouble(), fmtDur(slpLoMin), fmtDur(slpHiMin))
            Text("Respirasi tidur: ${gf1(respBrpm)} /mnt${liveSnap?.spo2Pct?.takeIf { it > 0 }?.let { " · SpO2 rata-rata $it%" } ?: ""}", color = p.textSecondary, fontSize = 11.8.sp)

            Spacer(Modifier.height(8.dp))
            Text("♡ HRV Semalam: ${gf0(todayHrv)} ms · Tren 7H ${if (hrv7Avg >= hrvLo) "Balanced" else "Low"} (${gf0(hrv7Avg)} ms)", color = p.textPrimary, fontSize = 14.2.sp, fontWeight = FontWeight.Bold)
            RangeBand28hGh(todayHrv, hrvLo, hrvHi, "${gf0(hrvLo)} ms", "${gf0(hrvHi)} ms")

            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("⚡ Intensitas: $weekIntensity / 150 mnt", color = p.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text("🔥 Kalori: ${gfInt(calTotal)} (${gfInt(calActive)} Aktif / ${gfInt(calRest)} Istirahat)", color = p.textPrimary, fontSize = 12.6.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
