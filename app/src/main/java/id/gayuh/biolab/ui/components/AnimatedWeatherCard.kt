package id.gayuh.biolab.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.gayuh.biolab.data.Fmt
import id.gayuh.biolab.data.LiveWeatherTelemetry
import id.gayuh.biolab.data.WeatherCondition
import id.gayuh.biolab.ui.theme.GlassCard
import id.gayuh.biolab.ui.theme.liquidBounceClick
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 100% Live Open-Meteo Purwokerto Weather & Sport Thermoregulation Impact Card:
 * - Zero fake demo tap-cycling! Tapping refreshes real live telemetry from Open-Meteo (-7.4244, 109.2302).
 * - Directly translates live Heat Index, RH%, Wind, & Precipitation into Running Z2 Pace adjustment (+sec/km),
 *   Cardiac Drift HR ceiling compensation (-bpm), and Tennis/Running Hydration target (ml/hour).
 */
@Composable
fun AnimatedWeatherSystemCard(
    weather: LiveWeatherTelemetry,
    onRefreshLiveWeather: () -> Unit,
    modifier: Modifier = Modifier
) {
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

    GlassCard(
        modifier = modifier,
        cornerRadius = 24.dp,
        padding = PaddingValues(0.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val t = animTime
                val w = size.width
                val h = size.height

                val skyColors = when (weather.condition) {
                    WeatherCondition.CERAH_BERAWAN -> listOf(Color(0xFF1D4ED8), Color(0xFF2563EB), Color(0xFF3B82F6))
                    WeatherCondition.PANAS_TERIK -> listOf(Color(0xFF1E3A8A), Color(0xFF2563EB), Color(0xFFD97706))
                    WeatherCondition.HUJAN_TROPIS -> listOf(Color(0xFF0F172A), Color(0xFF1E293B), Color(0xFF334155))
                    WeatherCondition.MALAM_SEJUK -> listOf(Color(0xFF070D1F), Color(0xFF111C38), Color(0xFF1E293B))
                }
                drawRect(brush = Brush.horizontalGradient(skyColors))

                when (weather.condition) {
                    WeatherCondition.CERAH_BERAWAN -> {
                        val sunC = Offset(w * 0.88f, h * 0.24f)
                        val pulse = 1f + 0.05f * sin(t * 1.6f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(Color(0xBBFEF08A), Color(0x33FDE047), Color.Transparent),
                                center = sunC,
                                radius = 44f * pulse
                            ),
                            radius = 44f * pulse,
                            center = sunC
                        )
                        drawSoftCloud(baseX = ((t * 12f) % (w + 120f)) - 60f, y = h * 0.36f, scale = 0.9f, alpha = 0.16f)
                    }

                    WeatherCondition.PANAS_TERIK -> {
                        val sunC = Offset(w * 0.87f, h * 0.25f)
                        for (i in 0 until 6) {
                            val ang = t * 0.22f + i * (PI.toFloat() / 3f)
                            drawLine(
                                color = Color(0x33FEF3C7),
                                start = sunC,
                                end = Offset(sunC.x + cos(ang) * 48f, sunC.y + sin(ang) * 48f),
                                strokeWidth = 2.2f,
                                cap = StrokeCap.Round
                            )
                        }
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(Color(0xFFFFFBEB), Color(0x99FBBF24), Color.Transparent),
                                center = sunC,
                                radius = 44f
                            ),
                            radius = 44f,
                            center = sunC
                        )
                    }

                    WeatherCondition.HUJAN_TROPIS -> {
                        drawSoftCloud(baseX = w * 0.80f + sin(t * 0.6f) * 8f, y = h * 0.20f, scale = 1.0f, alpha = 0.18f)
                        for (i in 0 until 18) {
                            val seed = i * 41.3f
                            val speed = 150f + (i % 4) * 24f
                            val prog = ((t * speed + seed * 7f) % (h + 24f))
                            val rx = ((seed * 17f) % w) - prog * 0.15f
                            val xWrap = if (rx < 0f) rx + w else rx
                            drawLine(
                                color = Color(0x66BAE6FD),
                                start = Offset(xWrap, prog - 10f),
                                end = Offset(xWrap - 3f, prog + 10f),
                                strokeWidth = 1.5f,
                                cap = StrokeCap.Round
                            )
                        }
                    }

                    WeatherCondition.MALAM_SEJUK -> {
                        for (i in 0 until 12) {
                            val sx = ((i * 59 + 17) % 97) / 97f * w
                            val sy = ((i * 31 + 13) % 67) / 67f * (h * 0.55f)
                            val tw = 0.35f + 0.65f * (0.5f + 0.5f * sin(t * 2.2f + i * 1.5f))
                            drawCircle(Color.White.copy(alpha = tw * 0.7f), radius = 1.4f, center = Offset(sx, sy))
                        }
                        val moon = Offset(w * 0.88f, h * 0.24f)
                        drawCircle(Color(0xFFE0E7FF), radius = 11f, center = moon)
                        drawCircle(Color(0xFF111C38), radius = 9.5f, center = Offset(moon.x + 4f, moon.y - 2.5f))
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 17.dp, vertical = 15.dp)
            ) {
                // Top Row: Location + Live Verified Badge + Refresh
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (weather.isLiveApiVerified) Color(0xFF34D399) else Color(0xFFFBBF24))
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "${weather.locationName} · ${weather.conditionLabel}",
                            color = Color.White.copy(alpha = 0.92f),
                            fontSize = 11.8.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0x29FFFFFF))
                            .liquidBounceClick(onClick = onRefreshLiveWeather)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (weather.isLiveApiVerified) "LIVE ${weather.updatedAtWib} ↻" else "Muat Live ↻",
                            color = Color.White,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))

                // Middle Row: Temperature + Heat Index + Humidity + Wind + UV
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = "${Fmt.dec1(weather.tempC)}°C",
                            color = Color.White,
                            fontSize = 27.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Terasa ${Fmt.dec1(weather.feelsLikeHeatIndexC)}° · RH ${weather.humidityPct}% · Angin ${Fmt.dec1(weather.windKmh)} km/j",
                            color = Color.White.copy(alpha = 0.86f),
                            fontSize = 11.2.sp,
                            modifier = Modifier.padding(bottom = 4.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                // 3 Direct Exercise Physiology Impact Chips (Pace, HR Ceiling, Hydration)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    WeatherImpactChip(
                        label = "Pace Lari Z2",
                        value = "+${weather.paceAdjustmentSecPerKm} dtk/km",
                        modifier = Modifier.weight(1f)
                    )
                    WeatherImpactChip(
                        label = "Koreksi Plafon HR",
                        value = "${weather.hrDriftCorrectionBpm} bpm",
                        modifier = Modifier.weight(1f)
                    )
                    WeatherImpactChip(
                        label = "Hidrasi Sesi",
                        value = "${weather.hydrationMlPerHour} ml/j",
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(8.dp))

                // Direct Actionable Guidance for Today's Run / Outdoor Tennis
                Text(
                    text = weather.sportImpactHeadline,
                    color = Color.White.copy(alpha = 0.90f),
                    fontSize = 11.2.sp,
                    lineHeight = 16.sp
                )
            }
        }
    }
}

@Composable
private fun WeatherImpactChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x26FFFFFF))
            .padding(horizontal = 9.dp, vertical = 6.dp)
    ) {
        Text(label, color = Color.White.copy(alpha = 0.75f), fontSize = 9.8.sp, maxLines = 1)
        Text(value, color = Color.White, fontSize = 12.2.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSoftCloud(
    baseX: Float,
    y: Float,
    scale: Float,
    alpha: Float
) {
    val col = Color.White.copy(alpha = alpha)
    drawCircle(col, radius = 20f * scale, center = Offset(baseX, y))
    drawCircle(col, radius = 25f * scale, center = Offset(baseX + 18f * scale, y - 5f * scale))
    drawCircle(col, radius = 18f * scale, center = Offset(baseX + 38f * scale, y + 2f * scale))
}
