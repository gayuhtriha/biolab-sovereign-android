package id.gayuh.biolab.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Minimalist Apple-Health-Style Coral Heart Emblem for Gayuh Health (1:1 parity with APK Installer & Launcher Icon)
 * + Clean Technical Micro-Glyphs.
 */
@Composable
fun LiquidBrandEmblem(size: Dp = 26.dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        // Pure crisp white-pearl Apple Health squircle tile + subtle border
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFF8FAFC))),
            topLeft = Offset.Zero,
            size = Size(w, h),
            cornerRadius = CornerRadius(w * 0.24f, w * 0.24f)
        )
        drawRoundRect(
            color = Color(0x3394A3B8),
            topLeft = Offset.Zero,
            size = Size(w, h),
            cornerRadius = CornerRadius(w * 0.24f, w * 0.24f),
            style = Stroke(width = w * 0.035f)
        )

        // Exact Apple Health plump heart in upper-right quadrant (matching ic_launcher & installer PNGs 1:1)
        val cx = w * 0.585f
        val cy = h * 0.415f
        val s = w * 0.222f

        val heart = Path().apply {
            moveTo(cx, cy - 0.46f * s)
            cubicTo(cx + 0.16f * s, cy - 0.88f * s, cx + 1.00f * s, cy - 0.84f * s, cx + 1.00f * s, cy - 0.24f * s)
            cubicTo(cx + 1.00f * s, cy + 0.26f * s, cx + 0.24f * s, cy + 0.68f * s, cx, cy + 0.88f * s)
            cubicTo(cx - 0.24f * s, cy + 0.68f * s, cx - 1.00f * s, cy + 0.26f * s, cx - 1.00f * s, cy - 0.24f * s)
            cubicTo(cx - 1.00f * s, cy - 0.84f * s, cx - 0.16f * s, cy - 0.88f * s, cx, cy - 0.46f * s)
            close()
        }

        drawPath(
            path = heart,
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFFFF6685), Color(0xFFFF375F), Color(0xFFFF2950)),
                startY = cy - 0.85f * s,
                endY = cy + 0.88f * s
            )
        )
    }
}

@Composable
fun CortexPrismIcon(tint: Color, size: Dp = 18.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = w * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val top = Offset(w * 0.5f, h * 0.16f)
        val bl = Offset(w * 0.18f, h * 0.78f)
        val br = Offset(w * 0.82f, h * 0.78f)
        val tri = Path().apply {
            moveTo(top.x, top.y); lineTo(br.x, br.y); lineTo(bl.x, bl.y); close()
        }
        drawPath(tri, tint.copy(alpha = 0.14f))
        drawPath(tri, tint, style = stroke)
    }
}

@Composable
fun TokenFluxIcon(tint: Color, size: Dp = 18.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = w * 0.085f
        drawOval(tint, Offset(w * 0.18f, h * 0.18f), Size(w * 0.64f, h * 0.26f), style = Stroke(width = sw))
        val midArc = Path().apply {
            moveTo(w * 0.18f, h * 0.52f)
            cubicTo(w * 0.18f, h * 0.68f, w * 0.82f, h * 0.68f, w * 0.82f, h * 0.52f)
        }
        drawPath(midArc, tint, style = Stroke(width = sw, cap = StrokeCap.Round))
    }
}

@Composable
fun SupabaseMatrixIcon(tint: Color = Color(0xFF34D399), size: Dp = 18.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val bolt = Path().apply {
            moveTo(w * 0.56f, h * 0.12f)
            lineTo(w * 0.22f, h * 0.54f)
            lineTo(w * 0.48f, h * 0.54f)
            lineTo(w * 0.44f, h * 0.88f)
            lineTo(w * 0.78f, h * 0.46f)
            lineTo(w * 0.52f, h * 0.46f)
            close()
        }
        drawPath(bolt, tint.copy(alpha = 0.20f))
        drawPath(bolt, tint, style = Stroke(width = w * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun CloudflareWaveIcon(tint: Color = Color(0xFFFBBF24), size: Dp = 18.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cloud = Path().apply {
            moveTo(w * 0.25f, h * 0.74f)
            lineTo(w * 0.76f, h * 0.74f)
            cubicTo(w * 0.90f, h * 0.74f, w * 0.92f, h * 0.50f, w * 0.77f, h * 0.48f)
            cubicTo(w * 0.75f, h * 0.26f, w * 0.45f, h * 0.22f, w * 0.38f, h * 0.42f)
            cubicTo(w * 0.16f, h * 0.42f, w * 0.12f, h * 0.74f, w * 0.25f, h * 0.74f)
            close()
        }
        drawPath(cloud, tint.copy(alpha = 0.18f))
        drawPath(cloud, tint, style = Stroke(width = w * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun GitHubOctoRingIcon(tint: Color, size: Dp = 18.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = w * 0.09f
        drawCircle(tint.copy(alpha = 0.15f), radius = w * 0.36f, center = Offset(w * 0.5f, h * 0.5f))
        drawCircle(tint, radius = w * 0.36f, center = Offset(w * 0.5f, h * 0.5f), style = Stroke(width = sw))
        drawCircle(tint, radius = w * 0.11f, center = Offset(w * 0.5f, h * 0.5f))
    }
}

@Composable
fun LedgerPulseIcon(tint: Color, size: Dp = 18.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val pulse = Path().apply {
            moveTo(w * 0.10f, h * 0.54f)
            lineTo(w * 0.30f, h * 0.54f)
            lineTo(w * 0.43f, h * 0.22f)
            lineTo(w * 0.58f, h * 0.80f)
            lineTo(w * 0.70f, h * 0.54f)
            lineTo(w * 0.90f, h * 0.54f)
        }
        drawPath(pulse, tint, style = Stroke(width = w * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
