package com.example.tetris.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tetris.model.Achievement
import com.example.tetris.model.AppLanguage
import com.example.tetris.model.AppTheme
import com.example.tetris.model.GameConfig
import com.example.tetris.model.Locales
import com.example.tetris.ui.theme.NeonPalette
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

fun Color.shade(percent: Float): Color {
    return Color(
        red = (red + percent).coerceIn(0f, 1f),
        green = (green + percent).coerceIn(0f, 1f),
        blue = (blue + percent).coerceIn(0f, 1f),
        alpha = alpha
    )
}

class SpeechBubbleShape(
    private val cornerRadius: Float = 24f,
    private val arrowWidth: Float = 30f,
    private val arrowHeight: Float = 20f
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = Path().apply {
            val rectHeight = size.height - arrowHeight
            addRoundRect(
                RoundRect(
                    rect = Rect(0f, 0f, size.width, rectHeight),
                    cornerRadius = CornerRadius(cornerRadius, cornerRadius)
                )
            )
            moveTo(size.width / 2f - arrowWidth / 2f, rectHeight)
            lineTo(size.width / 2f, size.height)
            lineTo(size.width / 2f + arrowWidth / 2f, rectHeight)
            close()
        }
        return Outline.Generic(path)
    }
}

@Composable
fun AnimatedSquareButton(
    icon: ImageVector,
    containerColor: Color,
    iconColor: Color = Color.White,
    borderColor: Color = containerColor.shade(0.28f),
    size: Int = 52,
    cornerRadius: Dp = 14.dp,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.86f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "squareBtnScale"
    )

    val shape = RoundedCornerShape(cornerRadius)
    val bgBrush = if (containerColor == Color.Transparent) {
        Brush.verticalGradient(listOf(NeonPalette.CardSurface.copy(alpha = 0.82f), NeonPalette.DeepBg.copy(alpha = 0.82f)))
    } else {
        Brush.verticalGradient(listOf(containerColor.shade(0.12f), containerColor.shade(-0.18f)))
    }
    val effectiveBorder = if (containerColor == Color.Transparent) {
        NeonPalette.Cyan.copy(alpha = 0.45f)
    } else {
        borderColor
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size.dp)
            .scale(scale)
            .clip(shape)
            .background(bgBrush)
            .border(1.5.dp, effectiveBorder, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier.size((size * 0.5f).dp)
        )
    }
}

