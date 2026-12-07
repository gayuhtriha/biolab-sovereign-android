package id.gayuh.biolab.ui.shader

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.isActive
import kotlin.math.sin

/**
 * 120Hz Native AGSL 3D Morphing Liquid Sculpture Shader (v1.4.0 Organic Elliptical Falloff):
 * - Eliminates the flat horizontal bottom cutoff seen on tall portrait screens!
 * - Organic radial-elliptical mist boundary melting seamlessly into `#EEF1F6` (Light) or `#060911` (Dark).
 */
private const val VIDEO_COBALT_CORAL_SCULPTURE_AGSL = """
    uniform float2 uResolution;
    uniform float uTime;
    uniform float uAudioAmp;
    uniform float2 uTouch;
    uniform float uTouchStrength;
    uniform float uCircadian;

    float gauss(float2 p, float2 c, float r) {
        float2 d = (p - c) / r;
        return exp(-dot(d, d));
    }

    float fluidSculpture(float2 p, float t) {
        float amp = 1.0 + uAudioAmp * 0.38;
        float2 warp1 = float2(
            sin(p.y * 3.5 + t * 0.95) * 0.085 + cos(p.x * 2.7 - t * 0.70) * 0.050,
            cos(p.x * 3.2 - t * 0.85) * 0.080 + sin(p.y * 2.9 + t * 0.65) * 0.050
        ) * amp;
        float2 q = p + warp1;
        float2 warp2 = float2(
            sin(q.y * 5.8 - t * 1.35) * 0.032,
            cos(q.x * 5.4 + t * 1.25) * 0.032
        ) * amp;
        float2 w = q + warp2;

        float h = 0.0;
        h += gauss(w, float2(-0.18 + sin(t * 0.55) * 0.05, -0.24 + cos(t * 0.48) * 0.04), 0.33) * 0.90;
        h += gauss(w, float2( 0.04 + cos(t * 0.62) * 0.07, -0.04 + sin(t * 0.58) * 0.06), 0.32) * 0.96;
        h += gauss(w, float2(-0.12 + cos(t * 0.74) * 0.06,  0.09 + sin(t * 0.66) * 0.05), 0.25) * 0.70;
        h += gauss(w, float2( 0.16 + sin(t * 0.68) * 0.05,  0.03 + cos(t * 0.72) * 0.05), 0.24) * 0.64;

        if (uTouchStrength > 0.01) {
            h += gauss(w, uTouch, 0.20) * (0.62 * uTouchStrength);
        }

        float ridge = sin(w.x * 8.4 - w.y * 6.6 + t * 1.55) * 0.052;
        return h + ridge * smoothstep(0.20, 0.66, h);
    }

    half4 main(float2 fragCoord) {
        float minDim = min(uResolution.x, uResolution.y);
        float2 p = float2(
            (fragCoord.x - 0.5 * uResolution.x) / minDim,
            (fragCoord.y - 0.36 * uResolution.y) / minDim
        );

        float t = uTime * 0.85;
        float h = fluidSculpture(p, t);

        // Smooth elliptical radial envelope so the bottom curves naturally instead of cutting flat!
        float2 radVec = float2(p.x * 0.78, max(0.0, p.y) * 1.38);
        float radialEnvelope = 1.0 - smoothstep(0.32, 0.56, length(radVec));
        float alpha = smoothstep(0.22, 0.48, h) * radialEnvelope;
        if (alpha <= 0.002) {
            return half4(0.0, 0.0, 0.0, 0.0);
        }

        float eps = 0.006;
        float hx = fluidSculpture(p + float2(eps, 0.0), t) - fluidSculpture(p - float2(eps, 0.0), t);
        float hy = fluidSculpture(p + float2(0.0, eps), t) - fluidSculpture(p - float2(0.0, eps), t);
        float3 norm = normalize(float3(-hx * 9.5, -hy * 9.5, 1.0));

        float3 viewDir = float3(0.0, 0.0, 1.0);
        float3 keyLight = normalize(float3(-0.45, -0.58, 0.68));
        float3 rimLight = normalize(float3(0.58, 0.35, 0.73));

        float diff = clamp(dot(norm, keyLight), 0.0, 1.0);
        float rimDiff = clamp(dot(norm, rimLight), 0.0, 1.0);
        float specSharp = pow(clamp(dot(reflect(-keyLight, norm), viewDir), 0.0, 1.0), 34.0);
        float specBroad = pow(clamp(dot(reflect(-keyLight, norm), viewDir), 0.0, 1.0), 7.0);
        float fresnel = pow(1.0 - clamp(dot(norm, viewDir), 0.0, 1.0), 2.1);

        float3 deepValley = uCircadian > 0.5 ? float3(0.28, 0.05, 0.06) : float3(0.02, 0.07, 0.32);
        float3 royalCobalt = uCircadian > 0.5 ? float3(0.86, 0.24, 0.12) : float3(0.05, 0.29, 0.98);
        float3 liquidSky = uCircadian > 0.5 ? float3(1.00, 0.68, 0.36) : float3(0.42, 0.74, 1.00);
        float3 warmCoral = uCircadian > 0.5 ? float3(1.00, 0.55, 0.15) : float3(1.00, 0.35, 0.14);

        float3 col = mix(deepValley, royalCobalt, smoothstep(0.08, 0.82, diff * 0.85 + 0.20));
        col = mix(col, liquidSky, specBroad * 0.52 + fresnel * 0.28);

        float2 coralPos = float2(0.11 + sin(t * 0.72) * 0.06, 0.04 + cos(t * 0.64) * 0.05);
        float coralGlow = gauss(p, coralPos, 0.19) * smoothstep(0.24, 0.58, h);
        col = mix(col, warmCoral, clamp(coralGlow * 0.88 + rimDiff * coralGlow * 0.35, 0.0, 0.90));

        col = mix(float3(0.76, 0.86, 1.00), col, smoothstep(0.0, 0.68, alpha));
        col += float3(0.98, 0.99, 1.00) * (specSharp * 0.92);

        float finalA = clamp(alpha * 0.97, 0.0, 0.98);
        return half4(half3(clamp(col, 0.0, 1.0) * finalA), half(finalA));
    }
"""

