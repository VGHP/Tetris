package com.example.tetris.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Settings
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tetris.model.Achievement
import com.example.tetris.model.AppLanguage
import com.example.tetris.model.AppTheme
import com.example.tetris.model.GameConfig
import com.example.tetris.model.Locales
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
fun AnimatedCircleButton(
    icon: ImageVector,
    containerColor: Color,
    iconColor: Color = Color.White,
    size: Int = 56,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.8f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "btnScale"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size.dp)
            .scale(scale)
            .clip(CircleShape)
            .background(containerColor)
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
            modifier = Modifier.size((size / 2).dp)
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
    size: Int = 50,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        AnimatedCircleButton(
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
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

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
    val isLightTheme = theme == AppTheme.RETRO || theme == AppTheme.MINIMAL
    val barBg = if (isLightTheme) Color(0xFFF5F5F5) else Color(0xCC1A1A1A)
    val barBorder = if (isLightTheme) Color(0xFFD0D0D0) else Color(0x33FFFFFF)
    val defaultTint = if (isLightTheme) Color(0xFF333333) else Color(0xFFD0D0D0)
    val activeBg = if (isLightTheme) Color(0x1F000000) else Color(0x26FFFFFF)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(barBg)
            .border(1.dp, barBorder, RoundedCornerShape(20.dp))
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        NavBarItem(
            icon = Icons.Rounded.Home,
            label = Locales.t("nav_menu", language),
            tint = if (isHomeActive) Color(0xFF00BFFF) else defaultTint,
            selected = isHomeActive,
            selectedBg = activeBg,
            onClick = onMenuClick,
            modifier = Modifier.weight(1f)
        )
        NavBarItem(
            icon = Icons.Rounded.People,
            label = Locales.t("nav_pvp", language),
            tint = if (isPvpActive) Color(0xFFBA68C8) else Color(0xFFAB47BC),
            selected = isPvpActive,
            selectedBg = activeBg,
            onClick = onPvpClick,
            modifier = Modifier.weight(1f)
        )
        NavBarItem(
            icon = Icons.Rounded.History,
            label = Locales.t("nav_history", language),
            tint = defaultTint,
            selected = false,
            selectedBg = activeBg,
            onClick = onHistoryClick,
            modifier = Modifier.weight(1f)
        )
        NavBarItem(
            icon = Icons.Rounded.WorkspacePremium,
            label = Locales.t("nav_awards", language),
            tint = Color(0xFFFFD700),
            selected = false,
            selectedBg = activeBg,
            onClick = onAchievementsClick,
            modifier = Modifier.weight(1f)
        )
        NavBarItem(
            icon = Icons.Rounded.Settings,
            label = Locales.t("nav_settings", language),
            tint = defaultTint,
            selected = false,
            selectedBg = activeBg,
            onClick = onSettingsClick,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun NavBarItem(
    icon: ImageVector,
    label: String,
    tint: Color,
    selected: Boolean,
    selectedBg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) selectedBg else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 2.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            color = tint,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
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
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color(0xFF333333))
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WorkspacePremium,
                        contentDescription = null,
                        tint = Color(0xFFFFD700),
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = Locales.t("ach_unlocked", lang),
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = ach.title,
                            color = Color(0xFFFFD700),
                            fontSize = 12.sp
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
