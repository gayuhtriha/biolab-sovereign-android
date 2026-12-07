package id.gayuh.biolab.ui.shader

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 120Hz Native AGSL `RuntimeShader` (Android 13+ / API 33+ POCO F6 Snapdragon 8s Gen 3 GPU):
 * - 100% Solid, Continuous, Translucent Volumetric Liquid Pearl (ZERO black fill, ZERO hollow ring, ZERO rectangular edge clip!)
 * - C2-smooth Gaussian metaball dome merging central pearl + interactive spring-damper finger droplet + 2 orbiting trailing droplets
 * - 0.1 Hz Vagal Coherence breathing wave + live Voice/TTS amplitude modulation
 * - Zero-recomposition draw loop (`timeSec` read strictly inside draw phase!)
 */
private const val LIQUID_PEARL_AGSL = """
    uniform float2 uResolution;
    uniform float uTime;
    uniform float2 uPointer;
    uniform float uVoiceAmp;
    uniform float uCircadian;
    uniform float uLightTheme;

    float gaussianMetaball(float2 p, float2 center, float radius) {
        float2 d = (p - center) / radius;
        return exp(-dot(d, d) * 2.15);
    }

    half4 main(float2 fragCoord) {
        float minDim = min(uResolution.x, uResolution.y);
        float2 uv = (fragCoord - 0.5 * uResolution) / (0.5 * minDim);

        // 0.1 Hz vagal coherence breathing (10-second smooth cycle) + voice pulse
        float breath = 1.0 + 0.042 * sin(uTime * 0.6283185) + 0.075 * uVoiceAmp * sin(uTime * 9.5);
        float mainR = 0.58 * breath;

        // Orbiting satellite micro-droplets + spring-damper pointer droplet
        float2 sat1 = float2(cos(uTime * 0.85) * 0.34, sin(uTime * 0.72) * 0.28);
        float2 sat2 = float2(cos(-uTime * 0.64 + 2.1) * 0.31, sin(-uTime * 0.91 + 1.4) * 0.30);

        float field = gaussianMetaball(uv, float2(0.0, 0.0), mainR)
                    + 0.34 * gaussianMetaball(uv, uPointer * 0.56, 0.26 + 0.08 * uVoiceAmp)
                    + 0.20 * gaussianMetaball(uv, sat1, 0.22)
                    + 0.18 * gaussianMetaball(uv, sat2, 0.20);

        // Soft outer radial fade so edges NEVER clip against container bounds
        float edgeMask = smoothstep(0.16, 0.38, field);
        if (edgeMask <= 0.002) {
            return half4(0.0, 0.0, 0.0, 0.0);
        }

        // Pseudo-3D dome normal from field gradient
        float eps = 0.015;
        float fx = gaussianMetaball(uv + float2(eps, 0.0), float2(0.0, 0.0), mainR)
                 + 0.34 * gaussianMetaball(uv + float2(eps, 0.0), uPointer * 0.56, 0.26) - field;
        float fy = gaussianMetaball(uv + float2(0.0, eps), float2(0.0, 0.0), mainR)
                 + 0.34 * gaussianMetaball(uv + float2(0.0, eps), uPointer * 0.56, 0.26) - field;
        float3 normal = normalize(float3(-fx * 15.0, -fy * 15.0, 1.0));

        float3 lightDir = normalize(float3(-0.42, -0.52, 0.74));
        float3 viewDir = float3(0.0, 0.0, 1.0);
        float diff = clamp(dot(normal, lightDir), 0.0, 1.0);
        float fresnel = pow(1.0 - clamp(dot(normal, viewDir), 0.0, 1.0), 2.3);
        float spec = pow(clamp(dot(reflect(-lightDir, normal), viewDir), 0.0, 1.0), 26.0);

        // Subsurface iridescent Liquid Pearl palette (NEVER black inside!)
        float3 coreCol;
        float3 midCol;
        float3 rimCol;
        if (uCircadian > 0.5) {
            coreCol = float3(1.00, 0.80, 0.56);
            midCol  = float3(0.96, 0.42, 0.12);
            rimCol  = float3(0.82, 0.18, 0.14);
        } else if (uLightTheme > 0.5) {
            coreCol = float3(0.96, 0.99, 1.00);
            midCol  = float3(0.24, 0.68, 0.96);
            rimCol  = float3(0.10, 0.74, 0.58);
        } else {
            coreCol = float3(0.90, 0.97, 1.00);
            midCol  = float3(0.20, 0.62, 0.96);
            rimCol  = float3(0.08, 0.74, 0.56);
        }

        float swirl = 0.5 + 0.5 * sin(uv.x * 3.4 - uv.y * 2.8 + uTime * 1.15);
        float3 baseCol = mix(midCol, coreCol, clamp(diff * 0.78 + 0.24, 0.0, 1.0));
        baseCol = mix(baseCol, rimCol, clamp(fresnel * 0.72 + swirl * 0.18, 0.0, 1.0));
        baseCol += float3(1.0, 1.0, 1.0) * (spec * 0.72);

        // Soft outer luminous halo + solid inner pearl body
        float bodyAlpha = smoothstep(0.16, 0.50, field) * 0.95;
        return half4(half3(clamp(baseCol, 0.0, 1.0)), half(bodyAlpha));
    }
"""

