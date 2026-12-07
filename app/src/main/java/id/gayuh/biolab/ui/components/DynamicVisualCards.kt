package id.gayuh.biolab.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.gayuh.biolab.data.ChatVisualBlock
import id.gayuh.biolab.data.SemanticTone
import id.gayuh.biolab.data.SportSessionRecord
import id.gayuh.biolab.data.StepsAndAmbientSummary
import id.gayuh.biolab.ui.theme.GlassCard
import id.gayuh.biolab.ui.theme.LocalLiquidPalette
import id.gayuh.biolab.ui.theme.UiPill
import id.gayuh.biolab.ui.theme.liquidBounceClick
import id.gayuh.biolab.ui.theme.toneColor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Core Biometric Card with Explicit 28-Day Personal Baseline Band & Spring-Animated Marker Dot.
 */
@Composable
fun BaselinePositionTile(
    title: String,
    valueText: String,
    badgeText: String,
    baselineLabel: String,
    markerFraction: Float, // 0f..1f where 0.25..0.75 is personal 28H corridor
    tone: SemanticTone,
    modifier: Modifier = Modifier
) {
    val p = LocalLiquidPalette.current
    val accent = p.toneColor(tone)
    val animMarker by animateFloatAsState(
        targetValue = markerFraction.coerceIn(0.05f, 0.95f),
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow),
        label = "baselineMarker"
    )

    GlassCard(
        modifier = modifier,
        padding = PaddingValues(13.dp),
        cornerRadius = 20.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                color = p.textMuted,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(4.dp))
            UiPill(text = badgeText, tone = tone)
        }

        Spacer(Modifier.height(6.dp))

        Text(
            text = valueText,
            color = p.textPrimary,
            fontSize = 23.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )

        Spacer(Modifier.height(8.dp))

        // Explicit 28-Day Personal Baseline Corridor Bar + Today's Relative Marker Dot
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
        ) {
            val w = size.width
            val h = size.height
            val trackH = 5.dp.toPx()
            val yTop = (h - trackH) * 0.5f

            // Full range track
            drawRoundRect(
                color = p.borderSubtle,
                topLeft = Offset(0f, yTop),
                size = Size(w, trackH),
                cornerRadius = CornerRadius(trackH, trackH)
            )
            // Highlighted 28H personal baseline band (24%..76%)
            drawRoundRect(
                color = accent.copy(alpha = 0.34f),
                topLeft = Offset(w * 0.24f, yTop),
                size = Size(w * 0.52f, trackH),
                cornerRadius = CornerRadius(trackH, trackH)
            )
            // Glowing marker dot
            val dotX = w * animMarker
            drawCircle(
                color = accent.copy(alpha = 0.32f),
                radius = 7.dp.toPx(),
                center = Offset(dotX, h * 0.5f)
            )
            drawCircle(
                color = accent,
                radius = 4.2.dp.toPx(),
                center = Offset(dotX, h * 0.5f)
            )
            drawCircle(
                color = Color.White,
                radius = 1.6.dp.toPx(),
                center = Offset(dotX, h * 0.5f)
            )
        }

        Spacer(Modifier.height(4.dp))

        Text(
            text = baselineLabel,
            color = p.textMuted,
            fontSize = 10.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Web Dashboard Parity: 120fps Animated Radial Step Ring + Distance/Calories/Intensity + Ambient Strain v2 Strip.
 */
@Composable
fun StepsAndAmbientRingCard(
    summary: StepsAndAmbientSummary,
    onJumpToTrends: () -> Unit
) {
    val p = LocalLiquidPalette.current
    val pct = (summary.stepsToday.toFloat() / max(1, summary.stepGoal).toFloat()).coerceIn(0f, 1f)
    val animSweep by animateFloatAsState(
        targetValue = pct * 360f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessLow),
        label = "stepsArcSweep"
    )

    GlassCard(padding = PaddingValues(15.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Langkah & Beban Harian",
                color = p.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            UiPill(
                text = "Malam ${summary.nightCompleteness} · Siang ${summary.dayCompletenessPct}%",
                tone = SemanticTone.SLEEP
            )
        }

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(96.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val sw = 9.dp.toPx()
                    val pad = sw * 0.6f
                    val arcSize = Size(size.width - pad * 2, size.height - pad * 2)
                    drawArc(
                        color = p.borderSubtle,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(pad, pad),
                        size = arcSize,
                        style = Stroke(width = sw, cap = StrokeCap.Round)
                    )
                    drawArc(
                        brush = Brush.sweepGradient(
                            listOf(p.skySleep, p.emeraldRecovery, p.indigoSport, p.skySleep)
                        ),
                        startAngle = -90f,
                        sweepAngle = animSweep,
                        useCenter = false,
                        topLeft = Offset(pad, pad),
                        size = arcSize,
                        style = Stroke(width = sw, cap = StrokeCap.Round)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "%,d".format(summary.stepsToday).replace(',', '.'),
                        color = p.textPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "langkah",
                        color = p.textMuted,
                        fontSize = 10.sp
                    )
                }
            }

            Spacer(Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Target %,d langkah (${(pct * 100).roundToInt()}%)".format(summary.stepGoal).replace(',', '.'),
                    color = p.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${"%.2f".format(summary.distanceKm).replace('.', ',')} km · ${summary.caloriesTotal} kkal total (${summary.caloriesActive} aktif) · ${summary.floorsAscended} lantai",
                    color = p.textSecondary,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp
                )
                Text(
                    text = "Intensitas: ${summary.moderateMinutes} mnt sedang + ${summary.vigorousMinutes} mnt kuat",
                    color = p.textMuted,
                    fontSize = 11.5.sp
                )
            }
        }

        Spacer(Modifier.height(11.dp))

        // Ambient Strain v2 (`Beban di Luar Olahraga` button from Web Dashboard)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(p.bgSecondary.copy(alpha = 0.72f))
                .border(1.dp, p.borderSubtle, RoundedCornerShape(14.dp))
                .liquidBounceClick(onClick = onJumpToTrends)
                .padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Beban di Luar Olahraga · Skor ${"%.1f".format(summary.ambientStrainScore).replace('.', ',')}",
                    color = p.textPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${summary.ambientStatusLabel} · Ketuk untuk rincian tren",
                    color = p.textMuted,
                    fontSize = 11.sp
                )
            }
            UiPill(text = "Ambient v2", tone = SemanticTone.RECOVERY)
        }
    }
}

