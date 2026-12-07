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
 * Minimalist Apple-Health-Inspired Coral Heart Emblem for Gayuh Health + Clean Technical Glyphs.
 */
@Composable
fun LiquidBrandEmblem(size: Dp = 26.dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        // Clean white-pearl squircle tile
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFF1F5F9))),
            topLeft = Offset.Zero,
            size = Size(w, h),
            cornerRadius = CornerRadius(w * 0.28f, w * 0.28f)
        )

        // Minimalist Apple Health coral-rose heart positioned cleanly in upper-right quadrant
        val cx = w * 0.56f
        val topY = h * 0.34f
        val botY = h * 0.72f
        val hw = w * 0.25f

        val heart = Path().apply {
            moveTo(cx, botY)
            cubicTo(cx - hw * 1.15f, h * 0.58f, cx - hw * 1.12f, h * 0.26f, cx - hw * 0.52f, h * 0.26f)
            cubicTo(cx - hw * 0.20f, h * 0.26f, cx - hw * 0.04f, topY, cx, topY + h * 0.03f)
            cubicTo(cx + hw * 0.04f, topY, cx + hw * 0.20f, h * 0.26f, cx + hw * 0.52f, h * 0.26f)
            cubicTo(cx + hw * 1.12f, h * 0.26f, cx + hw * 1.15f, h * 0.58f, cx, botY)
            close()
        }

        drawPath(
            path = heart,
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFFFF6482), Color(0xFFFF2D55)),
                startY = h * 0.24f,
                endY = botY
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
            cubicTo(w * 0.90f, h * 0.74f, w * 0.92f, h * 0.52f, w * 0.77f, h * 0.48f)
            cubicTo(w * 0.75f, h * 0.26f, w * 0.46f, h * 0.22f, w * 0.38f, h * 0.42f)
            cubicTo(w * 0.20f, h * 0.42f, w * 0.12f, h * 0.74f, w * 0.25f, h * 0.74f)
            close()
        }
        drawPath(cloud, tint.copy(alpha = 0.18f))
        drawPath(cloud, tint, style = Stroke(width = w * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun VaultShieldIcon(tint: Color, size: Dp = 18.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val shield = Path().apply {
            moveTo(w * 0.5f, h * 0.12f)
            lineTo(w * 0.82f, h * 0.26f)
            lineTo(w * 0.82f, h * 0.54f)
            cubicTo(w * 0.82f, h * 0.74f, w * 0.66f, h * 0.86f, w * 0.5f, h * 0.92f)
            cubicTo(w * 0.34f, h * 0.86f, w * 0.18f, h * 0.74f, w * 0.18f, h * 0.54f)
            lineTo(w * 0.18f, h * 0.26f)
            close()
        }
        drawPath(shield, tint.copy(alpha = 0.16f))
        drawPath(shield, tint, style = Stroke(width = w * 0.085f, join = StrokeJoin.Round))
    }
}

@Composable
fun PdfSealIcon(tint: Color, size: Dp = 18.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.20f, h * 0.14f),
            size = Size(w * 0.60f, h * 0.72f),
            cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
            style = Stroke(width = w * 0.085f)
        )
        drawLine(tint, Offset(w * 0.33f, h * 0.40f), Offset(w * 0.67f, h * 0.40f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.33f, h * 0.58f), Offset(w * 0.60f, h * 0.58f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
    }
}
