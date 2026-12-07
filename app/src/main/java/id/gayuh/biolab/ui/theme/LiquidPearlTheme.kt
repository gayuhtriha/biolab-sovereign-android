package id.gayuh.biolab.ui.theme

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.gayuh.biolab.data.LiquidThemeMode
import id.gayuh.biolab.data.SemanticTone

@Immutable
data class LiquidPalette(
    val isDark: Boolean,
    val isCircadianNight: Boolean,
    val bgPrimary: Color,
    val bgSecondary: Color,
    val surfaceGlass: Color,
    val surfaceElevated: Color,
    val borderSubtle: Color,
    val borderHighlight: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val emeraldRecovery: Color,
    val skySleep: Color,
    val indigoSport: Color,
    val amberContext: Color,
    val roseAlert: Color
)

val LocalLiquidPalette = staticCompositionLocalOf {
    buildLiquidPalette(LiquidThemeMode.PEARL_DARK, isCircadianNight = false)
}

fun buildLiquidPalette(mode: LiquidThemeMode, isCircadianNight: Boolean): LiquidPalette {
    if (isCircadianNight) {
        // 620nm Zero-Blue-Light Red-Amber AMOLED Circadian Mode
        return LiquidPalette(
            isDark = true,
            isCircadianNight = true,
            bgPrimary = Color(0xFF070202),
            bgSecondary = Color(0xFF120505),
            surfaceGlass = Color(0xD91A0807),
            surfaceElevated = Color(0xF0250B09),
            borderSubtle = Color(0x3DF97316),
            borderHighlight = Color(0x73FB923C),
            textPrimary = Color(0xFFFFE4D6),
            textSecondary = Color(0xFFFDBA8C),
            textMuted = Color(0xFFC27853),
            emeraldRecovery = Color(0xFFFB923C),
            skySleep = Color(0xFFF97316),
            indigoSport = Color(0xFFEA580C),
            amberContext = Color(0xFFFBBF24),
            roseAlert = Color(0xFFEF4444)
        )
    }

    return when (mode) {
        LiquidThemeMode.PEARL_DARK -> LiquidPalette(
            isDark = true,
            isCircadianNight = false,
            bgPrimary = Color(0xFF060A13),
            bgSecondary = Color(0xFF0B1222),
            surfaceGlass = Color(0xCC0E1729),
            surfaceElevated = Color(0xE6142038),
            borderSubtle = Color(0x2694A3B8),
            borderHighlight = Color(0x4D7DD3FC),
            textPrimary = Color(0xFFF1F5F9),
            textSecondary = Color(0xFFCBD5E1),
            textMuted = Color(0xFF7E92AC),
            emeraldRecovery = Color(0xFF10B981),
            skySleep = Color(0xFF0EA5E9),
            indigoSport = Color(0xFF6366F1),
            amberContext = Color(0xFFF59E0B),
            roseAlert = Color(0xFFF43F5E)
        )

        LiquidThemeMode.PEARL_LIGHT -> LiquidPalette(
            isDark = false,
            isCircadianNight = false,
            bgPrimary = Color(0xFFF2F5FB),
            bgSecondary = Color(0xFFE7EEF8),
            surfaceGlass = Color(0xEBFFFFFF),
            surfaceElevated = Color(0xFFFFFFFF),
            borderSubtle = Color(0x24334155),
            borderHighlight = Color(0x520284C7),
            textPrimary = Color(0xFF0F172A),
            textSecondary = Color(0xFF334155),
            textMuted = Color(0xFF64748B),
            emeraldRecovery = Color(0xFF059669),
            skySleep = Color(0xFF0284C7),
            indigoSport = Color(0xFF4F46E5),
            amberContext = Color(0xFFD97706),
            roseAlert = Color(0xFFE11D48)
        )
    }
}

fun LiquidPalette.toneColor(tone: SemanticTone): Color = when (tone) {
    SemanticTone.RECOVERY -> emeraldRecovery
    SemanticTone.SLEEP -> skySleep
    SemanticTone.SPORT -> indigoSport
    SemanticTone.CONTEXT -> amberContext
    SemanticTone.ALERT -> roseAlert
}

@Composable
fun LiquidPearlTheme(
    mode: LiquidThemeMode,
    isCircadianNight: Boolean,
    content: @Composable () -> Unit
) {
    val palette = remember(mode, isCircadianNight) { buildLiquidPalette(mode, isCircadianNight) }
    CompositionLocalProvider(LocalLiquidPalette provides palette, content = content)
}

/**
 * 120fps Zero-Recomposition Spring Press Feedback Modifier.
 * Scale is applied purely in `graphicsLayer` (RenderNode GPU phase) without recomposing content.
 */
fun Modifier.liquidBounceClick(
    pressedScale: Float = 0.965f,
    enabled: Boolean = true,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = 0.62f,
            stiffness = 540f
        ),
        label = "liquidBounceScale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = onClick
        )
}