/**
 * Web `KartuPetaPanasDetak` Parity: Interactive Touch-Scrubbable 24-Hour Heart Rate Rhythm Heatmap.
 */
@Composable
fun HeartRateHeatmap24h(
    hourlyBpm: List<Int> = listOf(
        52, 51, 50, 49, 50, 53, 134, 82, 68, 66, 65, 67,
        71, 69, 66, 65, 70, 76, 72, 67, 63, 59, 55, 53
    )
) {
    val p = LocalLiquidPalette.current
    var selectedHour by remember { mutableIntStateOf(6) }
    val safeHr = hourlyBpm.getOrElse(selectedHour) { 64 }

    GlassCard(padding = PaddingValues(15.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Peta Panas Ritme Detak 24 Jam",
                    color = p.textPrimary,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Geser jari di balok jam untuk melihat ritme otonom harian",
                    color = p.textMuted,
                    fontSize = 11.sp
                )
            }
            UiPill(
                text = "%02d:00 · %d bpm".format(selectedHour, safeHr),
                tone = when {
                    safeHr <= 56 -> SemanticTone.RECOVERY
                    safeHr <= 78 -> SemanticTone.SLEEP
                    safeHr <= 115 -> SemanticTone.CONTEXT
                    else -> SemanticTone.SPORT
                }
            )
        }

        Spacer(Modifier.height(12.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .pointerInput(hourlyBpm) {
                    detectTapGestures { pos ->
                        val idx = ((pos.x / size.width) * hourlyBpm.size).toInt()
                            .coerceIn(0, hourlyBpm.lastIndex)
                        selectedHour = idx
                    }
                }
                .pointerInput(hourlyBpm) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        val idx = ((change.position.x / size.width) * hourlyBpm.size).toInt()
                            .coerceIn(0, hourlyBpm.lastIndex)
                        selectedHour = idx
                    }
                }
        ) {
            val count = hourlyBpm.size
            val gap = 3.dp.toPx()
            val barW = (size.width - gap * (count - 1)) / count
            hourlyBpm.forEachIndexed { i, bpm ->
                val norm = ((bpm - 45f) / 115f).coerceIn(0.14f, 1f)
                val bh = size.height * norm
                val col = when {
                    bpm <= 56 -> p.emeraldRecovery
                    bpm <= 76 -> p.skySleep
                    bpm <= 110 -> p.amberContext
                    else -> p.indigoSport
                }
                val isSel = i == selectedHour
                drawRoundRect(
                    color = col.copy(alpha = if (isSel) 1f else 0.62f),
                    topLeft = Offset(i * (barW + gap), size.height - bh),
                    size = Size(barW, bh),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )
                if (isSel) {
                    drawCircle(
                        color = Color.White,
                        radius = 3.dp.toPx(),
                        center = Offset(i * (barW + gap) + barW * 0.5f, (size.height - bh - 5.dp.toPx()).coerceAtLeast(3f))
                    )
                }
            }
        }

        Spacer(Modifier.height(5.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("00:00 Tidur", color = p.textMuted, fontSize = 10.sp)
            Text("06:00 Lari Pagi", color = p.textMuted, fontSize = 10.sp)
            Text("12:00 Fokus", color = p.textMuted, fontSize = 10.sp)
            Text("18:00 Sore", color = p.textMuted, fontSize = 10.sp)
            Text("23:00", color = p.textMuted, fontSize = 10.sp)
        }
    }
}

