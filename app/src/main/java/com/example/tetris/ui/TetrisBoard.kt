package com.example.tetris.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tetris.domain.TetrisEngine
import com.example.tetris.model.AppTheme
import com.example.tetris.model.BoardCell
import com.example.tetris.model.GameConfig
import com.example.tetris.model.GameState
import com.example.tetris.model.GameStatus
import com.example.tetris.model.Locales
import com.example.tetris.model.MultiplayerResult
import com.example.tetris.model.MultiplayerState
import com.example.tetris.model.ThemeColors
import kotlin.math.abs

private val NeonGhostColors = listOf(
    Color(0xFFFF00FF),
    Color(0xFF00FFFF),
    Color(0xFFFFFF00),
    Color(0xFF00FF00)
)

private val NeonLaserColors = listOf(
    Color.Red,
    Color.Green,
    Color.Blue,
    Color.Magenta,
    Color.Cyan,
    Color.Yellow
)

private val NyanTrailColors = listOf(
    Color.Red,
    Color(0xFFFFA500),
    Color.Yellow,
    Color.Green,
    Color.Blue,
    Color(0xFF4B0082)
)

private val NyanRainbowColors = listOf(
    Color(0xFFFF0000),
    Color(0xFFFF9900),
    Color(0xFFFFFF00),
    Color(0xFF33FF00),
    Color(0xFF0099FF),
    Color(0xFF6633FF)
)