@Composable
fun LiquidPearlHeroOrb(
    stageHeight: Dp = 248.dp,
    voiceAmplitude: Float = 0f,
    isCircadianNight: Boolean = false,
    onFiveTapSupernovaVault: () -> Unit = {}
) {
    var timeSec by remember { mutableFloatStateOf(0f) }
    var targetX by remember { mutableFloatStateOf(0f) }
    var targetY by remember { mutableFloatStateOf(0f) }
    var touchX by remember { mutableFloatStateOf(0f) }
    var touchY by remember { mutableFloatStateOf(0f) }
    var touchStrengthTarget by remember { mutableFloatStateOf(0f) }
    var touchStrength by remember { mutableFloatStateOf(0f) }

    var tapStreak by remember { mutableIntStateOf(0) }
    var lastTapMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(Unit) {
        var startNanos = 0L
        var prevSec = 0f
        while (isActive) {
            withFrameNanos { nanos ->
                if (startNanos == 0L) startNanos = nanos
                val t = (nanos - startNanos) / 1_000_000_000f
                val dt = (t - prevSec).coerceIn(0.001f, 0.05f)
                prevSec = t
                timeSec = t

                val k = (12f * dt).coerceAtMost(1f)
                touchX += (targetX - touchX) * k
                touchY += (targetY - touchY) * k
                touchStrength += (touchStrengthTarget - touchStrength) * (8f * dt).coerceAtMost(1f)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(stageHeight)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = { pos ->
                        val minD = minOf(size.width, size.height).toFloat().coerceAtLeast(1f)
                        targetX = ((pos.x - size.width * 0.5f) / minD).coerceIn(-0.42f, 0.42f)
                        targetY = ((pos.y - size.height * 0.36f) / minD).coerceIn(-0.36f, 0.36f)
                        touchStrengthTarget = 1f
                        tryAwaitRelease()
                        touchStrengthTarget = 0f
                    },
                    onTap = {
                        val now = System.currentTimeMillis()
                        tapStreak = if (now - lastTapMs < 700L) tapStreak + 1 else 1
                        lastTapMs = now
                        if (tapStreak >= 5) {
                            tapStreak = 0
                            onFiveTapSupernovaVault()
                        }
                    }
                )
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = { touchStrengthTarget = 0f },
                    onDragCancel = { touchStrengthTarget = 0f },
                    onDrag = { change, _ ->
                        change.consume()
                        val minD = minOf(size.width, size.height).toFloat().coerceAtLeast(1f)
                        targetX = ((change.position.x - size.width * 0.5f) / minD).coerceIn(-0.42f, 0.42f)
                        targetY = ((change.position.y - size.height * 0.36f) / minD).coerceIn(-0.36f, 0.36f)
                        touchStrengthTarget = 1f
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            AgslVideoSculptureCanvas(
                timeProvider = { timeSec },
                touchProvider = { Offset(touchX, touchY) },
                touchStrengthProvider = { touchStrength },
                voiceAmpProvider = { voiceAmplitude },
                isCircadianNight = isCircadianNight
            )
        } else {
            FallbackCobaltCoralCanvas(
                timeProvider = { timeSec },
                isCircadianNight = isCircadianNight
            )
        }
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun AgslVideoSculptureCanvas(
    timeProvider: () -> Float,
    touchProvider: () -> Offset,
    touchStrengthProvider: () -> Float,
    voiceAmpProvider: () -> Float,
    isCircadianNight: Boolean
) {
    val runtimeShader = remember { RuntimeShader(VIDEO_COBALT_CORAL_SCULPTURE_AGSL) }
    val shaderBrush = remember(runtimeShader) { ShaderBrush(runtimeShader) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawWithCache {
                onDrawBehind {
                    val tch = touchProvider()
                    runtimeShader.setFloatUniform("uResolution", size.width, size.height)
                    runtimeShader.setFloatUniform("uTime", timeProvider())
                    runtimeShader.setFloatUniform("uAudioAmp", voiceAmpProvider())
                    runtimeShader.setFloatUniform("uTouch", tch.x, tch.y)
                    runtimeShader.setFloatUniform("uTouchStrength", touchStrengthProvider())
                    runtimeShader.setFloatUniform("uCircadian", if (isCircadianNight) 1f else 0f)
                    drawRect(brush = shaderBrush)
                }
            }
    )
}

@Composable
private fun FallbackCobaltCoralCanvas(
    timeProvider: () -> Float,
    isCircadianNight: Boolean
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val t = timeProvider()
        val r = size.minDimension * 0.44f
        val c = Offset(size.width * 0.48f + sin(t * 0.6f) * 16f, size.height * 0.38f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = if (isCircadianNight) {
                    listOf(Color(0xFFFB923C), Color(0xFFDC2626), Color.Transparent)
                } else {
                    listOf(Color(0xFF4DA6FF), Color(0xFF0D47FF), Color.Transparent)
                },
                center = c,
                radius = r * 1.12f
            ),
            radius = r * 1.12f,
            center = c
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xCCFF5722), Color.Transparent),
                center = Offset(c.x + r * 0.25f, c.y + r * 0.16f),
                radius = r * 0.52f
            ),
            radius = r * 0.52f,
            center = Offset(c.x + r * 0.25f, c.y + r * 0.16f)
        )
    }
}

@Composable
fun MinimalWaveformVoiceButton(
    isActive: Boolean,
    bgColor: Color,
    barColor: Color = Color.White,
    size: Dp = 40.dp,
    modifier: Modifier = Modifier
) {
    var phase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isActive) {
        var t0 = 0L
        while (isActive) {
            withFrameNanos { nanos ->
                if (t0 == 0L) t0 = nanos
                phase = (nanos - t0) / 1_000_000_000f
            }
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bgColor),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.48f)) {
            val w = this.size.width
            val h = this.size.height
            val baseHeights = floatArrayOf(0.32f, 0.68f, 0.96f, 0.62f, 0.34f)
            val stepX = w / 4f
            for (i in 0..4) {
                val animFactor = if (isActive) {
                    0.55f + 0.45f * sin(phase * 8.5f + i * 1.1f)
                } else 1f
                val bh = (h * baseHeights[i] * animFactor).coerceIn(h * 0.22f, h)
                val x = i * stepX
                drawLine(
                    color = barColor,
                    start = Offset(x, (h - bh) * 0.5f),
                    end = Offset(x, (h + bh) * 0.5f),
                    strokeWidth = 2.1.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
    }
}