/**
 * Sculpted Liquid Glass Card with subtle top specular refraction edge.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    accentTone: SemanticTone? = null,
    cornerRadius: Dp = 22.dp,
    padding: PaddingValues = PaddingValues(15.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val p = LocalLiquidPalette.current
    val shape = RoundedCornerShape(cornerRadius)
    val borderColor = if (accentTone != null) {
        p.toneColor(accentTone).copy(alpha = if (p.isDark) 0.36f else 0.28f)
    } else {
        p.borderSubtle
    }
    val topSheen = if (accentTone != null) {
        p.toneColor(accentTone).copy(alpha = if (p.isDark) 0.32f else 0.18f)
    } else {
        Color.White.copy(alpha = if (p.isDark) 0.12f else 0.65f)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(p.surfaceGlass)
            .border(1.dp, borderColor, shape)
            .drawWithContent {
                drawContent()
                drawLine(
                    brush = Brush.horizontalGradient(
                        listOf(Color.Transparent, topSheen, Color.Transparent)
                    ),
                    start = Offset(size.width * 0.12f, 1f),
                    end = Offset(size.width * 0.88f, 1f),
                    strokeWidth = 1.5f
                )
            }
            .padding(padding),
        content = content
    )
}

/**
 * Audited Single-Line Pill Badge (1-3 short words, strict 5-hue functional color semantics).
 */
@Composable
fun UiPill(
    text: String,
    tone: SemanticTone,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val p = LocalLiquidPalette.current
    val accent = p.toneColor(tone)
    val bg = if (selected) accent.copy(alpha = if (p.isDark) 0.26f else 0.18f)
    else accent.copy(alpha = if (p.isDark) 0.13f else 0.10f)
    val border = if (selected) accent.copy(alpha = 0.68f) else accent.copy(alpha = 0.30f)

    val clickMod = if (onClick != null) {
        Modifier.liquidBounceClick(pressedScale = 0.94f, onClick = onClick)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .then(clickMod)
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, border, CircleShape)
            .padding(horizontal = 10.dp, vertical = 4.5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (p.isDark && selected) Color.White else accent,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Pure Typographic Seamless 5-Segment Bar with 120fps Spring-Sliding Liquid Glass Pill Indicator.
 * Zero SVG icon clutter; optically centered single-line typography.
 */
@Composable
fun FluidSlidingSegmentBar(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalLiquidPalette.current
    val trackShape = RoundedCornerShape(18.dp)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(trackShape)
            .background(p.bgSecondary.copy(alpha = if (p.isDark) 0.92f else 0.96f))
            .border(1.dp, p.borderSubtle, trackShape)
            .padding(3.dp)
    ) {
        val count = labels.size.coerceAtLeast(1)
        val tabWidth = maxWidth / count
        val animatedOffset by animateDpAsState(
            targetValue = tabWidth * selectedIndex,
            animationSpec = spring(
                dampingRatio = 0.78f,
                stiffness = 420f
            ),
            label = "segmentIndicatorOffset"
        )

        // Sliding 120fps Liquid Glass Capsule
        Box(
            modifier = Modifier
                .offset(x = animatedOffset)
                .width(tabWidth)
                .fillMaxHeight()
                .clip(RoundedCornerShape(15.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            p.skySleep.copy(alpha = if (p.isDark) 0.30f else 0.20f),
                            p.indigoSport.copy(alpha = if (p.isDark) 0.32f else 0.20f),
                            p.emeraldRecovery.copy(alpha = if (p.isDark) 0.25f else 0.16f)
                        )
                    )
                )
                .border(1.dp, p.borderHighlight, RoundedCornerShape(15.dp))
        )

        Row(
            modifier = Modifier.fillMaxWidth().fillMaxHeight(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            labels.forEachIndexed { idx, title ->
                val isSelected = idx == selectedIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .liquidBounceClick(pressedScale = 0.95f) { onSelect(idx) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = title,
                        color = if (isSelected) p.textPrimary else p.textMuted,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

/**
 * Fluid 120fps Spring Expandable Drawer (Web `Laci Kartu Tenang` parity).
 */
@Composable
fun LiquidSpringDrawer(
    title: String,
    subtitleBadge: String,
    tone: SemanticTone,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val p = LocalLiquidPalette.current
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "drawerChevronRot"
    )

    GlassCard(padding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .liquidBounceClick(pressedScale = 0.98f, onClick = onToggle),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = p.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitleBadge,
                    color = p.textMuted,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            UiPill(text = if (expanded) "Tutup" else "Buka", tone = tone)
            Spacer(Modifier.width(8.dp))
            Canvas(
                modifier = Modifier
                    .size(16.dp)
                    .graphicsLayer { rotationZ = rotation }
            ) {
                val w = size.width
                val h = size.height
                drawLine(
                    color = p.textSecondary,
                    start = Offset(w * 0.2f, h * 0.36f),
                    end = Offset(w * 0.5f, h * 0.66f),
                    strokeWidth = 2.2f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = p.textSecondary,
                    start = Offset(w * 0.5f, h * 0.66f),
                    end = Offset(w * 0.8f, h * 0.36f),
                    strokeWidth = 2.2f,
                    cap = StrokeCap.Round
                )
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(spring(stiffness = Spring.StiffnessMedium)) +
                expandVertically(spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)),
            exit = fadeOut(spring(stiffness = Spring.StiffnessMedium)) +
                shrinkVertically(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium))
        ) {
            Column(modifier = Modifier.padding(top = 12.dp), content = content)
        }
    }
}
