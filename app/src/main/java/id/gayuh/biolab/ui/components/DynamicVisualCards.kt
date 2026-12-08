package id.gayuh.biolab.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.gayuh.biolab.data.AdvancedPhysiologyMetrics
import id.gayuh.biolab.data.AiTextCleaner
import id.gayuh.biolab.data.ChatVisualBlock
import id.gayuh.biolab.data.Fmt
import id.gayuh.biolab.data.HeartRateHeatmapMatrix
import id.gayuh.biolab.data.SemanticTone
import id.gayuh.biolab.data.SportSessionRecord
import id.gayuh.biolab.ui.theme.GlassCard
import id.gayuh.biolab.ui.theme.LocalLiquidPalette
import id.gayuh.biolab.ui.theme.UiPill
import id.gayuh.biolab.ui.theme.WhisperBox
import id.gayuh.biolab.ui.theme.liquidBounceClick
import id.gayuh.biolab.ui.theme.toneColor
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun BaselinePositionTile(
    title: String,
    valueText: String,
    badgeText: String,
    baselineLabel: String,
    markerFraction: Float,
    tone: SemanticTone,
    modifier: Modifier = Modifier
) {
    val p = LocalLiquidPalette.current
    val accent = p.toneColor(tone)
    val animMarker by animateFloatAsState(
        targetValue = markerFraction.coerceIn(0.06f, 0.94f),
        animationSpec = spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessLow),
        label = "baselineMarker"
    )

    GlassCard(
        modifier = modifier,
        padding = PaddingValues(15.dp),
        cornerRadius = 22.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                color = p.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(4.dp))
            UiPill(text = badgeText, tone = tone)
        }

        Spacer(Modifier.height(7.dp))

        Text(
            text = valueText,
            color = p.textPrimary,
            fontSize = 21.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )

        Spacer(Modifier.height(9.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
        ) {
            val w = size.width
            val h = size.height
            val trackH = 4.dp.toPx()
            val yTop = (h - trackH) * 0.5f

            drawRoundRect(
                color = p.navTrack,
                topLeft = Offset(0f, yTop),
                size = Size(w, trackH),
                cornerRadius = CornerRadius(trackH, trackH)
            )
            drawRoundRect(
                color = accent.copy(alpha = 0.28f),
                topLeft = Offset(w * 0.25f, yTop),
                size = Size(w * 0.50f, trackH),
                cornerRadius = CornerRadius(trackH, trackH)
            )
            val dotX = w * animMarker
            drawCircle(color = accent, radius = 4.dp.toPx(), center = Offset(dotX, h * 0.5f))
        }

        Spacer(Modifier.height(4.dp))

        Text(
            text = baselineLabel,
            color = p.textMuted,
            fontSize = 10.8.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun AutonomicAndSleepArchitectureCard(
    adv: AdvancedPhysiologyMetrics,
    sleepDebtHours: Double,
    sriScore: Double?
) {
    val p = LocalLiquidPalette.current
    val (cvLabel, cvColor) = when {
        adv.hrvCv7dPct <= 0.0 -> "Menunggu data" to p.textMuted
        adv.hrvCv7dPct < 2.2 -> "Sempit (<2,2%)" to p.amberContext
        adv.hrvCv7dPct <= 8.5 -> "Stabil (3–8%)" to p.emeraldRecovery
        else -> "Fluktuasi (>8,5%)" to p.amberContext
    }

    GlassCard(padding = PaddingValues(18.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Saraf Otonom & Arsitektur Tidur",
                    color = p.textPrimary,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = adv.autonomicStatus,
                    color = p.textMuted,
                    fontSize = 11.5.sp
                )
            }
            if (adv.lnRmssd > 0.0) {
                UiPill(text = "lnRMSSD ${Fmt.dec2(adv.lnRmssd)}", tone = SemanticTone.RECOVERY)
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WhisperBox(modifier = Modifier.weight(1f), padding = PaddingValues(11.dp)) {
                Text("CV HRV 7H", color = p.textMuted, fontSize = 10.2.sp)
                Text("${Fmt.dec1(adv.hrvCv7dPct)}%", color = p.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(cvLabel, color = cvColor, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            WhisperBox(modifier = Modifier.weight(1f), padding = PaddingValues(11.dp)) {
                Text("HR Nadir Tidur", color = p.textMuted, fontSize = 10.2.sp)
                Text(if (adv.nadirSleepHrBpm > 0) "${adv.nadirSleepHrBpm} bpm" else "—", color = p.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text("Titik terendah", color = p.textSecondary, fontSize = 10.sp)
            }
            WhisperBox(modifier = Modifier.weight(1f), padding = PaddingValues(11.dp)) {
                Text("Respirasi", color = p.textMuted, fontSize = 10.2.sp)
                Text(if (adv.respirationSleepBrpm > 0) Fmt.dec1(adv.respirationSleepBrpm) else "—", color = p.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text("napas/mnt", color = p.textSecondary, fontSize = 10.sp)
            }
        }

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (adv.lastNightOffWrist && !adv.sleepReferenceDate.isNullOrBlank()) {
                    "Fase Tidur (${adv.sleepReferenceDate} · semalam lepas jam)"
                } else {
                    "Proporsi Fase Tidur"
                },
                color = p.textSecondary,
                fontSize = 11.4.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            val debtSummary = buildString {
                if (sriScore != null && sriScore > 0.0) {
                    append("SRI ${Fmt.dec1(sriScore)} · ")
                }
                append("Defisit 7M ${Fmt.dec1(sleepDebtHours)}j")
            }
            Text(
                text = debtSummary,
                color = p.textMuted,
                fontSize = 11.2.sp
            )
        }

        Spacer(Modifier.height(7.dp))

        if (adv.deepSleepMinutes + adv.remSleepMinutes + adv.lightSleepMinutes > 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(9.dp)
                    .clip(CircleShape)
            ) {
                Box(
                    modifier = Modifier
                        .weight(adv.deepSleepPct.coerceAtLeast(4).toFloat())
                        .fillMaxHeight()
                        .background(p.indigoSport)
                )
                Box(
                    modifier = Modifier
                        .weight(adv.remSleepPct.coerceAtLeast(4).toFloat())
                        .fillMaxHeight()
                        .background(p.emeraldRecovery)
                )
                Box(
                    modifier = Modifier
                        .weight(adv.lightSleepPct.coerceAtLeast(8).toFloat())
                        .fillMaxHeight()
                        .background(p.skySleep.copy(alpha = 0.40f))
                )
            }

            Spacer(Modifier.height(7.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Deep ${adv.deepSleepMinutes}m (${adv.deepSleepPct}%)", color = p.indigoSport, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Text("REM ${adv.remSleepMinutes}m (${adv.remSleepPct}%)", color = p.emeraldRecovery, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Text("Ringan ${adv.lightSleepMinutes}m (${adv.lightSleepPct}%)", color = p.textMuted, fontSize = 11.sp)
            }
        } else {
            Text(
                text = "Data tahapan tidur belum tersedia untuk periode ini.",
                color = p.textMuted,
                fontSize = 11.5.sp
            )
        }
    }
}

@Composable
fun AerobicPmcAndLoadCard(
    adv: AdvancedPhysiologyMetrics,
    acwrUncoupled: Double
) {
    val p = LocalLiquidPalette.current
    val tsbSign = if (adv.tsbForm >= 0) "+" else ""
    val tsbTone = when {
        adv.tsbForm >= 2 -> SemanticTone.RECOVERY
        adv.tsbForm >= -10 -> SemanticTone.SPORT
        else -> SemanticTone.CONTEXT
    }

    GlassCard(padding = PaddingValues(18.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Mesin Aerobik & Beban PMC",
                    color = p.textPrimary,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Keseimbangan kebugaran 42H vs kelelahan 7H",
                    color = p.textMuted,
                    fontSize = 11.5.sp
                )
            }
            UiPill(text = "Form $tsbSign${adv.tsbForm} TSB", tone = tsbTone)
        }

        Spacer(Modifier.height(12.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WhisperBox(modifier = Modifier.weight(1f), padding = PaddingValues(11.dp)) {
                Text("CTL (Fitness)", color = p.textMuted, fontSize = 10.2.sp)
                Text("${adv.ctlFitness42d}", color = p.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text("Basis 42 hari", color = p.indigoSport, fontSize = 10.sp)
            }
            WhisperBox(modifier = Modifier.weight(1f), padding = PaddingValues(11.dp)) {
                Text("ATL (Fatigue)", color = p.textMuted, fontSize = 10.2.sp)
                Text("${adv.atlFatigue7d}", color = p.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text("Beban 7 hari", color = p.amberContext, fontSize = 10.sp)
            }
            WhisperBox(modifier = Modifier.weight(1f), padding = PaddingValues(11.dp)) {
                Text("VO2max & EF", color = p.textMuted, fontSize = 10.2.sp)
                Text(if (adv.estimatedVo2Max > 0) Fmt.dec1(adv.estimatedVo2Max) else "—", color = p.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(if (adv.aerobicEfficiencyFactor > 0) "EF ${Fmt.dec2(adv.aerobicEfficiencyFactor)}" else "Menunggu lari", color = p.emeraldRecovery, fontSize = 10.sp)
            }
        }

        Spacer(Modifier.height(11.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WhisperBox(modifier = Modifier.weight(1.1f), padding = PaddingValues(horizontal = 11.dp, vertical = 8.dp)) {
                Text(
                    text = "ACWR: ${Fmt.dec2(acwrUncoupled)} (Aman 0,80–1,30)",
                    color = p.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            WhisperBox(modifier = Modifier.weight(1f), padding = PaddingValues(horizontal = 11.dp, vertical = 8.dp)) {
                Text(
                    text = "Kerataan ${Fmt.dec2(adv.monotony7d)} · Strain ${adv.weeklyStrainTrimp}",
                    color = p.textMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * 1:1 BioLab Web Parity Heart Rate Matrix (`petaPanasDetakJam`) with both Tap & 2D Drag-Scrubbing!
 */
@Composable
fun WebParityHeartRateMatrixCard(
    matrix: HeartRateHeatmapMatrix,
    onScrubActiveChanged: (Boolean) -> Unit = {}
) {
    val p = LocalLiquidPalette.current
    var selectedRange by remember { mutableStateOf("30hari") }
    var selectedDay by remember { mutableIntStateOf(-1) }
    var selectedHour by remember { mutableIntStateOf(-1) }

    val dayShort = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")
    val dayFull = listOf("Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu", "Minggu")

    val lens = if (selectedRange == "30hari") matrix.lens30Days else (matrix.lensAllHistory ?: matrix.lens30Days)

    GlassCard(padding = PaddingValues(18.dp)) {
        Text(
            text = "Peta Panas Ritme Hari: Detak Jantung per Jam",
            color = p.textPrimary,
            fontSize = 15.2.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = "Ketuk atau geser jari di atas matriks jam (nilai tengah bpm). Kotak abu-abu menandakan jam sedang tidak dipakai.",
            color = p.textMuted,
            fontSize = 11.2.sp,
            lineHeight = 15.5.sp
        )

        if (!matrix.isLiveFromServer || lens == null) {
            Spacer(Modifier.height(12.dp))
            WhisperBox(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Belum ada matriks peta panas detak jantung yang tersinkron. Tekan Sync setelah mengisi BIOLAB_SYNC_TOKEN untuk menampilkan rekaman jam Garmin aslimu.",
                    color = p.textSecondary,
                    fontSize = 11.8.sp,
                    lineHeight = 17.sp
                )
            }
            return@GlassCard
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                UiPill(
                    text = "30 Hari",
                    selected = selectedRange == "30hari",
                    onClick = {
                        selectedRange = "30hari"
                        selectedDay = -1
                        selectedHour = -1
                    }
                )
                UiPill(
                    text = "Seluruh Riwayat",
                    selected = selectedRange == "seluruh",
                    onClick = {
                        selectedRange = "seluruh"
                        selectedDay = -1
                        selectedHour = -1
                    }
                )
            }
            if (lens.totalSamples > 0) {
                Text(
                    text = "${Fmt.intId(lens.totalSamples)} rekaman",
                    color = p.textMuted,
                    fontSize = 10.8.sp
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        Text(
            text = lens.windowLabel,
            color = p.textSecondary,
            fontSize = 11.2.sp,
            fontWeight = FontWeight.Medium
        )
        if (!lens.calmestSummary.isNullOrBlank()) {
            Text(lens.calmestSummary, color = p.textPrimary, fontSize = 11.3.sp)
        }
        if (!lens.mostActiveSummary.isNullOrBlank()) {
            Text(lens.mostActiveSummary, color = p.textPrimary, fontSize = 11.3.sp)
        }

        Spacer(Modifier.height(10.dp))

        Row(modifier = Modifier.fillMaxWidth().padding(start = 30.dp)) {
            listOf("00", "03", "06", "09", "12", "15", "18", "21").forEach { hrLbl ->
                Text(
                    text = hrLbl,
                    color = p.textMuted,
                    fontSize = 9.5.sp,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(Modifier.height(4.dp))

        val thresholds = matrix.scaleThresholdsBpm
        val emptyCellColor = if (p.isDark) Color(0xFF1A2438) else Color(0xFFE6EBF3)

        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(
                modifier = Modifier.width(30.dp).height(146.dp),
                verticalArrangement = Arrangement.SpaceAround
            ) {
                dayShort.forEach { dLbl ->
                    Text(
                        text = dLbl,
                        color = p.textMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(146.dp)
                    .pointerInput(lens) {
                        detectTapGestures { pos ->
                            selectedHour = ((pos.x / size.width) * 24f).toInt().coerceIn(0, 23)
                            selectedDay = ((pos.y / size.height) * 7f).toInt().coerceIn(0, 6)
                        }
                    }
                    .pointerInput(lens) {
                        detectDragGestures(
                            onDragStart = { pos ->
                                onScrubActiveChanged(true)
                                selectedHour = ((pos.x / size.width) * 24f).toInt().coerceIn(0, 23)
                                selectedDay = ((pos.y / size.height) * 7f).toInt().coerceIn(0, 6)
                            },
                            onDragEnd = { onScrubActiveChanged(false) },
                            onDragCancel = { onScrubActiveChanged(false) },
                            onDrag = { change, _ ->
                                change.consume()
                                selectedHour = ((change.position.x / size.width) * 24f).toInt().coerceIn(0, 23)
                                selectedDay = ((change.position.y / size.height) * 7f).toInt().coerceIn(0, 6)
                            }
                        )
                    }
            ) {
                val gap = 2.dp.toPx()
                val cellW = (size.width - gap * 23f) / 24f
                val cellH = (size.height - gap * 6f) / 7f

                for (r in 0 until 7) {
                    val rowVals = lens.medianBpmGrid.getOrNull(r)
                    for (c in 0 until 24) {
                        val bpm = rowVals?.getOrNull(c)
                        val fill = if (bpm == null) {
                            emptyCellColor
                        } else {
                            interpolateBiolabWebHeatmapColor(bpm, thresholds)
                        }
                        val topLeft = Offset(c * (cellW + gap), r * (cellH + gap))
                        val cellSize = Size(cellW.coerceAtLeast(2f), cellH.coerceAtLeast(2f))
                        drawRoundRect(
                            color = fill,
                            topLeft = topLeft,
                            size = cellSize,
                            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                        )
                        if (r == selectedDay && c == selectedHour) {
                            drawRoundRect(
                                color = p.textPrimary,
                                topLeft = topLeft,
                                size = cellSize,
                                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                                style = Stroke(width = 1.8.dp.toPx())
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(9.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendDot(interpolateBiolabWebHeatmapColor(thresholds.getOrElse(0) { 40 }, thresholds), "${thresholds.getOrElse(0) { 40 }} tenang")
            LegendDot(interpolateBiolabWebHeatmapColor(thresholds.getOrElse(1) { 75 }, thresholds), "${thresholds.getOrElse(1) { 75 }} biasa")
            LegendDot(interpolateBiolabWebHeatmapColor(thresholds.getOrElse(2) { 110 }, thresholds), "${thresholds.getOrElse(2) { 110 }}+ tinggi")
            LegendDot(emptyCellColor, "lepas jam")
        }

        Spacer(Modifier.height(8.dp))

        val readoutText = if (selectedDay in 0..6 && selectedHour in 0..23) {
            val hStr = Fmt.twoDigits(selectedHour)
            val bpm = lens.medianBpmGrid.getOrNull(selectedDay)?.getOrNull(selectedHour)
            val samples = lens.sampleCountGrid.getOrNull(selectedDay)?.getOrNull(selectedHour) ?: 0
            if (bpm == null) {
                "${dayFull[selectedDay]} pukul $hStr.00–$hStr.59 · Jam tidak dipakai / belum ada rekaman pada jam ini"
            } else {
                "${dayFull[selectedDay]} pukul $hStr.00–$hStr.59 · Nilai tengah $bpm bpm · ${Fmt.intId(samples)} rekaman"
            }
        } else {
            "Ketuk atau geser jari di kotak jam untuk melihat nilai tengah bpm atau jam tanpa rekaman."
        }

        WhisperBox(modifier = Modifier.fillMaxWidth(), padding = PaddingValues(horizontal = 12.dp, vertical = 9.dp)) {
            Text(
                text = readoutText,
                color = p.textPrimary,
                fontSize = 11.6.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    val p = LocalLiquidPalette.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(RoundedCornerShape(2.5.dp))
                .background(color)
        )
        Text(text = label, color = p.textMuted, fontSize = 10.sp)
    }
}

private fun interpolateBiolabWebHeatmapColor(bpm: Int, thresholds: List<Int>): Color {
    val low = thresholds.getOrElse(0) { 40 }.toFloat()
    val mid = thresholds.getOrElse(1) { 75 }.toFloat()
    val high = thresholds.getOrElse(2) { 110 }.toFloat()

    val cLow = Triple(219f, 234f, 254f)
    val cMid = Triple(37f, 99f, 235f)
    val cHigh = Triple(220f, 38f, 38f)

    val (r, g, b) = if (bpm <= mid) {
        val t = ((bpm - low) / max(1f, mid - low)).coerceIn(0f, 1f)
        Triple(
            cLow.first + (cMid.first - cLow.first) * t,
            cLow.second + (cMid.second - cLow.second) * t,
            cLow.third + (cMid.third - cLow.third) * t
        )
    } else {
        val t = ((bpm - mid) / max(1f, high - mid)).coerceIn(0f, 1f)
        Triple(
            cMid.first + (cHigh.first - cMid.first) * t,
            cMid.second + (cHigh.second - cMid.second) * t,
            cMid.third + (cHigh.third - cMid.third) * t
        )
    }
    return Color(r.roundToInt(), g.roundToInt(), b.roundToInt())
}

/**
 * True 120fps Horizontal Drag-Scrubbing + Tap Trend Chart (`7H | 14H | 28H | Semua`)
 */
@Composable
fun ScrubbableTrendChart120fps(
    title: String,
    unit: String,
    points: List<Pair<String, Double>>,
    baselineLow: Double,
    baselineHigh: Double,
    tone: SemanticTone,
    selectedRangeDays: Int,
    onSelectRangeDays: (Int) -> Unit,
    journalDates: Set<String> = emptySet(),
    onScrubActiveChanged: (Boolean) -> Unit = {}
) {
    val p = LocalLiquidPalette.current
    val accent = p.toneColor(tone)

    GlassCard(padding = PaddingValues(18.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                color = p.textPrimary,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(p.navTrack)
                    .padding(2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                listOf(7 to "7H", 14 to "14H", 28 to "28H", 365 to "Semua").forEach { (d, lbl) ->
                    val sel = selectedRangeDays == d
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (sel) p.navPlate else Color.Transparent)
                            .liquidBounceClick { onSelectRangeDays(d) }
                            .padding(horizontal = 8.5.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = lbl,
                            color = if (sel) p.textPrimary else p.textMuted,
                            fontSize = 10.8.sp,
                            fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Medium
                        )
                    }
                }
            }
        }

        if (points.isEmpty()) {
            Spacer(Modifier.height(12.dp))
            WhisperBox(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Belum ada data $title tersinkron. Hubungkan BIOLAB_SYNC_TOKEN di Setelan untuk menarik riwayat Garmin aslimu.",
                    color = p.textSecondary,
                    fontSize = 11.8.sp,
                    lineHeight = 17.sp
                )
            }
            return@GlassCard
        }

        val safePoints = if (points.size == 1) listOf(points.first(), points.first()) else points
        var selectedIdx by remember(safePoints.size) { mutableIntStateOf(safePoints.lastIndex) }
        val clampedIdx = selectedIdx.coerceIn(0, safePoints.lastIndex)
        val (selDate, selVal) = safePoints[clampedIdx]

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Pita 28H: ${Fmt.dec1Clean(baselineLow)}–${Fmt.dec1Clean(baselineHigh)} $unit (${points.size}h)",
                color = p.textMuted,
                fontSize = 11.2.sp
            )
            UiPill(
                text = "${selDate.takeLast(5)} · ${Fmt.dec1Clean(selVal)} $unit",
                tone = tone
            )
        }

        Spacer(Modifier.height(14.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(156.dp)
                .pointerInput(safePoints) {
                    detectTapGestures { pos ->
                        selectedIdx = ((pos.x / size.width) * (safePoints.size - 1)).roundToInt()
                            .coerceIn(0, safePoints.lastIndex)
                    }
                }
                .pointerInput(safePoints) {
                    detectHorizontalDragGestures(
                        onDragStart = { pos ->
                            onScrubActiveChanged(true)
                            selectedIdx = ((pos.x / size.width) * (safePoints.size - 1)).roundToInt()
                                .coerceIn(0, safePoints.lastIndex)
                        },
                        onDragEnd = { onScrubActiveChanged(false) },
                        onDragCancel = { onScrubActiveChanged(false) },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            selectedIdx = ((change.position.x / size.width) * (safePoints.size - 1)).roundToInt()
                                .coerceIn(0, safePoints.lastIndex)
                        }
                    )
                }
        ) {
            val vals = safePoints.map { it.second }
            val minV = min(vals.minOrNull() ?: 0.0, baselineLow) * 0.94
            val maxV = max(vals.maxOrNull() ?: 1.0, baselineHigh) * 1.05
            val span = max(0.001, maxV - minV)

            fun yOf(v: Double): Float {
                val ratio = ((v - minV) / span).toFloat().coerceIn(0f, 1f)
                return size.height * (1f - (0.10f + ratio * 0.80f))
            }

            fun xOf(i: Int): Float =
                if (safePoints.size <= 1) size.width * 0.5f
                else (i.toFloat() / (safePoints.size - 1).toFloat()) * size.width

            val yHigh = yOf(baselineHigh)
            val yLow = yOf(baselineLow)
            drawRoundRect(
                color = accent.copy(alpha = 0.11f),
                topLeft = Offset(0f, min(yHigh, yLow)),
                size = Size(size.width, max(6f, abs(yLow - yHigh))),
                cornerRadius = CornerRadius(8f, 8f)
            )

            val curvePath = Path()
            val fillPath = Path()
            safePoints.forEachIndexed { i, (_, v) ->
                val x = xOf(i)
                val y = yOf(v)
                if (i == 0) {
                    curvePath.moveTo(x, y)
                    fillPath.moveTo(x, size.height)
                    fillPath.lineTo(x, y)
                } else {
                    val prevX = xOf(i - 1)
                    val prevY = yOf(safePoints[i - 1].second)
                    val midX = (prevX + x) * 0.5f
                    curvePath.cubicTo(midX, prevY, midX, y, x, y)
                    fillPath.cubicTo(midX, prevY, midX, y, x, y)
                }
            }
            fillPath.lineTo(xOf(safePoints.lastIndex), size.height)
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(listOf(accent.copy(alpha = 0.22f), Color.Transparent))
            )
            drawPath(
                path = curvePath,
                color = accent,
                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            safePoints.forEachIndexed { i, (dt, v) ->
                val cx = xOf(i)
                val cy = yOf(v)
                if (journalDates.contains(dt)) {
                    drawCircle(p.amberContext, radius = 3.5.dp.toPx(), center = Offset(cx, size.height - 4.dp.toPx()))
                }
                if (i == clampedIdx) {
                    drawLine(accent.copy(alpha = 0.35f), Offset(cx, 0f), Offset(cx, size.height), strokeWidth = 1.4.dp.toPx())
                    drawCircle(accent, radius = 5.5.dp.toPx(), center = Offset(cx, cy))
                    drawCircle(Color.White, radius = 2.4.dp.toPx(), center = Offset(cx, cy))
                }
            }
        }
    }
}

@Composable
fun SportInsightCard(
    session: SportSessionRecord,
    onOpenFullDetail: (SportSessionRecord) -> Unit
) {
    val p = LocalLiquidPalette.current

    GlassCard(
        modifier = Modifier.liquidBounceClick(pressedScale = 0.985f) { onOpenFullDetail(session) },
        padding = PaddingValues(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(session.badge, color = p.indigoSport, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
            UiPill(text = session.verdictBadge, tone = session.verdictTone)
        }

        Spacer(Modifier.height(6.dp))

        Text(session.title, color = p.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Text(
            text = "${session.date} · ${session.startWib} · ${Fmt.dec0(session.durationMinutes)} mnt · TRIMP ${Fmt.dec0(session.trimp)}",
            color = p.textMuted,
            fontSize = 11.8.sp
        )

        Spacer(Modifier.height(12.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (session.distanceKm != null && session.pacePerKm != null) {
                WhisperBox(modifier = Modifier.weight(1f), padding = PaddingValues(11.dp)) {
                    Text("Jarak & Kecepatan", color = p.textMuted, fontSize = 10.2.sp)
                    Text("${Fmt.dec2(session.distanceKm)} km", color = p.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                    Text(session.pacePerKm, color = p.textSecondary, fontSize = 10.5.sp, maxLines = 1)
                }
            } else {
                WhisperBox(modifier = Modifier.weight(1f), padding = PaddingValues(11.dp)) {
                    Text("Durasi & Kalori", color = p.textMuted, fontSize = 10.2.sp)
                    Text("${Fmt.dec0(session.durationMinutes)} mnt", color = p.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                    Text("${session.caloriesKcal?.let { "$it kkal" } ?: "Tercatat"}", color = p.textSecondary, fontSize = 10.5.sp, maxLines = 1)
                }
            }

            WhisperBox(modifier = Modifier.weight(1f), padding = PaddingValues(11.dp)) {
                Text("Detak Jantung", color = p.textMuted, fontSize = 10.2.sp)
                Text(
                    text = if (session.avgHr > 0) "${session.avgHr} / ${session.maxHr} bpm" else "Tanpa HR",
                    color = p.textPrimary,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (session.hrDrop2Min > 0) "Pulih 2m: -${session.hrDrop2Min} bpm" else "Rata-rata / Maks",
                    color = p.emeraldRecovery,
                    fontSize = 10.5.sp,
                    maxLines = 1
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WhisperBox(modifier = Modifier.weight(1f), padding = PaddingValues(11.dp)) {
                Text("Daya & Dinamika", color = p.textMuted, fontSize = 10.2.sp)
                val pwrText = when {
                    session.avgPowerW != null -> "${session.avgPowerW} W"
                    session.caloriesKcal != null -> "${session.caloriesKcal} kkal"
                    else -> "TRIMP ${Fmt.dec0(session.trimp)}"
                }
                Text(pwrText, color = p.textPrimary, fontSize = 13.8.sp, fontWeight = FontWeight.SemiBold)
                val subDyn = when {
                    session.avgCadenceSpm != null && session.gctMs != null -> "${session.avgCadenceSpm} spm · GCT ${session.gctMs} ms"
                    session.avgCadenceSpm != null && session.category != "tenis" -> "Cadence ${session.avgCadenceSpm} spm"
                    session.elevationGainM != null -> "Elevasi +${session.elevationGainM} m"
                    else -> "Garmin Forerunner 965"
                }
                Text(subDyn, color = p.textSecondary, fontSize = 10.2.sp, maxLines = 1)
            }

            WhisperBox(modifier = Modifier.weight(1f), padding = PaddingValues(11.dp)) {
                Text("Training Effect", color = p.textMuted, fontSize = 10.2.sp)
                val teText = if (session.aerobicTe != null) {
                    "Aer ${Fmt.dec1(session.aerobicTe)} · Ana ${Fmt.dec1(session.anaerobicTe ?: 0.0)}"
                } else {
                    "Beban ${Fmt.dec0(session.trimp)}"
                }
                Text(teText, color = p.textPrimary, fontSize = 13.8.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                val efDec = when {
                    session.srpeRating != null -> "sRPE Tersimpan ${session.srpeRating}/10"
                    session.efficiencyFactor != null -> "EF ${Fmt.dec2(session.efficiencyFactor)}"
                    else -> "Ketuk untuk detail"
                }
                Text(efDec, color = p.indigoSport, fontSize = 10.2.sp, maxLines = 1)
            }
        }

        if (session.zones.sumOf { it.percent } > 0) {
            Spacer(Modifier.height(11.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
            ) {
                session.zones.forEach { z ->
                    if (z.percent > 0) {
                        Box(
                            modifier = Modifier
                                .weight(z.percent.toFloat())
                                .fillMaxHeight()
                                .background(p.toneColor(z.tone))
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun GpsRouteVectorCard(track: List<Pair<Float, Float>>) {
    val p = LocalLiquidPalette.current
    if (track.size < 2) return
    WhisperBox(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Rute GPS Forerunner 965", color = p.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
            Text("Hijau Mulai · Merah Selesai", color = p.textMuted, fontSize = 10.8.sp)
        }
        Spacer(Modifier.height(8.dp))
        Canvas(modifier = Modifier.fillMaxWidth().height(124.dp)) {
            val pad = 12.dp.toPx()
            val w = size.width - pad * 2
            val h = size.height - pad * 2
            val path = Path()
            track.forEachIndexed { idx, (nx, ny) ->
                val px = pad + nx * w
                val py = pad + ny * h
                if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            drawPath(
                path = path,
                color = p.indigoSport,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            val first = track.first()
            val last = track.last()
            drawCircle(p.emeraldRecovery, radius = 4.8.dp.toPx(), center = Offset(pad + first.first * w, pad + first.second * h))
            drawCircle(p.roseAlert, radius = 4.8.dp.toPx(), center = Offset(pad + last.first * w, pad + last.second * h))
        }
    }
}

@Composable
fun ChatVisualBlockCard(block: ChatVisualBlock) {
    val p = LocalLiquidPalette.current
    WhisperBox(modifier = Modifier.fillMaxWidth()) {
        when (block) {
            is ChatVisualBlock.CorrelationBars -> {
                Text(block.title, color = p.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                block.items.forEach { item ->
                    val col = if (item.positive) p.emeraldRecovery else p.roseAlert
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(item.label, color = p.textPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                        Text(item.rValue, color = col, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(3.dp))
                    Box(modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(p.navTrack)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth((item.pct / 100f).coerceIn(0.08f, 1f))
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(col)
                        )
                    }
                    Text(item.note, color = p.textMuted, fontSize = 10.5.sp)
                    Spacer(Modifier.height(6.dp))
                }
            }

            is ChatVisualBlock.ComparisonTable -> {
                if (!block.title.isNullOrBlank()) {
                    Text(block.title, color = p.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(7.dp))
                }
                Row(modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                    block.headers.forEach { h ->
                        Text(h, color = p.textMuted, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1)
                    }
                }
                block.rows.forEach { row ->
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.5.dp)) {
                        row.forEachIndexed { idx, cell ->
                            Text(
                                text = cell,
                                color = if (idx == 0) p.textPrimary else p.textSecondary,
                                fontSize = 11.sp,
                                fontWeight = if (idx == 0) FontWeight.Medium else FontWeight.Normal,
                                modifier = Modifier.weight(1f),
                                maxLines = 2
                            )
                        }
                    }
                }
            }

            is ChatVisualBlock.KpiGrid -> {
                val pairs = block.items.chunked(2)
                pairs.forEachIndexed { rIdx, rowItems ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowItems.forEach { kpi ->
                            Column(modifier = Modifier.weight(1f)) {
                                Text(kpi.label, color = p.textMuted, fontSize = 10.sp)
                                Text(kpi.value, color = p.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                                if (!kpi.sub.isNullOrBlank()) {
                                    Text(kpi.sub, color = p.textSecondary, fontSize = 10.sp)
                                }
                            }
                        }
                        if (rowItems.size == 1) Spacer(Modifier.weight(1f))
                    }
                    if (rIdx < pairs.lastIndex) Spacer(Modifier.height(8.dp))
                }
            }

            is ChatVisualBlock.TrendSeries -> {
                Text(block.title, color = p.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    block.points.takeLast(7).forEach { (lbl, v) ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(Fmt.dec0(v), color = p.indigoSport, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            Text(lbl.takeLast(5), color = p.textMuted, fontSize = 9.5.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FormattedAiMessageText(
    rawText: String,
    fontSize: TextUnit = 14.2.sp,
    lineHeight: TextUnit = 21.sp,
    modifier: Modifier = Modifier
) {
    val p = LocalLiquidPalette.current
    val (cleaned, _) = AiTextCleaner.stripLoggerAndArtifacts(rawText)
    if (cleaned.isBlank()) {
        Text(
            text = "Menyusun jawaban...",
            color = p.textMuted,
            fontSize = fontSize,
            lineHeight = lineHeight,
            modifier = modifier
        )
        return
    }

    val blocks = cleaned.lines().map { it.trimEnd() }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        blocks.forEach { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) return@forEach
            val isHeading = trimmed.startsWith("#")
            val noHeading = trimmed.removePrefix("### ").removePrefix("## ").removePrefix("# ").trim()
            val numMatch = Regex("""^(\d+)\.\s+(.*)$""").find(noHeading)
            val bulletMatch = Regex("""^[-•*]\s+(.*)$""").find(noHeading)

            when {
                isHeading -> {
                    Text(
                        text = parseInlineBoldAnnotated(noHeading, p.indigoSport),
                        color = p.indigoSport,
                        fontSize = fontSize * 1.06f,
                        fontWeight = FontWeight.Bold,
                        lineHeight = lineHeight,
                        modifier = Modifier.fillMaxWidth().padding(top = 3.dp)
                    )
                }
                numMatch != null -> {
                    val num = numMatch.groupValues[1]
                    val body = numMatch.groupValues[2]
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "$num.",
                            color = p.indigoSport,
                            fontSize = fontSize,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = lineHeight
                        )
                        Text(
                            text = parseInlineBoldAnnotated(body, p.textPrimary),
                            color = p.textPrimary,
                            fontSize = fontSize,
                            lineHeight = lineHeight,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                bulletMatch != null -> {
                    val body = bulletMatch.groupValues[1]
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "•",
                            color = p.indigoSport,
                            fontSize = fontSize,
                            fontWeight = FontWeight.Bold,
                            lineHeight = lineHeight
                        )
                        Text(
                            text = parseInlineBoldAnnotated(body, p.textPrimary),
                            color = p.textPrimary,
                            fontSize = fontSize,
                            lineHeight = lineHeight,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                else -> {
                    Text(
                        text = parseInlineBoldAnnotated(noHeading, p.textPrimary),
                        color = p.textPrimary,
                        fontSize = fontSize,
                        lineHeight = lineHeight,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

private fun parseInlineBoldAnnotated(line: String, baseColor: Color) = buildAnnotatedString {
    var cursor = 0
    val regex = Regex("""\*\*(.+?)\*\*""")
    for (m in regex.findAll(line)) {
        if (m.range.first > cursor) {
            append(line.substring(cursor, m.range.first).replace("**", ""))
        }
        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = baseColor)) {
            append(m.groupValues[1])
        }
        cursor = m.range.last + 1
    }
    if (cursor < line.length) {
        append(line.substring(cursor).replace("**", ""))
    }
}
