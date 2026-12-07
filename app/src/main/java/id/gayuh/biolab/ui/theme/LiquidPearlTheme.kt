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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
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
    val whisperBg: Color,
    val borderSubtle: Color,
    val borderHighlight: Color,
    val navTrack: Color,
    val navPlate: Color,
    val navPlateBorder: Color,
    val actionButtonBg: Color,
    val actionButtonFg: Color,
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
    buildLiquidPalette(LiquidThemeMode.PEARL_LIGHT, isCircadianNight = false)
}

fun buildLiquidPalette(mode: LiquidThemeMode, isCircadianNight: Boolean): LiquidPalette {
    if (isCircadianNight) {
        return LiquidPalette(
            isDark = true,
            isCircadianNight = true,
            bgPrimary = Color(0xFF050203),
            bgSecondary = Color(0xFF0E0506),
            surfaceGlass = Color(0xFF140809),
            surfaceElevated = Color(0xFF1B0B0C),
            whisperBg = Color(0x14FB923C),
            borderSubtle = Color(0x1FFB923C),
            borderHighlight = Color(0x33FB923C),
            navTrack = Color(0xFF120708),
            navPlate = Color(0x26FB923C),
            navPlateBorder = Color(0x33FB923C),
            actionButtonBg = Color(0xFFEA580C),
            actionButtonFg = Color(0xFFFFF7ED),
            textPrimary = Color(0xFFFDE68A),
            textSecondary = Color(0xCCFDBA74),
            textMuted = Color(0x99FB923C),
            emeraldRecovery = Color(0xFFFB923C),
            skySleep = Color(0xFFF97316),
            indigoSport = Color(0xFFEA580C),
            amberContext = Color(0xFFFBBF24),
            roseAlert = Color(0xFFFB7185)
        )
    }

    return when (mode) {
        LiquidThemeMode.PEARL_LIGHT -> LiquidPalette(
            isDark = false,
            isCircadianNight = false,
            bgPrimary = Color(0xFFEEF1F6),
            bgSecondary = Color(0xFFE5E9F1),
            surfaceGlass = Color(0xFFFFFFFF),
            surfaceElevated = Color(0xFFFFFFFF),
            whisperBg = Color(0xFFF5F7FB),
            borderSubtle = Color(0x0D0F172A),
            borderHighlight = Color(0x140F172A),
            navTrack = Color(0xFFE2E7F0),
            navPlate = Color(0xFFFFFFFF),
            navPlateBorder = Color(0x0F0F172A),
            actionButtonBg = Color(0xFF111827),
            actionButtonFg = Color(0xFFFFFFFF),
            textPrimary = Color(0xFF0F172A),
            textSecondary = Color(0xFF475569),
            textMuted = Color(0xFF8492A6),
            emeraldRecovery = Color(0xFF059669),
            skySleep = Color(0xFF0B57D0),
            indigoSport = Color(0xFF2563EB),
            amberContext = Color(0xFFD97706),
            roseAlert = Color(0xFFFF2D55)
        )

        LiquidThemeMode.PEARL_DARK -> LiquidPalette(
            isDark = true,
            isCircadianNight = false,
            bgPrimary = Color(0xFF060911),
            bgSecondary = Color(0xFF0B101D),
            surfaceGlass = Color(0xFF0F1626),
            surfaceElevated = Color(0xFF141D31),
            whisperBg = Color(0x0DFFFFFF),
            borderSubtle = Color(0x12FFFFFF),
            borderHighlight = Color(0x1FFFFFFF),
            navTrack = Color(0xFF0D1322),
            navPlate = Color(0xFF1A243B),
            navPlateBorder = Color(0x1FFFFFFF),
            actionButtonBg = Color(0xFF2563EB),
            actionButtonFg = Color(0xFFFFFFFF),
            textPrimary = Color(0xFFF8FAFC),
            textSecondary = Color(0xFFB8C4D6),
            textMuted = Color(0xFF74849C),
            emeraldRecovery = Color(0xFF34D399),
            skySleep = Color(0xFF60A5FA),
            indigoSport = Color(0xFF818CF8),
            amberContext = Color(0xFFFBBF24),
            roseAlert = Color(0xFFFF4D6D)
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

fun Modifier.liquidBounceClick(
    pressedScale: Float = 0.97f,
    enabled: Boolean = true,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.70f, stiffness = 540f),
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

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    accentTone: SemanticTone? = null,
    cornerRadius: Dp = 24.dp,
    padding: PaddingValues = PaddingValues(18.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val p = LocalLiquidPalette.current
    val shape = RoundedCornerShape(cornerRadius)
    val shadowMod = if (!p.isDark) {
        Modifier.shadow(
            elevation = 10.dp,
            shape = shape,
            ambientColor = Color(0x120F172A),
            spotColor = Color(0x140F172A)
        )
    } else Modifier

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(shadowMod)
            .clip(shape)
            .background(p.surfaceGlass)
            .border(1.dp, p.borderSubtle, shape)
            .padding(padding),
        content = content
    )
}

@Composable
fun WhisperBox(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    padding: PaddingValues = PaddingValues(13.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val p = LocalLiquidPalette.current
    val shape = RoundedCornerShape(cornerRadius)
    Column(
        modifier = modifier
            .clip(shape)
            .background(p.whisperBg)
            .padding(padding),
        content = content
    )
}

@Composable
fun UiPill(
    text: String,
    tone: SemanticTone = SemanticTone.SLEEP,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val p = LocalLiquidPalette.current
    val accent = p.toneColor(tone)

    val bg: Color
    val fg: Color
    if (onClick == null) {
        bg = accent.copy(alpha = if (p.isDark) 0.14f else 0.10f)
        fg = accent
    } else if (selected) {
        bg = p.actionButtonBg
        fg = p.actionButtonFg
    } else {
        bg = p.whisperBg
        fg = p.textSecondary
    }

    val clickMod = if (onClick != null) {
        Modifier.liquidBounceClick(pressedScale = 0.95f, onClick = onClick)
    } else Modifier

    Box(
        modifier = modifier
            .then(clickMod)
            .clip(CircleShape)
            .background(bg)
            .padding(
                horizontal = if (onClick == null) 9.dp else 13.dp,
                vertical = if (onClick == null) 3.5.dp else 6.5.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = fg,
            fontSize = if (onClick == null) 10.5.sp else 11.8.sp,
            fontWeight = if (selected || onClick == null) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Segmented Pill Bar with Real-Time Finger-Tracking HorizontalPager Offset (`smoothPagePosition`).
 */
@Composable
fun FluidSlidingSegmentBar(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    smoothPagePosition: Float? = null
) {
    val p = LocalLiquidPalette.current
    val trackShape = CircleShape

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(trackShape)
            .background(p.navTrack)
            .padding(3.dp)
    ) {
        val count = labels.size.coerceAtLeast(1)
        val tabWidth = maxWidth / count
        val targetPos = (smoothPagePosition ?: selectedIndex.toFloat()).coerceIn(0f, (count - 1).toFloat())
        val animatedOffset by animateDpAsState(
            targetValue = tabWidth * targetPos,
            animationSpec = if (smoothPagePosition != null) {
                spring(dampingRatio = 0.96f, stiffness = 1400f)
            } else {
                spring(dampingRatio = 0.82f, stiffness = 440f)
            },
            label = "segmentIndicatorOffset"
        )

        Box(
            modifier = Modifier
                .offset(x = animatedOffset)
                .width(tabWidth)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(p.navPlate)
                .border(0.5.dp, p.navPlateBorder, CircleShape)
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
                        .liquidBounceClick(pressedScale = 0.96f) { onSelect(idx) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = title,
                        color = if (isSelected) p.textPrimary else p.textMuted,
                        fontSize = 12.2.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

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
        animationSpec = spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessMediumLow),
        label = "drawerChevronRot"
    )

    GlassCard(padding = PaddingValues(17.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .liquidBounceClick(pressedScale = 0.985f, onClick = onToggle),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = p.textPrimary,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitleBadge,
                    color = p.textMuted,
                    fontSize = 11.8.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Canvas(
                modifier = Modifier
                    .size(15.dp)
                    .graphicsLayer { rotationZ = rotation }
            ) {
                val w = size.width
                val h = size.height
                drawLine(
                    color = p.textMuted,
                    start = Offset(w * 0.2f, h * 0.36f),
                    end = Offset(w * 0.5f, h * 0.66f),
                    strokeWidth = 2.0f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = p.textMuted,
                    start = Offset(w * 0.5f, h * 0.66f),
                    end = Offset(w * 0.8f, h * 0.36f),
                    strokeWidth = 2.0f,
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
            Column(modifier = Modifier.padding(top = 14.dp), content = content)
        }
    }
}
