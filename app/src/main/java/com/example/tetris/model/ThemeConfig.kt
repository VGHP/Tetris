package com.example.tetris.model

import androidx.compose.ui.graphics.Color

data class ThemeColors(
    val bg: Color,
    val board: Color,
    val grid: Color,
    val text: Color,
    val garbage: Color,
    val i: Color,
    val o: Color,
    val t: Color,
    val s: Color,
    val z: Color,
    val j: Color,
    val l: Color
) {
    fun getPieceColor(tetromino: Tetromino): Color = getCellColor(tetromino.toBoardCell())

    fun getCellColor(cell: BoardCell): Color = when (cell) {
        BoardCell.I -> i
        BoardCell.O -> o
        BoardCell.T -> t
        BoardCell.S -> s
        BoardCell.Z -> z
        BoardCell.J -> j
        BoardCell.L -> l
        BoardCell.GARBAGE -> garbage
    }
}

object ThemeConfig {
    val mario = ThemeColors(
        bg = Color(0xFF2E7CF6),
        board = Color(0x8810244A),
        grid = Color(0x30FFFFFF),
        text = Color.White,
        garbage = Color(0xFF5D6570),
        i = Color(0xFF00C853),
        o = Color(0xFFFFCA28),
        t = Color(0xFFAB47BC),
        s = Color(0xFF64DD17),
        z = Color(0xFFFF2A2A),
        j = Color(0xFF2962FF),
        l = Color(0xFFE65100)
    )
    val neon = ThemeColors(
        bg = Color(0xFF000000),
        board = Color(0xE6000000),
        grid = Color(0xFF111111),
        text = Color.White,
        garbage = Color(0xFF6E7681),
        i = Color(0xFF00FFFF),
        o = Color(0xFFFFFF00),
        t = Color(0xFFFF00FF),
        s = Color(0xFF00FF00),
        z = Color(0xFFFF0000),
        j = Color(0xFF0066FF),
        l = Color(0xFFFF6600)
    )
    val retro = ThemeColors(
        bg = Color(0xFFFFFFFF),
        board = Color(0xFFFFFFFF),
        grid = Color(0xFFEEEEEE),
        text = Color.Black,
        garbage = Color(0xFF8C8C8C),
        i = Color(0xFF00FFFF),
        o = Color(0xFFFFFF00),
        t = Color(0xFFFF00FF),
        s = Color(0xFF00FF00),
        z = Color(0xFFFF0000),
        j = Color(0xFF0000FF),
        l = Color(0xFFFF8800)
    )
    val anime = ThemeColors(
        bg = Color(0xFF0A0614),
        board = Color(0x99090616),
        grid = Color(0x28FF4D79),
        text = Color.White,
        garbage = Color(0xFF33293F),
        i = Color(0xFF00D8FF),
        o = Color(0xFFFFB300),
        t = Color(0xFFE91E63),
        s = Color(0xFF00E5B0),
        z = Color(0xFFFF1744),
        j = Color(0xFF2962FF),
        l = Color(0xFFFF3D00)
    )
    val nyancat = ThemeColors(
        bg = Color(0xFF000000),
        board = Color(0x80000000),
        grid = Color(0x1AFFFFFF),
        text = Color.White,
        garbage = Color(0xFF9E9E9E),
        i = Color(0xFFFF0000),
        o = Color(0xFFFFA500),
        t = Color(0xFFFFFF00),
        s = Color(0xFF00FF00),
        z = Color(0xFF0000FF),
        j = Color(0xFF4B0082),
        l = Color(0xFFFF00FF)
    )

    fun getColors(theme: AppTheme): ThemeColors = when (theme) {
        AppTheme.MARIO -> mario
        AppTheme.NEON -> neon
        AppTheme.RETRO -> retro
        AppTheme.ANIME -> anime
        AppTheme.NYANCAT -> nyancat
    }
}
