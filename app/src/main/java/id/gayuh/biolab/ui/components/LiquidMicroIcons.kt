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
 * Bespoke Custom-Sculpted Liquid Pearl Micro-Icons.
 * Zero generic stock clipart: every icon uses crisp geometric vector paths, rounded caps,
 * and luminous volumetric highlights matching the Liquid Pearl UI.
 */

@Composable
fun LiquidBrandEmblem(size: Dp = 32.dp, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(size)) {
        val r = this.size.minDimension * 0.46f
        val c = Offset(this.size.width * 0.5f, this.size.height * 0.5f)

        // Outer soft aura
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x5538BDF8), Color(0x2210B981), Color.Transparent),
                center = c,
                radius = r * 1.12f
            ),
            radius = r * 1.12f,
            center = c
        )
        // Main solid translucent volumetric pearl
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFFFFFF),
                    Color(0xFF7DD3FC),
                    Color(0xFF2563EB),
                    Color(0xFF10B981)
                ),
                center = Offset(c.x - r * 0.28f, c.y - r * 0.28f),
                radius = r * 1.45f
            ),
            radius = r * 0.88f,
            center = c
        )
        // Inner HRV coherence pulse
        val p = Path().apply {
            moveTo(c.x - r * 0.52f, c.y + r * 0.04f)
            lineTo(c.x - r * 0.24f, c.y + r * 0.04f)
            lineTo(c.x - r * 0.10f, c.y - r * 0.34f)
            lineTo(c.x + r * 0.08f, c.y + r * 0.34f)
            lineTo(c.x + r * 0.24f, c.y - r * 0.14f)
            lineTo(c.x + r * 0.36f, c.y + r * 0.04f)
            lineTo(c.x + r * 0.52f, c.y + r * 0.04f)
        }
        drawPath(
            path = p,
            color = Color.White.copy(alpha = 0.92f),
            style = Stroke(width = this.size.minDimension * 0.065f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        // Top-right orbiting metaball droplet
        drawCircle(
            color = Color(0xFF7DD3FC),
            radius = r * 0.17f,
            center = Offset(c.x + r * 0.76f, c.y - r * 0.68f)
        )
    }
}

@Composable
fun CortexPrismIcon(tint: Color, size: Dp = 20.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = w * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        // 3-Cortex Triad Nodes + Inner Triangle
        val top = Offset(w * 0.5f, h * 0.16f)
        val bl = Offset(w * 0.18f, h * 0.78f)
        val br = Offset(w * 0.82f, h * 0.78f)
        val center = Offset(w * 0.5f, h * 0.56f)

        val tri = Path().apply {
            moveTo(top.x, top.y)
            lineTo(br.x, br.y)
            lineTo(bl.x, bl.y)
            close()
        }
        drawPath(tri, tint.copy(alpha = 0.18f))
        drawPath(tri, tint, style = stroke)
        drawLine(tint.copy(alpha = 0.65f), top, center, strokeWidth = w * 0.07f)
        drawLine(tint.copy(alpha = 0.65f), bl, center, strokeWidth = w * 0.07f)
        drawLine(tint.copy(alpha = 0.65f), br, center, strokeWidth = w * 0.07f)

        drawCircle(Color.White, radius = w * 0.09f, center = center)
        drawCircle(tint, radius = w * 0.085f, center = top)
        drawCircle(tint, radius = w * 0.085f, center = bl)
        drawCircle(tint, radius = w * 0.085f, center = br)
    }
}

@Composable
fun TokenFluxIcon(tint: Color, size: Dp = 20.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = w * 0.09f
        // Stacked luminous token coins / stream rings
        drawOval(
            color = tint.copy(alpha = 0.22f),
            topLeft = Offset(w * 0.16f, h * 0.16f),
            size = Size(w * 0.68f, h * 0.28f)
        )
        drawOval(
            color = tint,
            topLeft = Offset(w * 0.16f, h * 0.16f),
            size = Size(w * 0.68f, h * 0.28f),
            style = Stroke(width = sw)
        )
        val midArc = Path().apply {
            moveTo(w * 0.16f, h * 0.50f)
            cubicTo(w * 0.16f, h * 0.66f, w * 0.84f, h * 0.66f, w * 0.84f, h * 0.50f)
        }
        val botArc = Path().apply {
            moveTo(w * 0.16f, h * 0.70f)
            cubicTo(w * 0.16f, h * 0.88f, w * 0.84f, h * 0.88f, w * 0.84f, h * 0.70f)
        }
        drawPath(midArc, tint, style = Stroke(width = sw, cap = StrokeCap.Round))
        drawPath(botArc, tint.copy(alpha = 0.78f), style = Stroke(width = sw, cap = StrokeCap.Round))
    }
}

@Composable
fun SupabaseMatrixIcon(tint: Color = Color(0xFF10B981), size: Dp = 20.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        // Sculpted Lightning-Prism Emerald Bolt
        val bolt = Path().apply {
            moveTo(w * 0.56f, h * 0.10f)
            lineTo(w * 0.20f, h * 0.54f)
            lineTo(w * 0.48f, h * 0.54f)
            lineTo(w * 0.44f, h * 0.90f)
            lineTo(w * 0.80f, h * 0.46f)
            lineTo(w * 0.52f, h * 0.46f)
            close()
        }
        drawPath(bolt, tint.copy(alpha = 0.24f))
        drawPath(
            bolt,
            tint,
            style = Stroke(width = w * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
fun CloudflareWaveIcon(tint: Color = Color(0xFFF59E0B), size: Dp = 20.dp) {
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
        drawPath(cloud, tint.copy(alpha = 0.22f))
        drawPath(
            cloud,
            tint,
            style = Stroke(width = w * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
fun CronOrbitalClockIcon(tint: Color, size: Dp = 18.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val r = w * 0.38f
        val c = Offset(w * 0.5f, w * 0.5f)
        drawCircle(tint.copy(alpha = 0.16f), radius = r, center = c)
        drawCircle(tint, radius = r, center = c, style = Stroke(width = w * 0.09f))
        drawLine(tint, c, Offset(c.x, c.y - r * 0.58f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
        drawLine(tint, c, Offset(c.x + r * 0.46f, c.y + r * 0.22f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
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
        drawPath(shield, tint.copy(alpha = 0.20f))
        drawPath(shield, tint, style = Stroke(width = w * 0.09f, join = StrokeJoin.Round))
        drawCircle(tint, radius = w * 0.10f, center = Offset(w * 0.5f, h * 0.50f))
    }
}

@Composable
fun PdfSealIcon(tint: Color, size: Dp = 18.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        drawRoundRect(
            color = tint.copy(alpha = 0.16f),
            topLeft = Offset(w * 0.18f, h * 0.12f),
            size = Size(w * 0.64f, h * 0.76f),
            cornerRadius = CornerRadius(w * 0.14f, w * 0.14f)
        )
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.18f, h * 0.12f),
            size = Size(w * 0.64f, h * 0.76f),
            cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
            style = Stroke(width = w * 0.085f)
        )
        drawLine(tint, Offset(w * 0.32f, h * 0.38f), Offset(w * 0.68f, h * 0.38f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
        drawLine(tint, Offset(w * 0.32f, h * 0.56f), Offset(w * 0.62f, h * 0.56f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
    }
}