@Composable
fun TetrisBoard(
    state: GameState,
    themeColors: ThemeColors,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onRotate: () -> Unit,
    onHardDrop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val horizontalStepPx = with(density) { 18.dp.toPx() }
    val hardDropThresholdPx = with(density) { 12.dp.toPx() }

    val latestState by rememberUpdatedState(state)
    val latestMoveLeft by rememberUpdatedState(onMoveLeft)
    val latestMoveRight by rememberUpdatedState(onMoveRight)
    val latestRotate by rememberUpdatedState(onRotate)
    val latestHardDrop by rememberUpdatedState(onHardDrop)

    val ghostY = remember(state.grid, state.currentShape, state.currentX, state.currentY) {
        TetrisEngine.calculateGhostY(state.grid, state.currentShape, state.currentX, state.currentY)
    }

    val needsEffectClock = state.status == GameStatus.PLAYING &&
        (state.theme == AppTheme.NEON || state.isHardDropping)

    val effectClockState: State<Float> = if (needsEffectClock) {
        val infiniteTransition = rememberInfiniteTransition(label = "boardEffectClock")
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1000f,
            animationSpec = infiniteRepeatable(
                animation = tween(1000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "effectMillis"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    Box(
        modifier = modifier
            .pointerInput(horizontalStepPx, hardDropThresholdPx) {
                var horizontalDrag = 0f
                var dropTriggered = false

                detectDragGestures(
                    onDragStart = {
                        horizontalDrag = 0f
                        dropTriggered = false
                    }
                ) { change, dragAmount ->
                    change.consume()
                    val current = latestState
                    if (current.status != GameStatus.PLAYING || current.isHardDropping || current.clearingLines.isNotEmpty()) {
                        return@detectDragGestures
                    }

                    if (!dropTriggered && dragAmount.y > hardDropThresholdPx && dragAmount.y > abs(dragAmount.x)) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        latestHardDrop()
                        dropTriggered = true
                    } else if (!dropTriggered) {
                        horizontalDrag += dragAmount.x
                        if (horizontalDrag > horizontalStepPx) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            latestMoveRight()
                            horizontalDrag = 0f
                        } else if (horizontalDrag < -horizontalStepPx) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            latestMoveLeft()
                            horizontalDrag = 0f
                        }
                    }
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        val current = latestState
                        if (current.status == GameStatus.PLAYING && !current.isHardDropping && current.clearingLines.isEmpty()) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            latestRotate()
                        }
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cols = GameConfig.BOARD_COLS
            val rows = GameConfig.BOARD_ROWS
            val cellSize = minOf(size.width / cols, size.height / rows)
            if (cellSize <= 0f) return@Canvas

            val boardWidth = cellSize * cols
            val boardHeight = cellSize * rows
            val startX = (size.width - boardWidth) / 2f
            val startY = (size.height - boardHeight) / 2f
            val timeMillis = effectClockState.value
            val isClearing = state.clearingLines.isNotEmpty()
            val clearingSet = if (isClearing) state.clearingLines.toSet() else emptySet()

            drawBoardBackdrop(
                theme = state.theme,
                themeColors = themeColors,
                startX = startX,
                startY = startY,
                boardWidth = boardWidth,
                boardHeight = boardHeight,
                cellSize = cellSize,
                cols = cols,
                rows = rows
            )

            state.grid.forEachIndexed { y, row ->
                row.forEachIndexed { x, cell ->
                    if (cell != null) {
                        val cellX = startX + x * cellSize
                        val cellY = startY + y * cellSize
                        drawStyledBlock(
                            theme = state.theme,
                            absX = cellX,
                            absY = cellY,
                            cellSize = cellSize,
                            color = themeColors.getCellColor(cell),
                            timeMillis = timeMillis
                        )
                        if (y in clearingSet) {
                            drawRect(
                                color = Color.White.copy(alpha = 0.6f),
                                topLeft = Offset(cellX, cellY),
                                size = Size(cellSize, cellSize)
                            )
                        }
                    }
                }
            }

            if (state.pendingGarbage > 0 && state.status == GameStatus.PLAYING) {
                val meterWidth = (cellSize * 0.35f).coerceAtLeast(6f)
                val meterHeight = (state.pendingGarbage.coerceAtMost(rows) * cellSize).coerceAtMost(boardHeight)
                val meterX = (startX - meterWidth - 3f).coerceAtLeast(0f)
                val meterY = startY + boardHeight - meterHeight
                drawRoundRect(
                    color = Color(0xFFFF1744),
                    topLeft = Offset(meterX, meterY),
                    size = Size(meterWidth, meterHeight),
                    cornerRadius = CornerRadius(4f, 4f)
                )
            }

            val currentPieceColor = themeColors.getPieceColor(state.currentTetromino)

            if (!isClearing) {
                if (!state.isHardDropping && state.status == GameStatus.PLAYING) {
                    state.currentShape.forEachIndexed { y, row ->
                        row.forEachIndexed { x, value ->
                            if (value == 1) {
                                drawStyledBlock(
                                    theme = state.theme,
                                    absX = startX + (state.currentX + x) * cellSize,
                                    absY = startY + (ghostY + y) * cellSize,
                                    cellSize = cellSize,
                                    color = currentPieceColor,
                                    timeMillis = timeMillis,
                                    isGhost = true
                                )
                            }
                        }
                    }
                }

                if (state.isHardDropping) {
                    drawHardDropTrail(
                        state = state,
                        pieceColor = currentPieceColor,
                        startX = startX,
                        startY = startY,
                        cellSize = cellSize,
                        timeMillis = timeMillis
                    )
                }

                if (state.status == GameStatus.PLAYING || state.status == GameStatus.PAUSED) {
                    state.currentShape.forEachIndexed { y, row ->
                        row.forEachIndexed { x, value ->
                            if (value == 1) {
                                drawStyledBlock(
                                    theme = state.theme,
                                    absX = startX + (state.currentX + x) * cellSize,
                                    absY = startY + (state.currentY + y) * cellSize,
                                    cellSize = cellSize,
                                    color = currentPieceColor,
                                    timeMillis = timeMillis
                                )
                            }
                        }
                    }
                }
            }

            if (state.status == GameStatus.PLAYING || state.status == GameStatus.PAUSED) {
                drawNextPiecePreview(
                    state = state,
                    themeColors = themeColors,
                    startX = startX,
                    startY = startY,
                    boardWidth = boardWidth,
                    cellSize = cellSize,
                    timeMillis = timeMillis
                )
            }

            if (state.status != GameStatus.PLAYING) {
                drawRect(
                    color = Color.Black.copy(alpha = 0.72f),
                    topLeft = Offset(startX, startY),
                    size = Size(boardWidth, boardHeight)
                )
            }
        }

        if (state.status != GameStatus.PLAYING) {
            Box(modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp), contentAlignment = Alignment.Center) {
                val isNetworkGameOver = state.status == GameStatus.GAME_OVER &&
                    state.multiplayerState == MultiplayerState.PLAYING_NETWORK

                if (isNetworkGameOver) {
                    val (titleKey, titleColor) = when (state.multiplayerResult) {
                        MultiplayerResult.VICTORY -> "victory" to Color(0xFF00E676)
                        MultiplayerResult.OPPONENT_LEFT -> "opponent_left" to Color(0xFF00E676)
                        MultiplayerResult.DEFEAT -> "defeat" to Color(0xFFFF5252)
                        MultiplayerResult.NONE -> "game_over" to Color.White
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = Locales.t(titleKey, state.language),
                            color = titleColor,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "${Locales.t("you", state.language)}: ${state.score}  •  ${Locales.t("opponent", state.language)}: ${state.opponent.score}",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    val overlayText = when (state.status) {
                        GameStatus.START_SCREEN -> Locales.t("start_game", state.language)
                        GameStatus.PAUSED -> Locales.t("pause", state.language)
                        GameStatus.GAME_OVER -> Locales.t("game_over", state.language)
                        GameStatus.PLAYING -> ""
                    }
                    Text(
                        text = overlayText,
                        color = Color.White,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun OpponentMiniBoard(
    grid: List<List<BoardCell?>>,
    themeColors: ThemeColors,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val cols = GameConfig.BOARD_COLS
        val rows = GameConfig.BOARD_ROWS
        val cellSize = minOf(size.width / cols, size.height / rows)
        if (cellSize <= 0f) return@Canvas

        val boardWidth = cellSize * cols
        val boardHeight = cellSize * rows
        val startX = (size.width - boardWidth) / 2f
        val startY = (size.height - boardHeight) / 2f

        drawRect(
            color = themeColors.board,
            topLeft = Offset(startX, startY),
            size = Size(boardWidth, boardHeight)
        )

        grid.forEachIndexed { y, row ->
            row.forEachIndexed { x, cell ->
                if (cell != null) {
                    drawRect(
                        color = themeColors.getCellColor(cell),
                        topLeft = Offset(startX + x * cellSize, startY + y * cellSize),
                        size = Size(cellSize, cellSize)
                    )
                }
            }
        }

        drawRect(
            color = themeColors.grid,
            topLeft = Offset(startX, startY),
            size = Size(boardWidth, boardHeight),
            style = Stroke(2f)
        )
    }
}

private fun DrawScope.drawBoardBackdrop(
    theme: AppTheme,
    themeColors: ThemeColors,
    startX: Float,
    startY: Float,
    boardWidth: Float,
    boardHeight: Float,
    cellSize: Float,
    cols: Int,
    rows: Int
) {
    if (theme == AppTheme.NYANCAT) {
        drawNyanCatBackground(startX, startY, boardWidth, boardHeight)
    } else {
        val totalCols = (size.width / cellSize).toInt() + 2
        val totalRows = (size.height / cellSize).toInt() + 2
        val bgStartX = (size.width - totalCols * cellSize) / 2f
        val bgStartY = (size.height - totalRows * cellSize) / 2f

        for (i in 0..totalCols) {
            drawLine(
                color = themeColors.grid.copy(alpha = 0.2f),
                start = Offset(bgStartX + i * cellSize, 0f),
                end = Offset(bgStartX + i * cellSize, size.height)
            )
        }
        for (i in 0..totalRows) {
            drawLine(
                color = themeColors.grid.copy(alpha = 0.2f),
                start = Offset(0f, bgStartY + i * cellSize),
                end = Offset(size.width, bgStartY + i * cellSize)
            )
        }
        drawRect(
            color = themeColors.board,
            topLeft = Offset(startX, startY),
            size = Size(boardWidth, boardHeight)
        )
    }

    for (i in 0..cols) {
        drawLine(
            color = themeColors.grid,
            start = Offset(startX + i * cellSize, startY),
            end = Offset(startX + i * cellSize, startY + boardHeight)
        )
    }
    for (i in 0..rows) {
        drawLine(
            color = themeColors.grid,
            start = Offset(startX, startY + i * cellSize),
            end = Offset(startX + boardWidth, startY + i * cellSize)
        )
    }
    drawRect(
        color = themeColors.grid,
        topLeft = Offset(startX, startY),
        size = Size(boardWidth, boardHeight),
        style = Stroke(4f)
    )
}

private fun DrawScope.drawStyledBlock(
    theme: AppTheme,
    absX: Float,
    absY: Float,
    cellSize: Float,
    color: Color,
    timeMillis: Float,
    alpha: Float = 1f,
    isGhost: Boolean = false
) {
    val innerSize = (cellSize - 2f).coerceAtLeast(1f)
    when (theme) {
        AppTheme.RETRO -> {
            if (isGhost) {
                drawRect(Color.Black.copy(alpha = 0.1f), Offset(absX + 1f, absY + 1f), Size(innerSize, innerSize))
            } else {
                val shadowSize = cellSize * 0.15f
                drawRect(color.shade(-0.04f).copy(alpha = alpha), Offset(absX + 1f, absY + 1f), Size(innerSize, innerSize))
                drawRect(color.shade(0.15f).copy(alpha = alpha), Offset(absX + 1f, absY + 1f), Size(innerSize, shadowSize))
                drawRect(color.shade(-0.08f).copy(alpha = alpha), Offset(absX + 1f + innerSize - shadowSize, absY + 1f), Size(shadowSize, innerSize))
                drawRect(color.shade(-0.12f).copy(alpha = alpha), Offset(absX + 1f, absY + 1f + innerSize - shadowSize), Size(innerSize, shadowSize))
                drawRect(color.shade(-0.06f).copy(alpha = alpha), Offset(absX + 1f, absY + 1f), Size(shadowSize, innerSize))
            }
        }
        AppTheme.NEON -> {
            val drawColor = if (isGhost) {
                val index = ((timeMillis / 200f).toInt()).mod(NeonGhostColors.size)
                NeonGhostColors[index].copy(alpha = 0.3f)
            } else {
                color.copy(alpha = alpha)
            }
            drawRect(drawColor, Offset(absX + 1f, absY + 1f), Size(innerSize, innerSize))
            drawRect(
                color = Color.White.copy(alpha = if (isGhost) 0.5f else alpha),
                topLeft = Offset(absX + 1f, absY + 1f),
                size = Size(innerSize, innerSize),
                style = Stroke(2f)
            )
        }
        else -> {
            drawRect(
                color = color.copy(alpha = if (isGhost) 0.2f else alpha),
                topLeft = Offset(absX + 1f, absY + 1f),
                size = Size(innerSize, innerSize)
            )
            if (!isGhost && theme != AppTheme.NYANCAT && theme != AppTheme.MINIMAL) {
                drawRect(Color.Black, Offset(absX, absY), Size(cellSize, cellSize), style = Stroke(2f))
            }
        }
    }
}

private fun DrawScope.drawHardDropTrail(
    state: GameState,
    pieceColor: Color,
    startX: Float,
    startY: Float,
    cellSize: Float,
    timeMillis: Float
) {
    val tailLength = 8 * cellSize
    state.currentShape.forEachIndexed { y, row ->
        row.forEachIndexed { x, value ->
            if (value == 1) {
                val blockX = startX + (state.currentX + x) * cellSize
                val pieceY = startY + (state.currentY + y) * cellSize
                val tailTopY = maxOf(startY, pieceY - tailLength)
                val height = pieceY - tailTopY

                if (height > 0f) {
                    when (state.theme) {
                        AppTheme.NEON -> {
                            val idx = ((timeMillis / 100f).toInt()).mod(NeonLaserColors.size)
                            drawLine(
                                color = NeonLaserColors[idx].copy(alpha = 0.6f),
                                start = Offset(blockX + cellSize / 2f, tailTopY),
                                end = Offset(blockX + cellSize / 2f, pieceY),
                                strokeWidth = 4f
                            )
                        }
                        AppTheme.NYANCAT -> {
                            drawRect(
                                brush = Brush.verticalGradient(NyanTrailColors, startY = tailTopY, endY = pieceY),
                                topLeft = Offset(blockX, tailTopY),
                                size = Size(cellSize, height),
                                alpha = 0.5f
                            )
                        }
                        AppTheme.RETRO -> {
                            val pixelSize = 6f
                            val step = (pixelSize * 2).toInt().coerceAtLeast(2)
                            for (py in tailTopY.toInt()..pieceY.toInt() step step) {
                                for (px in blockX.toInt()..(blockX + cellSize).toInt() step step) {
                                    drawRect(
                                        color = Color.Black.copy(alpha = 0.1f),
                                        topLeft = Offset(px.toFloat(), py.toFloat()),
                                        size = Size(pixelSize, pixelSize)
                                    )
                                }
                            }
                        }
                        else -> {
                            drawRect(
                                brush = Brush.verticalGradient(
                                    listOf(Color.Transparent, pieceColor.copy(alpha = 0.5f)),
                                    startY = tailTopY,
                                    endY = pieceY
                                ),
                                topLeft = Offset(blockX, tailTopY),
                                size = Size(cellSize, height)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawNextPiecePreview(
    state: GameState,
    themeColors: ThemeColors,
    startX: Float,
    startY: Float,
    boardWidth: Float,
    cellSize: Float,
    timeMillis: Float
) {
    val previewCellSize = cellSize * 0.55f
    val previewPadding = cellSize * 0.5f
    val previewBoxWidth = previewCellSize * 4f + previewPadding * 2
    val previewBoxHeight = previewCellSize * 4f + previewPadding * 2
    val previewX = startX + boardWidth - previewBoxWidth - previewPadding
    val previewY = startY + previewPadding

    drawRoundRect(
        color = Color.Black.copy(alpha = 0.5f),
        topLeft = Offset(previewX, previewY),
        size = Size(previewBoxWidth, previewBoxHeight),
        cornerRadius = CornerRadius(12f, 12f)
    )

    val nextColor = themeColors.getPieceColor(state.nextTetromino)
    val nextShape = state.nextTetromino.shape
    val pieceWidth = (nextShape.firstOrNull()?.size ?: 0) * previewCellSize
    val pieceHeight = nextShape.size * previewCellSize
    val pieceStartX = previewX + (previewBoxWidth - pieceWidth) / 2f
    val pieceStartY = previewY + (previewBoxHeight - pieceHeight) / 2f

    nextShape.forEachIndexed { y, row ->
        row.forEachIndexed { x, value ->
            if (value == 1) {
                drawStyledBlock(
                    theme = state.theme,
                    absX = pieceStartX + x * previewCellSize,
                    absY = pieceStartY + y * previewCellSize,
                    cellSize = previewCellSize,
                    color = nextColor,
                    timeMillis = timeMillis
                )
            }
        }
    }
}

private fun DrawScope.drawNyanCatBackground(startX: Float, startY: Float, width: Float, height: Float) {
    clipRect(left = startX, top = startY, right = startX + width, bottom = startY + height) {
        val skyGradient = Brush.verticalGradient(
            listOf(Color(0xFF8B5E9C), Color(0xFFE37B96), Color(0xFFFFB6C1)),
            startY = startY,
            endY = startY + height
        )
        drawRect(skyGradient, topLeft = Offset(startX, startY), size = Size(width, height))

        val seaGradient = Brush.verticalGradient(
            listOf(Color(0xFF4FA4E4), Color(0xFF1E90FF)),
            startY = startY + height * 0.8f,
            endY = startY + height
        )
        drawRect(seaGradient, topLeft = Offset(startX, startY + height * 0.8f), size = Size(width, height * 0.2f))

        drawCircle(
            color = Color(0xFFFFE135),
            radius = width * 0.15f,
            center = Offset(startX + width * 0.2f, startY + height * 0.3f)
        )

        val stripeHeight = height * 0.05f
        NyanRainbowColors.forEachIndexed { i, color ->
            drawRect(
                color = color,
                topLeft = Offset(startX, startY + height * 0.4f + i * stripeHeight),
                size = Size(width * 0.3f, stripeHeight)
            )
        }

        val stars = listOf(
            Offset(startX + width * 0.8f, startY + height * 0.1f),
            Offset(startX + width * 0.9f, startY + height * 0.2f),
            Offset(startX + width * 0.7f, startY + height * 0.15f)
        )
        stars.forEach { star ->
            drawRect(Color.White, topLeft = Offset(star.x - 2f, star.y - 8f), size = Size(4f, 16f))
            drawRect(Color.White, topLeft = Offset(star.x - 8f, star.y - 2f), size = Size(16f, 4f))
        }
    }
}