/**
 * 120fps Touch-Scrubbable Bezier Trend Chart with Shaded 28-Day Personal Baseline Corridor.
 */
@Composable
fun ScrubbableTrendChart120fps(
    title: String,
    unit: String,
    points: List<Pair<String, Double>>,
    baselineLow: Double,
    baselineHigh: Double,
    tone: SemanticTone,
    journalDates: Set<String> = emptySet()
) {
    val p = LocalLiquidPalette.current
    val accent = p.toneColor(tone)
    val safePoints = if (points.size >= 2) points else listOf("06 Des" to 63.0, "07 Des" to 64.0)
    var selectedIdx by remember(safePoints.size) { mutableIntStateOf(safePoints.lastIndex) }
    val clampedIdx = selectedIdx.coerceIn(0, safePoints.lastIndex)
    val (selDate, selVal) = safePoints[clampedIdx]

    GlassCard(padding = PaddingValues(15.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = p.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Pita Baseline 28H: ${"%.1f".format(baselineLow).replace(".0", "")}–${"%.1f".format(baselineHigh).replace(".0", "")} $unit",
                    color = p.textMuted,
                    fontSize = 11.sp
                )
            }
            UiPill(
                text = "${selDate.takeLast(5)} · ${"%.1f".format(selVal).replace(".0", "").replace('.', ',')} $unit",
                tone = tone
            )
        }

        Spacer(Modifier.height(12.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .pointerInput(safePoints) {
                    detectTapGestures { pos ->
                        selectedIdx = ((pos.x / size.width) * (safePoints.size - 1)).roundToInt()
                            .coerceIn(0, safePoints.lastIndex)
                    }
                }
                .pointerInput(safePoints) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        selectedIdx = ((change.position.x / size.width) * (safePoints.size - 1)).roundToInt()
                            .coerceIn(0, safePoints.lastIndex)
                    }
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

            fun xOf(i: Int): Float {
                return if (safePoints.size <= 1) size.width * 0.5f
                else (i.toFloat() / (safePoints.size - 1).toFloat()) * size.width
            }

            // Shaded 28-Day Personal Baseline Corridor
            val yHigh = yOf(baselineHigh)
            val yLow = yOf(baselineLow)
            drawRoundRect(
                color = accent.copy(alpha = 0.14f),
                topLeft = Offset(0f, min(yHigh, yLow)),
                size = Size(size.width, max(6f, kotlin.math.abs(yLow - yHigh))),
                cornerRadius = CornerRadius(8f, 8f)
            )
            drawLine(
                color = accent.copy(alpha = 0.36f),
                start = Offset(0f, yHigh),
                end = Offset(size.width, yHigh),
                strokeWidth = 1.2f
            )
            drawLine(
                color = accent.copy(alpha = 0.36f),
                start = Offset(0f, yLow),
                end = Offset(size.width, yLow),
                strokeWidth = 1.2f
            )

            // Smooth Cubic Bezier Curve + Gradient Fill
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
                brush = Brush.verticalGradient(
                    listOf(accent.copy(alpha = 0.30f), Color.Transparent)
                )
            )
            drawPath(
                path = curvePath,
                color = accent,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            // Journal pins + Scrubbed point crosshair
            safePoints.forEachIndexed { i, (dt, v) ->
                val cx = xOf(i)
                val cy = yOf(v)
                if (journalDates.contains(dt)) {
                    drawCircle(
                        color = p.amberContext,
                        radius = 4.5.dp.toPx(),
                        center = Offset(cx, size.height - 5.dp.toPx())
                    )
                }
                if (i == clampedIdx) {
                    drawLine(
                        color = accent.copy(alpha = 0.45f),
                        start = Offset(cx, 0f),
                        end = Offset(cx, size.height),
                        strokeWidth = 1.4.dp.toPx()
                    )
                    drawCircle(color = accent.copy(alpha = 0.30f), radius = 9.dp.toPx(), center = Offset(cx, cy))
                    drawCircle(color = accent, radius = 5.dp.toPx(), center = Offset(cx, cy))
                    drawCircle(color = Color.White, radius = 2.2.dp.toPx(), center = Offset(cx, cy))
                }
            }
        }
    }
}