@Composable
fun LiquidPearlHeroOrb(
    orbSize: Dp = 228.dp,
    voiceAmplitude: Float = 0f,
    isCircadianNight: Boolean = false,
    isLightTheme: Boolean = false,
    onFiveTapSupernovaVault: () -> Unit = {},
    centerOverlay: @Composable () -> Unit = {}
) {
    var timeSec by remember { mutableFloatStateOf(0f) }
    var targetPtrX by remember { mutableFloatStateOf(0f) }
    var targetPtrY by remember { mutableFloatStateOf(0f) }
    var curPtrX by remember { mutableFloatStateOf(0f) }
    var curPtrY by remember { mutableFloatStateOf(0f) }

    var tapStreak by remember { mutableIntStateOf(0) }
    var lastTapMs by remember { mutableLongStateOf(0L) }

    // 120fps Hardware VSYNC Frame Clock (updates float states read ONLY in DrawScope -> 0 recompositions!)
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

                // Smooth spring-damper interpolation for finger-dragged liquid droplet
                val stiffness = 14f
                curPtrX += (targetPtrX - curPtrX) * (stiffness * dt).coerceAtMost(1f)
                curPtrY += (targetPtrY - curPtrY) * (stiffness * dt).coerceAtMost(1f)
            }
        }
    }

    Box(
        modifier = Modifier
            .size(orbSize)
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { pos ->
                        val nx = ((pos.x / size.width) * 2f - 1f).coerceIn(-1f, 1f)
                        val ny = ((pos.y / size.height) * 2f - 1f).coerceIn(-1f, 1f)
                        targetPtrX = nx * 0.65f
                        targetPtrY = ny * 0.65f

                        val now = System.currentTimeMillis()
                        tapStreak = if (now - lastTapMs < 650L) tapStreak + 1 else 1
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
                    onDragEnd = {
                        targetPtrX = 0f
                        targetPtrY = 0f
                    },
                    onDragCancel = {
                        targetPtrX = 0f
                        targetPtrY = 0f
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        targetPtrX = ((change.position.x / size.width) * 2f - 1f).coerceIn(-1f, 1f)
                        targetPtrY = ((change.position.y / size.height) * 2f - 1f).coerceIn(-1f, 1f)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            AgslLiquidPearlCanvas(
                timeProvider = { timeSec },
                pointerXProvider = { curPtrX },
                pointerYProvider = { curPtrY },
                voiceAmpProvider = { voiceAmplitude },
                isCircadianNight = isCircadianNight,
                isLightTheme = isLightTheme
            )
        } else {
            FallbackVolumetricPearlCanvas(
                timeProvider = { timeSec },
                voiceAmpProvider = { voiceAmplitude },
                isCircadianNight = isCircadianNight
            )
        }
        centerOverlay()
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun AgslLiquidPearlCanvas(
    timeProvider: () -> Float,
    pointerXProvider: () -> Float,
    pointerYProvider: () -> Float,
    voiceAmpProvider: () -> Float,
    isCircadianNight: Boolean,
    isLightTheme: Boolean
) {
    val runtimeShader = remember { RuntimeShader(LIQUID_PEARL_AGSL) }
    val shaderBrush = remember(runtimeShader) { ShaderBrush(runtimeShader) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawWithCache {
                onDrawBehind {
                    runtimeShader.setFloatUniform("uResolution", size.width, size.height)
                    runtimeShader.setFloatUniform("uTime", timeProvider())
                    runtimeShader.setFloatUniform("uPointer", pointerXProvider(), pointerYProvider())
                    runtimeShader.setFloatUniform("uVoiceAmp", voiceAmpProvider())
                    runtimeShader.setFloatUniform("uCircadian", if (isCircadianNight) 1f else 0f)
                    runtimeShader.setFloatUniform("uLightTheme", if (isLightTheme) 1f else 0f)
                    drawRect(brush = shaderBrush)
                }
            }
    )
}

@Composable
private fun FallbackVolumetricPearlCanvas(
    timeProvider: () -> Float,
    voiceAmpProvider: () -> Float,
    isCircadianNight: Boolean
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val t = timeProvider()
        val amp = voiceAmpProvider()
        val breath = 1f + 0.04f * sin(t * (2f * PI.toFloat() * 0.1f)) + 0.07f * amp
        val r = size.minDimension * 0.36f * breath
        val c = Offset(size.width * 0.5f, size.height * 0.5f)

        val colors = if (isCircadianNight) {
            listOf(Color(0xFFFFE4C4), Color(0xFFF97316), Color(0xFFDC2626), Color.Transparent)
        } else {
            listOf(Color(0xFFFFFFFF), Color(0xFF38BDF8), Color(0xFF2563EB), Color(0xFF10B981))
        }

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(colors[1].copy(alpha = 0.26f), Color.Transparent),
                center = c,
                radius = r * 1.38f
            ),
            radius = r * 1.38f,
            center = c
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = colors,
                center = Offset(c.x - r * 0.28f, c.y - r * 0.30f),
                radius = r * 1.45f
            ),
            radius = r,
            center = c
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.25f),
            radius = r * 1.08f,
            center = c,
            style = Stroke(width = 1.5f)
        )
    }
}

