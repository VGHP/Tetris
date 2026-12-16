package com.example.tetris.ui.theme

import androidx.compose.ui.graphics.Color

object NeonPalette {
    val DeepBg = Color(0xFF0A0718)
    val DialogTop = Color(0xFF161032)
    val DialogBottom = Color(0xFF0B081C)
    val CardSurface = Color(0xFF1B153D)
    val CardSurfaceAlt = Color(0xFF231B4F)
    val InputBg = Color(0xFF120E2B)

    val Cyan = Color(0xFF00F0FF)
    val Magenta = Color(0xFFFF2BD6)
    val Violet = Color(0xFF9D4EDD)
    val ElectricBlue = Color(0xFF38BDF8)
    val Lime = Color(0xFF00FF9D)
    val Green = Color(0xFF00E676)
    val Gold = Color(0xFFFFD60A)
    val Orange = Color(0xFFFF7A00)
    val Coral = Color(0xFFFF3366)

    val TextPrimary = Color(0xFFF4F6FF)
    val TextSecondary = Color(0xFFA9B2D6)
    val BorderMuted = Color(0x4400F0FF)

    val SlotColors = listOf(Cyan, Magenta, Gold, Lime)

    fun slotColor(slot: Int): Color = SlotColors[(slot - 1).coerceAtLeast(0) % SlotColors.size]
}