/**
 * Insight-First Adaptive Sport Session Card (Strict Step 0.7: Tennis/Racket NEVER renders fake distance/pace).
 */
@Composable
fun SportInsightCard(
    session: SportSessionRecord,
    onOpenFullDetail: (SportSessionRecord) -> Unit
) {
    val p = LocalLiquidPalette.current

    GlassCard(
        modifier = Modifier.liquidBounceClick(pressedScale = 0.98f) { onOpenFullDetail(session) },
        accentTone = session.verdictTone,
        padding = PaddingValues(15.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            UiPill(text = session.badge, tone = SemanticTone.SPORT)
            UiPill(text = session.verdictBadge, tone = session.verdictTone)
        }

        Spacer(Modifier.height(8.dp))

        Text(
            text = session.title,
            color = p.textPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "${session.date} · ${session.startWib} · ${"%.0f".format(session.durationMinutes)} mnt · TRIMP ${"%.0f".format(session.trimp)}",
            color = p.textMuted,
            fontSize = 11.5.sp
        )

        Spacer(Modifier.height(10.dp))

        // Adaptive Metrics Strip (Run shows Distance/Pace/EF/GCT; Tennis shows HR/Peak/HRR/sRPE only!)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (session.distanceKm != null && session.pacePerKm != null) {
                MiniStatBox(
                    label = "Jarak & Pace",
                    value = "${"%.2f".format(session.distanceKm).replace('.', ',')} km",
                    sub = "${session.pacePerKm} (Base ${session.baselinePacePerKm ?: "—"})",
                    modifier = Modifier.weight(1f)
                )
            } else {
                MiniStatBox(
                    label = "Durasi Aktif",
                    value = "${"%.0f".format(session.durationMinutes)} mnt",
                    sub = "Olahraga Raket · sRPE ${session.srpeRating ?: 6}/10",
                    modifier = Modifier.weight(1f)
                )
            }

            MiniStatBox(
                label = "Detak & Pulih 2m",
                value = "${session.avgHr} / ${session.maxHr} bpm",
                sub = "HRR 2 mnt: -${session.hrDrop2Min} bpm",
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(10.dp))

        // HR Zone 1-5 Proportional Distribution Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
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
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            session.zones.forEach { z ->
                Text(
                    text = "${z.label} ${z.percent}%",
                    color = p.textMuted,
                    fontSize = 10.sp
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Text(
            text = session.insightExecution,
            color = p.textSecondary,
            fontSize = 12.sp,
            lineHeight = 17.sp
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Saran berikutnya: ${session.nextRecommendation}",
            color = p.toneColor(session.verdictTone),
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            lineHeight = 16.sp
        )
    }
}

@Composable
private fun MiniStatBox(
    label: String,
    value: String,
    sub: String,
    modifier: Modifier = Modifier
) {
    val p = LocalLiquidPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(13.dp))
            .background(p.bgSecondary.copy(alpha = 0.72f))
            .border(1.dp, p.borderSubtle, RoundedCornerShape(13.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(label, color = p.textMuted, fontSize = 10.sp, maxLines = 1)
        Text(value, color = p.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(sub, color = p.textSecondary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * GPS Vector Route Map (Web `RouteMap` parity inside Activity Detail Sheet).
 */
@Composable
fun GpsRouteVectorCard(track: List<Pair<Float, Float>>) {
    val p = LocalLiquidPalette.current
    if (track.size < 2) return
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(p.bgSecondary.copy(alpha = 0.8f))
            .border(1.dp, p.borderSubtle, RoundedCornerShape(16.dp))
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Jejak Rute GPS Forerunner 965", color = p.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
            Text("Hijau Mulai · Merah Selesai", color = p.textMuted, fontSize = 10.5.sp)
        }
        Spacer(Modifier.height(8.dp))
        Canvas(modifier = Modifier.fillMaxWidth().height(120.dp)) {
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
                brush = Brush.horizontalGradient(listOf(p.emeraldRecovery, p.skySleep, p.indigoSport)),
                style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            val first = track.first()
            val last = track.last()
            drawCircle(p.emeraldRecovery, radius = 5.dp.toPx(), center = Offset(pad + first.first * w, pad + first.second * h))
            drawCircle(p.roseAlert, radius = 5.dp.toPx(), center = Offset(pad + last.first * w, pad + last.second * h))
        }
    }
}

/**
 * Dynamic Visual Block Renderer inside 3-Cortex Direct Conversational Card.
 */
@Composable
fun ChatVisualBlockCard(block: ChatVisualBlock) {
    val p = LocalLiquidPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(15.dp))
            .background(p.bgSecondary.copy(alpha = 0.78f))
            .border(1.dp, p.borderHighlight.copy(alpha = 0.35f), RoundedCornerShape(15.dp))
            .padding(12.dp)
    ) {
        when (block) {
            is ChatVisualBlock.CorrelationBars -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(block.title, color = p.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    UiPill(text = block.sampleLabel, tone = SemanticTone.SLEEP)
                }
                Spacer(Modifier.height(8.dp))
                block.items.forEach { item ->
                    val col = if (item.positive) p.emeraldRecovery else p.roseAlert
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(item.label, color = p.textPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        Text(item.rValue, color = col, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(p.borderSubtle)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth((item.pct / 100f).coerceIn(0.08f, 1f))
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(col)
                        )
                    }
                    Text(item.note, color = p.textMuted, fontSize = 10.5.sp)
                    Spacer(Modifier.height(7.dp))
                }
            }

            is ChatVisualBlock.ComparisonTable -> {
                if (!block.title.isNullOrBlank()) {
                    Text(block.title, color = p.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                }
                Row(modifier = Modifier.fillMaxWidth().padding(bottom = 5.dp)) {
                    block.headers.forEach { h ->
                        Text(
                            text = h,
                            color = p.textMuted,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                block.rows.forEach { row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        row.forEachIndexed { idx, cell ->
                            Text(
                                text = cell,
                                color = if (idx == 0) p.textPrimary else p.textSecondary,
                                fontSize = 11.sp,
                                fontWeight = if (idx == 0) FontWeight.SemiBold else FontWeight.Normal,
                                modifier = Modifier.weight(1f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            is ChatVisualBlock.KpiGrid -> {
                val pairs = block.items.chunked(2)
                pairs.forEachIndexed { rIdx, rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEach { kpi ->
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(p.surfaceGlass)
                                    .border(1.dp, p.toneColor(kpi.tone).copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                    .padding(9.dp)
                            ) {
                                Text(kpi.label, color = p.textMuted, fontSize = 10.sp, maxLines = 1)
                                Text(kpi.value, color = p.toneColor(kpi.tone), fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                if (!kpi.sub.isNullOrBlank()) {
                                    Text(kpi.sub, color = p.textSecondary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                        if (rowItems.size == 1) Spacer(Modifier.weight(1f))
                    }
                    if (rIdx < pairs.lastIndex) Spacer(Modifier.height(8.dp))
                }
            }

            is ChatVisualBlock.TrendSeries -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(block.title, color = p.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    if (!block.deltaBadge.isNullOrBlank()) {
                        UiPill(text = block.deltaBadge, tone = SemanticTone.RECOVERY)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    block.points.takeLast(7).forEach { (lbl, v) ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${"%.0f".format(v)}", color = p.skySleep, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text(lbl.takeLast(5), color = p.textMuted, fontSize = 9.5.sp)
                        }
                    }
                }
            }
        }
    }
}
