package id.gayuh.biolab.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.gayuh.biolab.data.LiveWeatherTelemetry
import id.gayuh.biolab.data.SemanticTone
import id.gayuh.biolab.data.WeatherCondition
import id.gayuh.biolab.ui.theme.GlassCard
import id.gayuh.biolab.ui.theme.LocalLiquidPalette
import id.gayuh.biolab.ui.theme.UiPill
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 120fps Android System Animated Weather & Micro-Atmosphere Card (`Purwokerto · Banyumas`):
 * - Zero-recomposition `withFrameNanos` VSYNC loop read strictly inside `Canvas` DrawScope!
 * - Renders 4 distinct fluid multi-layer atmospheric animations:
 *   1. CERAH_BERAWAN: Golden solar corona, rotating caustic sunbeams, parallax drifting volumetric clouds
 *   2. PANAS_TERIK: Intense amber solar flare + rising tropical heat-shimmer sine waves
 *   3. HUJAN_TROPIS: Deep slate-cyan clouds + 26 angled 120fps falling rain streaks + surface splash ripples
 *   4. MALAM_SEJUK: Twinkling starfield + crescent pearl moon + drifting nocturnal mist
 * - Displays live FP-03 Cardiac Drift HR compensation (`-3 bpm`), Heat Index, Humidity %, Wind, & PM2.5.
 */