@Composable
fun WideActionButton(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    accentColor: Color = containerColor.shade(0.28f),
    contentColor: Color = Color.White,
    width: Dp = 186.dp,
    height: Dp = 52.dp,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "wideBtnScale"
    )

    val shape = RoundedCornerShape(15.dp)
    val gradient = Brush.horizontalGradient(
        listOf(
            containerColor.shade(-0.1f),
            containerColor.shade(0.14f),
            containerColor.shade(-0.08f)
        )
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier
            .width(width)
            .height(height)
            .scale(scale)
            .clip(shape)
            .background(gradient)
            .border(1.8.dp, accentColor, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 16.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(26.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label.uppercase(),
            color = contentColor,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.2.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun LabeledActionButton(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    labelColor: Color,
    iconColor: Color = Color.White,
    size: Int = 52,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        AnimatedSquareButton(
            icon = icon,
            containerColor = containerColor,
            iconColor = iconColor,
            size = size,
            onClick = onClick
        )
        Text(
            text = label,
            color = labelColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private enum class ArcadeNavIconType { HOME, PVP, HISTORY, AWARDS, SETTINGS }

@Composable
fun AdaptiveBottomNavBar(
    theme: AppTheme,
    language: AppLanguage,
    isHomeActive: Boolean,
    isPvpActive: Boolean,
    onMenuClick: () -> Unit,
    onPvpClick: () -> Unit,
    onHistoryClick: () -> Unit,
    onAchievementsClick: () -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLightTheme = theme == AppTheme.RETRO
    val barBrush = if (isLightTheme) {
        Brush.verticalGradient(listOf(Color(0xFF1D163D), Color(0xFF120D28)))
    } else {
        Brush.verticalGradient(listOf(Color(0xEE181136), Color(0xF50C081E)))
    }
    val borderBrush = Brush.horizontalGradient(
        listOf(
            NeonPalette.Cyan.copy(alpha = 0.7f),
            NeonPalette.Magenta.copy(alpha = 0.75f),
            NeonPalette.Gold.copy(alpha = 0.65f),
            NeonPalette.Lime.copy(alpha = 0.7f)
        )
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(barBrush)
            .border(1.4.dp, borderBrush, RoundedCornerShape(20.dp))
            .padding(horizontal = 5.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        ArcadeNavBarItem(
            iconType = ArcadeNavIconType.HOME,
            label = Locales.t("nav_menu", language),
            accentColor = NeonPalette.Cyan,
            selected = isHomeActive,
            onClick = onMenuClick,
            modifier = Modifier.weight(1f)
        )
        ArcadeNavBarItem(
            iconType = ArcadeNavIconType.PVP,
            label = Locales.t("nav_pvp", language),
            accentColor = NeonPalette.Magenta,
            selected = isPvpActive,
            onClick = onPvpClick,
            modifier = Modifier.weight(1f)
        )
        ArcadeNavBarItem(
            iconType = ArcadeNavIconType.HISTORY,
            label = Locales.t("nav_history", language),
            accentColor = NeonPalette.ElectricBlue,
            selected = false,
            onClick = onHistoryClick,
            modifier = Modifier.weight(1f)
        )
        ArcadeNavBarItem(
            iconType = ArcadeNavIconType.AWARDS,
            label = Locales.t("nav_awards", language),
            accentColor = NeonPalette.Gold,
            selected = false,
            onClick = onAchievementsClick,
            modifier = Modifier.weight(1f)
        )
        ArcadeNavBarItem(
            iconType = ArcadeNavIconType.SETTINGS,
            label = Locales.t("nav_settings", language),
            accentColor = NeonPalette.Lime,
            selected = false,
            onClick = onSettingsClick,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ArcadeNavBarItem(
    iconType: ArcadeNavIconType,
    label: String,
    accentColor: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.08f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "navIconScale"
    )
    val shape = RoundedCornerShape(14.dp)
    val itemBg = if (selected) accentColor.copy(alpha = 0.2f) else Color.Transparent
    val itemBorder = if (selected) accentColor.copy(alpha = 0.72f) else Color.Transparent
    val tint = if (selected) accentColor else accentColor.copy(alpha = 0.82f)
    val textColor = if (selected) Color.White else NeonPalette.TextSecondary

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(shape)
            .background(itemBg)
            .border(1.dp, itemBorder, shape)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 2.dp)
    ) {
        ArcadeNavIcon(
            type = iconType,
            accentColor = tint,
            selected = selected,
            modifier = Modifier
                .size(27.dp)
                .scale(iconScale)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            color = textColor,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Box(
            modifier = Modifier
                .width(if (selected) 18.dp else 0.dp)
                .height(2.5.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(if (selected) accentColor else Color.Transparent)
        )
    }
}

@Composable
private fun ArcadeNavIcon(
    type: ArcadeNavIconType,
    accentColor: Color,
    selected: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        when (type) {
            ArcadeNavIconType.HOME -> drawTetrominoHomeIcon(accentColor, selected)
            ArcadeNavIconType.PVP -> drawPvpClashIcon(accentColor, selected)
            ArcadeNavIconType.HISTORY -> drawArcadeHistoryIcon(accentColor, selected)
            ArcadeNavIconType.AWARDS -> drawNeonTrophyIcon(accentColor, selected)
            ArcadeNavIconType.SETTINGS -> drawNeonSlidersIcon(accentColor, selected)
        }
    }
}

private fun DrawScope.drawMiniNeonBlock(
    left: Float,
    top: Float,
    blockSize: Float,
    color: Color,
    glow: Boolean
) {
    val gap = blockSize * 0.08f
    val r = CornerRadius(blockSize * 0.22f, blockSize * 0.22f)
    if (glow) {
        drawRoundRect(
            color = color.copy(alpha = 0.28f),
            topLeft = Offset(left - gap, top - gap),
            size = Size(blockSize + gap * 2f, blockSize + gap * 2f),
            cornerRadius = CornerRadius(blockSize * 0.3f, blockSize * 0.3f)
        )
    }
    drawRoundRect(
        color = color.copy(alpha = 0.28f),
        topLeft = Offset(left + gap, top + gap),
        size = Size(blockSize - gap * 2f, blockSize - gap * 2f),
        cornerRadius = r
    )
    drawRoundRect(
        color = color,
        topLeft = Offset(left + gap, top + gap),
        size = Size(blockSize - gap * 2f, blockSize - gap * 2f),
        cornerRadius = r,
        style = Stroke(width = (blockSize * 0.16f).coerceAtLeast(1.8f))
    )
    drawRect(
        color = Color.White.copy(alpha = 0.55f),
        topLeft = Offset(left + blockSize * 0.28f, top + blockSize * 0.26f),
        size = Size(blockSize * 0.24f, blockSize * 0.16f)
    )
}

private fun DrawScope.drawTetrominoHomeIcon(color: Color, glow: Boolean) {
    val cell = size.minDimension / 3.2f
    val ox = (size.width - cell * 3f) / 2f
    val oy = (size.height - cell * 2f) / 2f
    drawMiniNeonBlock(ox + cell, oy, cell, color, glow)
    drawMiniNeonBlock(ox, oy + cell, cell, color, glow)
    drawMiniNeonBlock(ox + cell, oy + cell, cell, NeonPalette.Magenta, glow)
    drawMiniNeonBlock(ox + cell * 2f, oy + cell, cell, color, glow)
}

private fun DrawScope.drawPvpClashIcon(color: Color, glow: Boolean) {
    val w = size.width
    val h = size.height
    val block = size.minDimension * 0.32f
    drawMiniNeonBlock(w * 0.06f, h * 0.18f, block, NeonPalette.Cyan, glow)
    drawMiniNeonBlock(w * 0.06f, h * 0.50f, block, NeonPalette.Cyan, glow)
    drawMiniNeonBlock(w - block - w * 0.06f, h * 0.18f, block, color, glow)
    drawMiniNeonBlock(w - block - w * 0.06f, h * 0.50f, block, color, glow)

    val bolt = Path().apply {
        moveTo(w * 0.55f, h * 0.10f)
        lineTo(w * 0.40f, h * 0.52f)
        lineTo(w * 0.53f, h * 0.52f)
        lineTo(w * 0.45f, h * 0.90f)
        lineTo(w * 0.62f, h * 0.44f)
        lineTo(w * 0.49f, h * 0.44f)
        close()
    }
    drawPath(bolt, color = NeonPalette.Gold)
}

private fun DrawScope.drawArcadeHistoryIcon(color: Color, glow: Boolean) {
    val w = size.width
    val h = size.height
    val barW = w * 0.22f
    val gap = w * 0.08f
    val startX = (w - (barW * 3f + gap * 2f)) / 2f
    val r = CornerRadius(4f, 4f)
    val bars = listOf(
        Triple(startX, h * 0.46f, NeonPalette.Violet),
        Triple(startX + barW + gap, h * 0.16f, color),
        Triple(startX + (barW + gap) * 2f, h * 0.32f, NeonPalette.Lime)
    )
    bars.forEach { (x, top, barColor) ->
        val barH = h * 0.86f - top
        if (glow) {
            drawRoundRect(
                color = barColor.copy(alpha = 0.24f),
                topLeft = Offset(x - 1.5f, top - 1.5f),
                size = Size(barW + 3f, barH + 3f),
                cornerRadius = r
            )
        }
        drawRoundRect(
            color = barColor.copy(alpha = 0.3f),
            topLeft = Offset(x, top),
            size = Size(barW, barH),
            cornerRadius = r
        )
        drawRoundRect(
            color = barColor,
            topLeft = Offset(x, top),
            size = Size(barW, barH),
            cornerRadius = r,
            style = Stroke(width = 2.2f)
        )
    }
    drawLine(
        color = Color.White.copy(alpha = 0.7f),
        start = Offset(w * 0.1f, h * 0.90f),
        end = Offset(w * 0.9f, h * 0.90f),
        strokeWidth = 2f,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawNeonTrophyIcon(color: Color, glow: Boolean) {
    val w = size.width
    val h = size.height
    val stroke = Stroke(width = 2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val cup = Path().apply {
        moveTo(w * 0.24f, h * 0.16f)
        lineTo(w * 0.76f, h * 0.16f)
        lineTo(w * 0.70f, h * 0.50f)
        quadraticTo(w * 0.50f, h * 0.68f, w * 0.30f, h * 0.50f)
        close()
    }
    drawPath(cup, color = color.copy(alpha = if (glow) 0.35f else 0.24f))
    drawPath(cup, color = color, style = stroke)

    drawArc(
        color = color,
        startAngle = 90f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(w * 0.11f, h * 0.22f),
        size = Size(w * 0.20f, h * 0.24f),
        style = stroke
    )
    drawArc(
        color = color,
        startAngle = -90f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(w * 0.69f, h * 0.22f),
        size = Size(w * 0.20f, h * 0.24f),
        style = stroke
    )
    drawLine(
        color = color,
        start = Offset(w * 0.50f, h * 0.60f),
        end = Offset(w * 0.50f, h * 0.78f),
        strokeWidth = 2.6f,
        cap = StrokeCap.Round
    )
    drawRoundRect(
        color = color,
        topLeft = Offset(w * 0.28f, h * 0.78f),
        size = Size(w * 0.44f, h * 0.12f),
        cornerRadius = CornerRadius(3f, 3f)
    )
    drawCircle(
        color = Color.White,
        radius = w * 0.06f,
        center = Offset(w * 0.50f, h * 0.36f)
    )
}

private fun DrawScope.drawNeonSlidersIcon(color: Color, glow: Boolean) {
    val w = size.width
    val h = size.height
    val rows = listOf(
        Triple(h * 0.22f, w * 0.34f, NeonPalette.Cyan),
        Triple(h * 0.50f, w * 0.68f, color),
        Triple(h * 0.78f, w * 0.44f, NeonPalette.Magenta)
    )
    rows.forEach { (y, knobX, rowColor) ->
        drawLine(
            color = rowColor.copy(alpha = 0.45f),
            start = Offset(w * 0.12f, y),
            end = Offset(w * 0.88f, y),
            strokeWidth = 2.6f,
            cap = StrokeCap.Round
        )
        val knob = w * 0.20f
        if (glow) {
            drawRoundRect(
                color = rowColor.copy(alpha = 0.3f),
                topLeft = Offset(knobX - knob * 0.65f, y - knob * 0.65f),
                size = Size(knob * 1.3f, knob * 1.3f),
                cornerRadius = CornerRadius(4f, 4f)
            )
        }
        drawRoundRect(
            color = NeonPalette.DeepBg,
            topLeft = Offset(knobX - knob / 2f, y - knob / 2f),
            size = Size(knob, knob),
            cornerRadius = CornerRadius(3.5f, 3.5f)
        )
        drawRoundRect(
            color = rowColor,
            topLeft = Offset(knobX - knob / 2f, y - knob / 2f),
            size = Size(knob, knob),
            cornerRadius = CornerRadius(3.5f, 3.5f),
            style = Stroke(width = 2.2f)
        )
    }
}

@Composable
fun AchievementNotification(
    achievement: Achievement?,
    lang: AppLanguage,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentOnClear by rememberUpdatedState(onClear)

    Box(modifier = modifier) {
        AnimatedVisibility(
            visible = achievement != null,
            enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut()
        ) {
            achievement?.let { ach ->
                val shape = RoundedCornerShape(18.dp)
                Row(
                    modifier = Modifier
                        .clip(shape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(NeonPalette.DialogTop, NeonPalette.CardSurfaceAlt)
                            )
                        )
                        .border(1.6.dp, NeonPalette.Gold, shape)
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WorkspacePremium,
                        contentDescription = null,
                        tint = NeonPalette.Gold,
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = Locales.t("ach_unlocked", lang),
                            color = NeonPalette.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = ach.title,
                            color = NeonPalette.Gold,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                LaunchedEffect(ach.id) {
                    delay(GameConfig.ACHIEVEMENT_TOAST_DURATION_MS.milliseconds)
                    currentOnClear()
                }
            }
        }
    }
}
