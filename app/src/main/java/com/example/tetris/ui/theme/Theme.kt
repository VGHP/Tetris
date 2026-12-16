package com.example.tetris.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val NeonTetrisColorScheme = darkColorScheme(
    primary = NeonPalette.Cyan,
    onPrimary = Color(0xFF06101C),
    primaryContainer = Color(0xFF1A2A52),
    onPrimaryContainer = NeonPalette.Cyan,
    secondary = NeonPalette.Magenta,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF3A134A),
    onSecondaryContainer = NeonPalette.Magenta,
    tertiary = NeonPalette.Gold,
    onTertiary = Color(0xFF1A1400),
    background = NeonPalette.DeepBg,
    onBackground = NeonPalette.TextPrimary,
    surface = NeonPalette.DialogTop,
    onSurface = NeonPalette.TextPrimary,
    surfaceVariant = NeonPalette.CardSurface,
    onSurfaceVariant = NeonPalette.TextSecondary,
    outline = NeonPalette.BorderMuted,
    error = NeonPalette.Coral,
    onError = Color.White
)

@Composable
fun TetrisTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = NeonTetrisColorScheme,
        typography = Typography,
        content = content
    )
}