/**
 * 100% Solid Volumetric Mini Liquid Pearl Orb for the Persistent Bottom 3-Cortex Bar & Voice Trigger.
 * NEVER a hollow black ring — continuous solid luminous radial pearl at 120fps!
 */
@Composable
fun MiniSolidPearlOrb(
    size: Dp = 38.dp,
    isActiveListeningOrSpeaking: Boolean = false,
    isCircadianNight: Boolean = false,
    modifier: Modifier = Modifier
) {
    var phase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isActiveListeningOrSpeaking) {
        var start = 0L
        while (isActive) {
            withFrameNanos { nanos ->
                if (start == 0L) start = nanos
                phase = (nanos - start) / 1_000_000_000f
            }
        }
    }

    Canvas(modifier = modifier.size(size)) {
        val speed = if (isActiveListeningOrSpeaking) 4.6f else 1.1f
        val pulse = 1f + (if (isActiveListeningOrSpeaking) 0.09f else 0.035f) * sin(phase * speed)
        val r = (this.size.minDimension * 0.44f) * pulse
        val c = Offset(this.size.width * 0.5f, this.size.height * 0.5f)

        val coreColors = if (isCircadianNight) {
            listOf(Color(0xFFFFF7ED), Color(0xFFFB923C), Color(0xFFEA580C), Color(0xFFB91C1C))
        } else {
            listOf(Color(0xFFFFFFFF), Color(0xFF7DD3FC), Color(0xFF2563EB), Color(0xFF10B981))
        }

        // Soft outer luminous halo
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(coreColors[1].copy(alpha = 0.36f), Color.Transparent),
                center = c,
                radius = this.size.minDimension * 0.52f
            ),
            radius = this.size.minDimension * 0.52f,
            center = c
        )

        // Solid translucent volumetric liquid pearl sphere
        drawCircle(
            brush = Brush.radialGradient(
                colors = coreColors,
                center = Offset(
                    c.x - r * 0.28f + cos(phase * 1.4f) * r * 0.08f,
                    c.y - r * 0.28f + sin(phase * 1.2f) * r * 0.08f
                ),
                radius = r * 1.48f
            ),
            radius = r,
            center = c
        )

        // Specular top-left highlight droplet
        drawCircle(
            color = Color.White.copy(alpha = 0.78f),
            radius = r * 0.22f,
            center = Offset(c.x - r * 0.32f, c.y - r * 0.32f)
        )
    }
}