@Composable
fun AnimatedWeatherSystemCard(
    weather: LiveWeatherTelemetry,
    onSelectPreviewCondition: (WeatherCondition) -> Unit,
    onRefreshLiveWeather: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalLiquidPalette.current
    var animTime by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        var t0 = 0L
        while (isActive) {
            withFrameNanos { nanos ->
                if (t0 == 0L) t0 = nanos
                animTime = (nanos - t0) / 1_000_000_000f
            }
        }
    }

    val tone = when (weather.condition) {
        WeatherCondition.PANAS_TERIK -> SemanticTone.CONTEXT
        WeatherCondition.HUJAN_TROPIS -> SemanticTone.SLEEP
        WeatherCondition.MALAM_SEJUK -> SemanticTone.SPORT
        WeatherCondition.CERAH_BERAWAN -> SemanticTone.RECOVERY
    }

    GlassCard(
        modifier = modifier,
        accentTone = tone,
        padding = PaddingValues(14.dp)
    ) {
        // 120fps Animated Atmospheric Scene Banner
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(116.dp)
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, p.borderSubtle, RoundedCornerShape(16.dp))
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val t = animTime
                val w = size.width
                val h = size.height

                // Sky backdrop per weather condition
                val skyColors = if (p.isCircadianNight) {
                    listOf(Color(0xFF1F0806), Color(0xFF3A110B))
                } else when (weather.condition) {
                    WeatherCondition.CERAH_BERAWAN -> listOf(Color(0xFF0A2342), Color(0xFF0F3D5E), Color(0xFF134E4A))
                    WeatherCondition.PANAS_TERIK -> listOf(Color(0xFF2B1206), Color(0xFF5C260C), Color(0xFF1E293B))
                    WeatherCondition.HUJAN_TROPIS -> listOf(Color(0xFF091526), Color(0xFF132A46), Color(0xFF0F293A))
                    WeatherCondition.MALAM_SEJUK -> listOf(Color(0xFF050814), Color(0xFF111936), Color(0xFF0C1F2E))
                }
                drawRect(brush = Brush.linearGradient(skyColors, start = Offset.Zero, end = Offset(w, h)))

                when (weather.condition) {
                    WeatherCondition.CERAH_BERAWAN -> {
                        val sunCenter = Offset(w * 0.82f, h * 0.30f)
                        val sunPulse = 1f + 0.06f * sin(t * 1.8f)
                        // Rotating golden caustic rays
                        for (i in 0 until 8) {
                            val ang = t * 0.25f + i * (PI.toFloat() / 4f)
                            drawLine(
                                color = Color(0x33FDE68A),
                                start = sunCenter,
                                end = Offset(
                                    sunCenter.x + cos(ang) * h * 0.62f,
                                    sunCenter.y + sin(ang) * h * 0.62f
                                ),
                                strokeWidth = 3f,
                                cap = StrokeCap.Round
                            )
                        }
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(Color(0xFFFFFBEB), Color(0xFFFBBF24), Color(0x00F59E0B)),
                                center = sunCenter,
                                radius = 38f * sunPulse
                            ),
                            radius = 38f * sunPulse,
                            center = sunCenter
                        )
                        // Parallax drifting volumetric clouds
                        drawVolumetricCloud(w, h, baseX = ((t * 18f) % (w + 120f)) - 60f, y = h * 0.44f, scale = 1.0f, alpha = 0.26f)
                        drawVolumetricCloud(w, h, baseX = ((t * 11f + w * 0.52f) % (w + 140f)) - 70f, y = h * 0.62f, scale = 0.82f, alpha = 0.20f)
                    }

                    WeatherCondition.PANAS_TERIK -> {
                        val sunCenter = Offset(w * 0.80f, h * 0.28f)
                        val corona = 1f + 0.09f * sin(t * 2.6f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(Color(0xFFFFFFFF), Color(0xFFFB923C), Color(0x44EA580C), Color.Transparent),
                                center = sunCenter,
                                radius = 56f * corona
                            ),
                            radius = 56f * corona,
                            center = sunCenter
                        )
                        // Rising tropical heat-shimmer waves (FP-03 cardiac drift visualizer)
                        for (row in 0..2) {
                            val yBase = h * (0.52f + row * 0.16f)
                            val heatPath = Path().apply {
                                moveTo(0f, yBase)
                                var x = 0f
                                while (x <= w) {
                                    val y = yBase + sin(x * 0.035f + t * 3.8f + row * 1.3f) * 5.5f
                                    lineTo(x, y)
                                    x += 12f
                                }
                            }
                            drawPath(
                                path = heatPath,
                                color = Color(0x40FDBA74),
                                style = Stroke(width = 2f, cap = StrokeCap.Round)
                            )
                        }
                    }

                    WeatherCondition.HUJAN_TROPIS -> {
                        drawVolumetricCloud(w, h, baseX = w * 0.72f + sin(t * 0.7f) * 14f, y = h * 0.26f, scale = 1.15f, alpha = 0.30f)
                        drawVolumetricCloud(w, h, baseX = w * 0.34f + cos(t * 0.5f) * 12f, y = h * 0.22f, scale = 0.95f, alpha = 0.24f)
                        // 26 falling 120fps angled raindrop streaks + surface splash ripples
                        for (i in 0 until 26) {
                            val seed = i * 37.7f
                            val speed = 175f + (i % 5) * 28f
                            val progress = ((t * speed + seed * 9f) % (h + 36f))
                            val rx = ((seed * 19f + w * 0.1f) % w) - progress * 0.18f
                            val ry = progress - 18f
                            val xWrapped = if (rx < 0f) rx + w else rx
                            drawLine(
                                color = Color(0x887DD3FC),
                                start = Offset(xWrapped, ry),
                                end = Offset(xWrapped - 4.5f, ry + 15f),
                                strokeWidth = 1.8f,
                                cap = StrokeCap.Round
                            )
                            if (progress > h - 6f && i % 3 == 0) {
                                val rippleR = (progress - (h - 6f)) * 1.4f
                                drawCircle(
                                    color = Color(0x4438BDF8),
                                    radius = rippleR.coerceIn(1f, 12f),
                                    center = Offset(xWrapped, h - 6f),
                                    style = Stroke(width = 1.1f)
                                )
                            }
                        }
                    }

                    WeatherCondition.MALAM_SEJUK -> {
                        // Twinkling nocturnal stars
                        for (i in 0 until 18) {
                            val sx = ((i * 53 + 19) % 97) / 97f * w
                            val sy = ((i * 29 + 11) % 67) / 67f * (h * 0.72f)
                            val twinkle = 0.35f + 0.65f * (0.5f + 0.5f * sin(t * 2.4f + i * 1.7f))
                            drawCircle(
                                color = Color.White.copy(alpha = twinkle * 0.8f),
                                radius = if (i % 4 == 0) 2.2f else 1.4f,
                                center = Offset(sx, sy)
                            )
                        }
                        // Crescent Moon Pearl
                        val moonC = Offset(w * 0.82f, h * 0.32f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(Color(0x55A5B4FC), Color.Transparent),
                                center = moonC,
                                radius = 36f
                            ),
                            radius = 36f,
                            center = moonC
                        )
                        drawCircle(color = Color(0xFFE0E7FF), radius = 15f, center = moonC)
                        drawCircle(color = skyColors[1], radius = 13f, center = Offset(moonC.x + 6f, moonC.y - 4f))
                    }
                }
            }

            // Foreground Weather Telemetry Overlay inside the Animated Scene
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = weather.locationName.uppercase(),
                        color = Color(0xCCBAE6FD),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        maxLines = 1
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = "${"%.1f".format(weather.tempC).replace('.', ',')}°C",
                            color = Color.White,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = weather.conditionLabel,
                            color = Color(0xFFE2E8F0),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(bottom = 4.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Terasa ${"%.1f".format(weather.feelsLikeHeatIndexC).replace('.', ',')}°C · RH ${weather.humidityPct}% · Angin ${"%.1f".format(weather.windKmh).replace('.', ',')} km/j · PM2.5 ${weather.pm25UgM3}",
                        color = Color(0xFFCBD5E1),
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0x55000000))
                            .border(1.dp, Color(0x5538BDF8), RoundedCornerShape(12.dp))
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "HR Drift ${weather.hrDriftCorrectionBpm} bpm",
                            color = Color(0xFF7DD3FC),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // FP-03 Physiological Heat & Humidity Note + Interactive 120fps Condition Switcher
        Text(
            text = weather.efWeatherAdjustedNote,
            color = p.textSecondary,
            fontSize = 12.sp,
            lineHeight = 17.sp
        )

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UiPill(
                text = "Sync Live",
                tone = SemanticTone.RECOVERY,
                onClick = onRefreshLiveWeather
            )
            UiPill(
                text = "Cerah",
                tone = SemanticTone.RECOVERY,
                selected = weather.condition == WeatherCondition.CERAH_BERAWAN,
                onClick = { onSelectPreviewCondition(WeatherCondition.CERAH_BERAWAN) }
            )
            UiPill(
                text = "Terik",
                tone = SemanticTone.CONTEXT,
                selected = weather.condition == WeatherCondition.PANAS_TERIK,
                onClick = { onSelectPreviewCondition(WeatherCondition.PANAS_TERIK) }
            )
            UiPill(
                text = "Hujan",
                tone = SemanticTone.SLEEP,
                selected = weather.condition == WeatherCondition.HUJAN_TROPIS,
                onClick = { onSelectPreviewCondition(WeatherCondition.HUJAN_TROPIS) }
            )
            UiPill(
                text = "Malam",
                tone = SemanticTone.SPORT,
                selected = weather.condition == WeatherCondition.MALAM_SEJUK,
                onClick = { onSelectPreviewCondition(WeatherCondition.MALAM_SEJUK) }
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawVolumetricCloud(
    canvasW: Float,
    canvasH: Float,
    baseX: Float,
    y: Float,
    scale: Float,
    alpha: Float
) {
    val col = Color.White.copy(alpha = alpha)
    drawCircle(col, radius = 22f * scale, center = Offset(baseX, y))
    drawCircle(col, radius = 28f * scale, center = Offset(baseX + 20f * scale, y - 6f * scale))
    drawCircle(col, radius = 20f * scale, center = Offset(baseX + 42f * scale, y + 2f * scale))
}
