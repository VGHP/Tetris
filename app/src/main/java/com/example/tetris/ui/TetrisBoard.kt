package com.example.tetris.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tetris.domain.TetrisEngine
import com.example.tetris.model.AppTheme
import com.example.tetris.model.BoardEffectPulse
import com.example.tetris.model.GameConfig
import com.example.tetris.model.GameState
import com.example.tetris.model.GameStatus
import com.example.tetris.model.Locales
import com.example.tetris.model.MultiplayerResult
import com.example.tetris.model.MultiplayerState
import com.example.tetris.model.OpponentState
import com.example.tetris.model.PowerUpBannerState
import com.example.tetris.model.PowerUpCategory
import com.example.tetris.model.PowerUpType
import com.example.tetris.model.ThemeColors
import com.example.tetris.model.VisualEventKind
import com.example.tetris.ui.theme.NeonPalette
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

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

    val hasPowerUpVisuals = state.activePiecePowerUp != null ||
        state.boardPowerUps.isNotEmpty() ||
        state.shields > 0 ||
        state.boardSwapRemainingSec > 0 ||
        state.turboRemainingSec > 0 ||
        state.slowMoRemainingSec > 0 ||
        state.chaosSpinRemainingSec > 0

    val needsEffectClock = state.status == GameStatus.PLAYING &&
        (state.theme == AppTheme.NEON || state.theme == AppTheme.MARIO || state.theme == AppTheme.ANIME || state.isHardDropping || hasPowerUpVisuals)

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

    val needsAmbientClock = state.theme == AppTheme.MARIO || state.theme == AppTheme.ANIME
    val ambientClockState: State<Float> = if (needsAmbientClock) {
        val ambientTransition = rememberInfiniteTransition(label = "boardAmbientClock")
        ambientTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(9000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "ambientProgress"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    val pulseProgress = remember { Animatable(1f) }
    LaunchedEffect(state.boardEffectPulse?.id) {
        if (state.boardEffectPulse != null) {
            pulseProgress.snapTo(0f)
            pulseProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = GameConfig.EFFECT_PULSE_DURATION_MS.toInt(), easing = FastOutSlowInEasing)
            )
        }
    }

    val shakeOffsetPx = remember(state.boardEffectPulse?.id, pulseProgress.value) {
        val pulse = state.boardEffectPulse
        val p = pulseProgress.value
        if (pulse != null && p < 1f && (pulse.kind == VisualEventKind.QUAKE || pulse.kind == VisualEventKind.ATTACK_HIT || pulse.kind == VisualEventKind.BOARD_SWAP)) {
            val amplitude = when (pulse.kind) {
                VisualEventKind.QUAKE -> 22f
                VisualEventKind.BOARD_SWAP -> 16f
                else -> 13f
            }
            val damping = 1f - p
            val raw = sin(p * PI * 10.0).toFloat() * amplitude * damping
            if (state.theme == AppTheme.RETRO) (raw / 4f).roundToInt() * 4 else raw.roundToInt()
        } else {
            0
        }
    }

    Box(
        modifier = modifier
            .offset { IntOffset(shakeOffsetPx, 0) }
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
            val pulseAngle: Float = (timeMillis / 1000f) * 2f * PI.toFloat()
            val pulseWave: Float = 0.55f + 0.45f * sin(pulseAngle)

            drawBoardBackdrop(
                theme = state.theme,
                themeColors = themeColors,
                startX = startX,
                startY = startY,
                boardWidth = boardWidth,
                boardHeight = boardHeight,
                cellSize = cellSize,
                cols = cols,
                rows = rows,
                ambientProgress = ambientClockState.value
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
                        val cellPowerUp = state.boardPowerUps[y to x]
                        if (cellPowerUp != null) {
                            drawPowerUpOverlay(
                                absX = cellX,
                                absY = cellY,
                                cellSize = cellSize,
                                powerUp = cellPowerUp,
                                pulse = pulseWave,
                                theme = state.theme
                            )
                        }
                        if (y in clearingSet) {
                            when (state.theme) {
                                AppTheme.MARIO -> {
                                    drawRect(
                                        color = Color(0xFFFFD600).copy(alpha = 0.72f),
                                        topLeft = Offset(cellX, cellY),
                                        size = Size(cellSize, cellSize)
                                    )
                                    drawCircle(
                                        color = Color.White.copy(alpha = 0.85f),
                                        radius = cellSize * 0.24f,
                                        center = Offset(cellX + cellSize / 2f, cellY + cellSize / 2f)
                                    )
                                }
                                AppTheme.ANIME -> {
                                    when (state.piecesPlaced % 4) {
                                        0 -> {
                                            drawRect(
                                                color = Color(0xDDFF1744),
                                                topLeft = Offset(cellX, cellY),
                                                size = Size(cellSize, cellSize)
                                            )
                                            drawLine(
                                                color = Color(0xFF0A0410),
                                                start = Offset(cellX, cellY + cellSize * 0.5f),
                                                end = Offset(cellX + cellSize, cellY + cellSize * 0.5f),
                                                strokeWidth = cellSize * 0.36f
                                            )
                                            drawLine(
                                                color = Color.White.copy(alpha = 0.85f),
                                                start = Offset(cellX, cellY + cellSize * 0.3f),
                                                end = Offset(cellX + cellSize, cellY + cellSize * 0.3f),
                                                strokeWidth = 2f
                                            )
                                        }
                                        1 -> {
                                            drawRect(
                                                brush = Brush.horizontalGradient(
                                                    listOf(Color(0xCCFF4D94), Color(0xEEFFD6EA), Color(0xCCFF6BA9)),
                                                    startX = cellX,
                                                    endX = cellX + cellSize
                                                ),
                                                topLeft = Offset(cellX, cellY),
                                                size = Size(cellSize, cellSize)
                                            )
                                            drawOval(
                                                color = Color.White.copy(alpha = 0.85f),
                                                topLeft = Offset(cellX + cellSize * 0.2f, cellY + cellSize * 0.34f),
                                                size = Size(cellSize * 0.6f, cellSize * 0.32f)
                                            )
                                        }
                                        2 -> {
                                            drawRect(
                                                color = Color(0xCC00E5FF),
                                                topLeft = Offset(cellX, cellY),
                                                size = Size(cellSize, cellSize)
                                            )
                                            drawIceSnowflake(
                                                center = Offset(cellX + cellSize / 2f, cellY + cellSize / 2f),
                                                radius = cellSize * 0.38f,
                                                color = Color.White.copy(alpha = 0.92f),
                                                strokeWidth = 1.8f
                                            )
                                        }
                                        else -> {
                                            drawRect(
                                                brush = Brush.horizontalGradient(
                                                    listOf(Color(0xCC2979FF), Color(0xEEFFFFFF), Color(0xCC00E5FF)),
                                                    startX = cellX,
                                                    endX = cellX + cellSize
                                                ),
                                                topLeft = Offset(cellX, cellY),
                                                size = Size(cellSize, cellSize)
                                            )
                                        }
                                    }
                                }
                                else -> {
                                    drawRect(
                                        color = Color.White.copy(alpha = 0.6f),
                                        topLeft = Offset(cellX, cellY),
                                        size = Size(cellSize, cellSize)
                                    )
                                }
                            }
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
                if (!state.isHardDropping && state.status == GameStatus.PLAYING && state.blindRemainingSec == 0) {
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
                                val absX = startX + (state.currentX + x) * cellSize
                                val absY = startY + (state.currentY + y) * cellSize
                                drawStyledBlock(
                                    theme = state.theme,
                                    absX = absX,
                                    absY = absY,
                                    cellSize = cellSize,
                                    color = currentPieceColor,
                                    timeMillis = timeMillis
                                )
                                val activePu = state.activePiecePowerUp
                                if (activePu != null && activePu.localRow == y && activePu.localCol == x) {
                                    drawPowerUpOverlay(
                                        absX = absX,
                                        absY = absY,
                                        cellSize = cellSize,
                                        powerUp = activePu.type,
                                        pulse = pulseWave,
                                        theme = state.theme
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (state.status == GameStatus.PLAYING) {
                drawActiveStatusBorder(
                    state = state,
                    startX = startX,
                    startY = startY,
                    boardWidth = boardWidth,
                    boardHeight = boardHeight,
                    pulse = pulseWave
                )
            }

            val effectPulse = state.boardEffectPulse
            if (effectPulse != null && pulseProgress.value < 1f) {
                drawThemedBoardEffect(
                    theme = state.theme,
                    pulse = effectPulse,
                    progress = pulseProgress.value,
                    startX = startX,
                    startY = startY,
                    boardWidth = boardWidth,
                    boardHeight = boardHeight,
                    cellSize = cellSize
                )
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

        PowerUpFlashingBanner(
            banner = state.powerUpBanner,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 12.dp, start = 16.dp, end = 16.dp)
        )

        if (state.status != GameStatus.PLAYING) {
            Box(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp), contentAlignment = Alignment.Center) {
                val isNetworkMatch = state.multiplayerState == MultiplayerState.PLAYING_NETWORK
                val isNetworkGameOver = state.status == GameStatus.GAME_OVER && isNetworkMatch

                if (isNetworkGameOver) {
                    val (titleKey, titleColor) = when (state.multiplayerResult) {
                        MultiplayerResult.VICTORY -> "victory" to Color(0xFF00E676)
                        MultiplayerResult.OPPONENT_LEFT -> "opponent_left" to Color(0xFF00E676)
                        MultiplayerResult.DEFEAT -> "defeat" to Color(0xFFFF5252)
                        MultiplayerResult.NONE -> "game_over" to Color.White
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (state.myPlacement > 0 && state.maxPlayers > 2) {
                            Text(
                                text = "#${state.myPlacement} ${Locales.t("place_suffix", state.language)}",
                                color = Color(0xFFFFD700),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = Locales.t(titleKey, state.language),
                            color = titleColor,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center
                        )
                        MatchStandingsCard(state = state)
                    }
                } else if (isNetworkMatch && state.status == GameStatus.START_SCREEN) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "${Locales.t("round_label", state.language)} ${state.currentRound}",
                            color = NeonPalette.Cyan,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = Locales.t("start_game", state.language),
                            color = Color.White,
                            fontSize = 25.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = Locales.t("pvp_ready_hint", state.language),
                            color = NeonPalette.TextSecondary,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                        ReadyRoomPlayersCard(state = state)
                    }
                } else {
                    val overlayText = when (state.status) {
                        GameStatus.START_SCREEN -> Locales.t("start_game", state.language)
                        GameStatus.PAUSED -> {
                            if (isNetworkMatch && state.pausedBySlot > 0) {
                                val pauser = state.pausedByName.ifBlank {
                                    "${Locales.t("player_short", state.language)}${state.pausedBySlot}"
                                }
                                "${Locales.t("paused_by", state.language)} $pauser"
                            } else {
                                Locales.t("pause", state.language)
                            }
                        }
                        GameStatus.GAME_OVER -> Locales.t("game_over", state.language)
                        else -> ""
                    }
                    Text(
                        text = overlayText,
                        color = Color.White,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

private data class StandingRow(
    val name: String,
    val score: Int,
    val lines: Int,
    val level: Int,
    val isWinner: Boolean,
    val isLeft: Boolean,
    val isMe: Boolean
)

@Composable
private fun MatchStandingsCard(state: GameState) {
    val myDisplayName = state.playerNickname.ifBlank { "${Locales.t("player_short", state.language)}${state.mySlot}" }
    val iWon = state.multiplayerResult == MultiplayerResult.VICTORY || state.multiplayerResult == MultiplayerResult.OPPONENT_LEFT

    val rows = buildList {
        add(
            StandingRow(
                name = "$myDisplayName (${Locales.t("you", state.language)})",
                score = state.score,
                lines = state.linesCleared,
                level = state.level,
                isWinner = iWon,
                isLeft = false,
                isMe = true
            )
        )
        state.opponents.forEach { opp ->
            add(
                StandingRow(
                    name = opp.displayName(state.language),
                    score = opp.score,
                    lines = opp.linesCleared,
                    level = opp.level,
                    isWinner = opp.alive && opp.connected,
                    isLeft = !opp.connected,
                    isMe = false
                )
            )
        }
    }.sortedWith(compareByDescending<StandingRow> { it.isWinner }.thenByDescending { it.score })

    Column(
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.verticalGradient(listOf(NeonPalette.DialogTop.copy(alpha = 0.92f), NeonPalette.DialogBottom.copy(alpha = 0.95f)))
            )
            .border(1.5.dp, NeonPalette.Gold.copy(alpha = 0.75f), RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(
            text = Locales.t("match_stats_title", state.language),
            color = Color(0xFFFFD700),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
        rows.forEachIndexed { index, row ->
            val statusIcon = when {
                row.isWinner -> "🏆"
                row.isLeft -> "🚪"
                else -> "💀"
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (row.isMe) Color(0x2800E5FF) else Color.Transparent)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "#${index + 1} $statusIcon",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = row.name,
                        color = if (row.isMe) Color(0xFF00E5FF) else Color.White,
                        fontSize = 12.sp,
                        fontWeight = if (row.isMe) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "${row.score}  •  ${Locales.t("history_lvl_short", state.language)}${row.level}  •  ${row.lines}L",
                    color = Color(0xFFE0E0E0),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun ReadyRoomPlayersCard(state: GameState) {
    val lang = state.language
    val myName = state.playerNickname.ifBlank { "${Locales.t("player_short", lang)}${state.mySlot}" }
    val players = buildList {
        add(Triple(state.mySlot, "$myName (${Locales.t("you", lang)})", true))
        state.opponents.sortedBy { it.slot }.forEach { opp ->
            add(Triple(opp.slot, opp.displayName(lang), opp.connected))
        }
    }.sortedBy { it.first }

    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.verticalGradient(listOf(NeonPalette.DialogTop.copy(alpha = 0.92f), NeonPalette.DialogBottom.copy(alpha = 0.95f)))
            )
            .border(1.4.dp, NeonPalette.Cyan.copy(alpha = 0.75f), RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(
            text = "${Locales.t("room_players_title", lang)} (${players.count { it.third }}/${state.maxPlayers})",
            color = NeonPalette.Cyan,
            fontSize = 12.sp,
            fontWeight = FontWeight.ExtraBold
        )
        players.forEach { (slot, label, connected) ->
            val slotColor = NeonPalette.slotColor(slot)
            val isMe = slot == state.mySlot
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (isMe) slotColor.copy(alpha = 0.2f) else NeonPalette.CardSurface.copy(alpha = 0.8f))
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(slotColor)
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "$slot",
                            color = Color(0xFF06101C),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = label,
                        color = if (isMe) slotColor else Color.White,
                        fontSize = 13.sp,
                        fontWeight = if (isMe) FontWeight.ExtraBold else FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = if (connected) "●" else "🚪",
                    color = if (connected) NeonPalette.Green else NeonPalette.Coral,
                    fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
private fun PowerUpFlashingBanner(
    banner: PowerUpBannerState?,
    modifier: Modifier = Modifier
) {
    val blinkTransition = rememberInfiniteTransition(label = "puBannerBlink")
    val blinkAlpha by blinkTransition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(190, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "puBannerAlpha"
    )
    val blinkScale by blinkTransition.animateFloat(
        initialValue = 0.97f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(190, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "puBannerScale"
    )

    Box(modifier = modifier) {
        AnimatedVisibility(
            visible = banner != null,
            enter = fadeIn(tween(120)) + scaleIn(initialScale = 0.72f),
            exit = fadeOut(tween(220)) + scaleOut(targetScale = 0.85f)
        ) {
            banner?.let { active ->
                val shape = RoundedCornerShape(16.dp)
                val bgBrush = Brush.horizontalGradient(
                    listOf(
                        NeonPalette.DialogTop.copy(alpha = 0.96f),
                        active.accentColor.copy(alpha = 0.28f),
                        NeonPalette.DialogBottom.copy(alpha = 0.96f)
                    )
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .scale(blinkScale)
                        .alpha(blinkAlpha)
                        .clip(shape)
                        .background(bgBrush)
                        .border(2.4.dp, active.accentColor, shape)
                        .padding(horizontal = 16.dp, vertical = 9.dp)
                ) {
                    Text(text = active.badge, fontSize = 23.sp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(horizontalAlignment = Alignment.Start) {
                        Text(
                            text = active.text,
                            color = active.accentColor,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.7.sp
                        )
                        if (active.subtitle.isNotEmpty()) {
                            Text(
                                text = active.subtitle,
                                color = if (active.isOutgoingAttack) NeonPalette.Gold else Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OpponentMiniBoard(
    opponent: OpponentState,
    themeColors: ThemeColors,
    modifier: Modifier = Modifier
) {
    val eventAnim = remember { Animatable(1f) }
    var activeBadge by remember { mutableStateOf("") }
    var flashColor by remember { mutableStateOf(Color.Transparent) }

    LaunchedEffect(opponent.visualEventSeq) {
        if (opponent.visualEventSeq > 0 && opponent.lastVisualEvent != VisualEventKind.NONE) {
            activeBadge = opponent.lastVisualEvent.badge
            flashColor = opponent.lastVisualEvent.accentColor
            eventAnim.snapTo(0f)
            eventAnim.animateTo(1f, animationSpec = tween(1150, easing = FastOutSlowInEasing))
            activeBadge = ""
        }
    }

    val shakeX = if (eventAnim.value < 1f) {
        (sin(eventAnim.value * PI * 8.0) * 7.0 * (1f - eventAnim.value)).roundToInt()
    } else {
        0
    }

    Box(
        modifier = modifier.offset { IntOffset(shakeX, 0) },
        contentAlignment = Alignment.Center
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

            drawRect(
                color = themeColors.board,
                topLeft = Offset(startX, startY),
                size = Size(boardWidth, boardHeight)
            )

            opponent.grid.forEachIndexed { y, row ->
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

            if (eventAnim.value < 1f && flashColor != Color.Transparent) {
                val fade = (1f - eventAnim.value)
                drawRect(
                    color = flashColor.copy(alpha = fade * 0.65f),
                    topLeft = Offset(startX, startY),
                    size = Size(boardWidth, boardHeight)
                )
                drawCircle(
                    color = Color.White.copy(alpha = fade * 0.8f),
                    radius = maxOf(boardWidth, boardHeight) * 0.6f * eventAnim.value,
                    center = Offset(startX + boardWidth / 2f, startY + boardHeight / 2f),
                    style = Stroke(width = 3f)
                )
            }

            val borderColor = when {
                eventAnim.value < 1f && flashColor != Color.Transparent -> flashColor
                opponent.shields > 0 -> PowerUpType.SHIELD.accentColor
                else -> themeColors.grid
            }
            drawRect(
                color = borderColor,
                topLeft = Offset(startX, startY),
                size = Size(boardWidth, boardHeight),
                style = Stroke(if (eventAnim.value < 1f || opponent.shields > 0) 4f else 2f)
            )

            if (!opponent.alive || !opponent.connected) {
                drawRect(
                    color = Color.Black.copy(alpha = 0.65f),
                    topLeft = Offset(startX, startY),
                    size = Size(boardWidth, boardHeight)
                )
            }
        }

        if (activeBadge.isNotEmpty() && eventAnim.value < 1f) {
            Text(
                text = activeBadge,
                fontSize = 18.sp,
                modifier = Modifier
                    .scale(0.9f + 0.5f * (1f - eventAnim.value))
                    .alpha((1f - eventAnim.value * 0.8f).coerceIn(0f, 1f))
            )
        } else if (!opponent.connected) {
            Text(
                text = "🚪",
                fontSize = 12.sp
            )
        } else if (!opponent.alive) {
            Text(
                text = "KO",
                color = Color(0xFFFF5252),
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

private fun DrawScope.drawPowerUpOverlay(
    absX: Float,
    absY: Float,
    cellSize: Float,
    powerUp: PowerUpType,
    pulse: Float,
    theme: AppTheme
) {
    val center = Offset(absX + cellSize / 2f, absY + cellSize / 2f)
    val radius = cellSize * 0.38f
    val accent = powerUp.accentColor
    val haloExpand = 3f + 3f * pulse

    drawRect(
        color = accent.copy(alpha = 0.45f * pulse),
        topLeft = Offset(absX - haloExpand, absY - haloExpand),
        size = Size(cellSize + haloExpand * 2f, cellSize + haloExpand * 2f)
    )
    drawRect(
        color = Color.Black.copy(alpha = 0.55f),
        topLeft = Offset(absX + 1.5f, absY + 1.5f),
        size = Size((cellSize - 3f).coerceAtLeast(1f), (cellSize - 3f).coerceAtLeast(1f))
    )
    drawRect(
        color = accent,
        topLeft = Offset(absX + 1f, absY + 1f),
        size = Size((cellSize - 2f).coerceAtLeast(1f), (cellSize - 2f).coerceAtLeast(1f)),
        style = Stroke(width = if (theme == AppTheme.NEON) 4f else 3f)
    )

    if (powerUp.category == PowerUpCategory.ATTACK) {
        val diamond = Path().apply {
            moveTo(center.x, center.y - radius)
            lineTo(center.x + radius, center.y)
            lineTo(center.x, center.y + radius)
            lineTo(center.x - radius, center.y)
            close()
        }
        drawPath(path = diamond, color = accent)
        drawPath(path = diamond, color = Color.White, style = Stroke(width = 2f))
        drawCircle(color = Color.White, radius = radius * 0.32f, center = center)
    } else {
        drawCircle(color = accent, radius = radius * 0.92f, center = center)
        drawCircle(color = Color.White, radius = radius * 0.92f, center = center, style = Stroke(width = 2f))
        drawLine(
            color = Color.White,
            start = Offset(center.x - radius * 0.45f, center.y),
            end = Offset(center.x + radius * 0.45f, center.y),
            strokeWidth = 2.5f
        )
        drawLine(
            color = Color.White,
            start = Offset(center.x, center.y - radius * 0.45f),
            end = Offset(center.x, center.y + radius * 0.45f),
            strokeWidth = 2.5f
        )
    }
}

private fun DrawScope.drawActiveStatusBorder(
    state: GameState,
    startX: Float,
    startY: Float,
    boardWidth: Float,
    boardHeight: Float,
    pulse: Float
) {
    val (borderColor, strokeWidth) = when {
        state.boardSwapRemainingSec > 0 -> PowerUpType.BOARD_SWAP.accentColor to 10f
        state.turboRemainingSec > 0 -> PowerUpType.TURBO_CURSE.accentColor to 8f
        state.chaosSpinRemainingSec > 0 -> PowerUpType.CHAOS_SPIN.accentColor to 8f
        state.slowMoRemainingSec > 0 -> PowerUpType.SLOW_MO.accentColor to 8f
        state.shields > 0 -> PowerUpType.SHIELD.accentColor to 8f
        else -> return
    }
    drawRect(
        color = borderColor.copy(alpha = 0.22f * pulse),
        topLeft = Offset(startX, startY),
        size = Size(boardWidth, boardHeight),
        style = Stroke(width = strokeWidth * 2.2f)
    )
    drawRect(
        color = borderColor.copy(alpha = 0.6f + 0.4f * pulse),
        topLeft = Offset(startX, startY),
        size = Size(boardWidth, boardHeight),
        style = Stroke(width = strokeWidth)
    )
}

private fun DrawScope.drawThemedBoardEffect(
    theme: AppTheme,
    pulse: BoardEffectPulse,
    progress: Float,
    startX: Float,
    startY: Float,
    boardWidth: Float,
    boardHeight: Float,
    cellSize: Float
) {
    val fade = (1f - progress).coerceIn(0f, 1f)
    val impactFlash = ((0.35f - progress) / 0.35f).coerceIn(0f, 1f)
    val center = Offset(startX + boardWidth / 2f, startY + boardHeight / 2f)

    clipRect(left = startX, top = startY, right = startX + boardWidth, bottom = startY + boardHeight) {
        if (impactFlash > 0f) {
            drawRect(
                color = pulse.accentColor.copy(alpha = impactFlash * 0.48f),
                topLeft = Offset(startX, startY),
                size = Size(boardWidth, boardHeight)
            )
            drawRect(
                color = Color.White.copy(alpha = impactFlash * 0.7f),
                topLeft = Offset(startX, startY),
                size = Size(boardWidth, boardHeight),
                style = Stroke(width = 14f * impactFlash)
            )
        }

        if (pulse.kind == VisualEventKind.LASER_CLEAR && pulse.rowIndex != null) {
            val rowY = startY + pulse.rowIndex * cellSize + cellSize / 2f
            val beamHeight = (cellSize * 2.2f * fade).coerceAtLeast(4f)
            val beamBrush = when (theme) {
                AppTheme.NYANCAT -> Brush.horizontalGradient(NyanRainbowColors, startX = startX, endX = startX + boardWidth)
                AppTheme.MARIO -> Brush.horizontalGradient(
                    listOf(Color(0xFFFF2A2A), Color(0xFFFF8C00), Color(0xFFFFEA00), Color(0xFFFF8C00), Color(0xFFFF2A2A)),
                    startX = startX,
                    endX = startX + boardWidth
                )
                AppTheme.ANIME -> Brush.horizontalGradient(
                    listOf(Color.Transparent, Color(0xFFFF1744), Color(0xFF0A0412), Color(0xFFFF1744), Color.White, Color(0xFFFF1744), Color.Transparent),
                    startX = startX,
                    endX = startX + boardWidth
                )
                else -> Brush.horizontalGradient(
                    listOf(Color.Transparent, pulse.accentColor, Color.White, pulse.accentColor, Color.Transparent),
                    startX = startX,
                    endX = startX + boardWidth
                )
            }
            drawRect(
                brush = beamBrush,
                topLeft = Offset(startX, rowY - beamHeight / 2f),
                size = Size(boardWidth, beamHeight),
                alpha = fade
            )
            drawLine(
                color = Color.White.copy(alpha = fade),
                start = Offset(startX, rowY),
                end = Offset(startX + boardWidth, rowY),
                strokeWidth = 6f * fade
            )
            if (theme == AppTheme.MARIO) {
                for (i in 0..5) {
                    val fx = startX + boardWidth * ((i / 5f + progress * 0.6f) % 1f)
                    drawCircle(Color(0xFFFFD600).copy(alpha = fade), radius = cellSize * 0.55f * fade, center = Offset(fx, rowY))
                    drawCircle(Color.White.copy(alpha = fade), radius = cellSize * 0.25f * fade, center = Offset(fx, rowY))
                }
            }
        }

        when (theme) {
            AppTheme.NEON -> {
                val maxR = maxOf(boardWidth, boardHeight) * 0.85f
                drawCircle(
                    color = pulse.accentColor.copy(alpha = fade * 0.95f),
                    radius = maxR * progress,
                    center = center,
                    style = Stroke(width = 14f * fade)
                )
                drawCircle(
                    color = Color.Cyan.copy(alpha = fade * 0.8f),
                    radius = maxR * progress * 0.72f,
                    center = center,
                    style = Stroke(width = 8f * fade)
                )
                drawCircle(
                    color = Color.White.copy(alpha = fade * 0.85f),
                    radius = maxR * progress * 0.45f,
                    center = center,
                    style = Stroke(width = 4f * fade)
                )
                val glitchBarY = startY + boardHeight * ((progress * 2.5f) % 1f)
                drawRect(
                    color = Color(0xFF00FFFF).copy(alpha = fade * 0.45f),
                    topLeft = Offset(startX, glitchBarY),
                    size = Size(boardWidth, 14f)
                )
                drawRect(
                    color = Color(0xFFFF00FF).copy(alpha = fade * 0.45f),
                    topLeft = Offset(startX, (glitchBarY + 26f).coerceAtMost(startY + boardHeight - 10f)),
                    size = Size(boardWidth, 10f)
                )
                val sparkCount = 18
                for (i in 0 until sparkCount) {
                    val angle = (i.toFloat() / sparkCount) * 2f * PI.toFloat()
                    val dist = maxR * 0.7f * progress
                    val sx = center.x + cos(angle) * dist
                    val sy = center.y + sin(angle) * dist
                    drawLine(
                        color = if (i % 2 == 0) pulse.accentColor.copy(alpha = fade) else Color.White.copy(alpha = fade),
                        start = Offset(sx, sy),
                        end = Offset(sx + cos(angle) * 34f, sy + sin(angle) * 34f),
                        strokeWidth = 5f * fade
                    )
                }
            }

            AppTheme.NYANCAT -> {
                val waveY = startY + boardHeight * (1f - progress)
                drawRect(
                    brush = Brush.verticalGradient(NyanRainbowColors, startY = waveY - 70f, endY = waveY + 70f),
                    topLeft = Offset(startX, waveY - 70f),
                    size = Size(boardWidth, 140f),
                    alpha = fade * 0.75f
                )
                for (i in 0 until 16) {
                    val angle = (i * 0.392f) + progress * 3f
                    val dist = boardWidth * 0.65f * progress
                    val px = center.x + cos(angle) * dist
                    val py = center.y + sin(angle) * dist
                    val starColor = NyanRainbowColors[i % NyanRainbowColors.size].copy(alpha = fade)
                    drawRect(starColor, Offset(px - 4f, py - 14f), Size(8f, 28f))
                    drawRect(starColor, Offset(px - 14f, py - 4f), Size(28f, 8f))
                    drawCircle(Color.White.copy(alpha = fade), radius = 4f, center = Offset(px, py))
                }
            }

            AppTheme.RETRO -> {
                val pixelSize = 14f
                val burstCount = 24
                for (i in 0 until burstCount) {
                    val angle = (i.toFloat() / burstCount) * 2f * PI.toFloat()
                    val radiusFactor = if (i % 2 == 0) 0.68f else 0.42f
                    val stepDist = ((boardWidth * radiusFactor * progress) / pixelSize).roundToInt() * pixelSize
                    val px = center.x + cos(angle) * stepDist
                    val py = center.y + sin(angle) * stepDist
                    drawRect(
                        color = if (i % 3 == 0) Color.White.copy(alpha = fade) else pulse.accentColor.copy(alpha = fade),
                        topLeft = Offset(px - pixelSize / 2f, py - pixelSize / 2f),
                        size = Size(pixelSize, pixelSize)
                    )
                }
                if ((progress * 12).toInt() % 2 == 0) {
                    drawRect(
                        color = pulse.accentColor.copy(alpha = fade * 0.35f),
                        topLeft = Offset(startX, startY),
                        size = Size(boardWidth, boardHeight)
                    )
                    drawRect(
                        color = pulse.accentColor.copy(alpha = fade),
                        topLeft = Offset(startX + 4f, startY + 4f),
                        size = Size(boardWidth - 8f, boardHeight - 8f),
                        style = Stroke(width = 8f)
                    )
                }
            }

            AppTheme.ANIME -> {
                val technique = when (pulse.kind) {
                    VisualEventKind.SHIELD_BLOCK -> 2
                    VisualEventKind.ATTACK_HIT, VisualEventKind.QUAKE -> 0
                    else -> (abs(pulse.id) % 4L).toInt()
                }
                when (technique) {
                    0 -> drawBleachGetsugaBurst(startX, startY, boardWidth, boardHeight, center, progress, fade)
                    1 -> drawBleachSenbonzakuraBurst(boardWidth, center, progress, fade)
                    2 -> drawBleachIceNovaBurst(boardWidth, boardHeight, center, progress, fade)
                    else -> drawBleachQuincyBarrageBurst(startX, startY, boardWidth, boardHeight, center, progress, fade)
                }
            }

            AppTheme.MARIO -> {
                val maxR = maxOf(boardWidth, boardHeight) * 0.75f
                drawCircle(
                    color = Color(0xFFFFD600).copy(alpha = fade * 0.9f),
                    radius = maxR * progress,
                    center = center,
                    style = Stroke(width = 12f * fade)
                )
                drawCircle(
                    color = Color(0xFFFF2A2A).copy(alpha = fade * 0.8f),
                    radius = maxR * progress * 0.68f,
                    center = center,
                    style = Stroke(width = 7f * fade)
                )

                for (i in 0 until 12) {
                    val spread = ((i - 5.5f) / 5.5f)
                    val cx = center.x + spread * boardWidth * 0.55f * progress
                    val cy = center.y - boardHeight * 0.36f * sin(progress * PI.toFloat()) + (i % 3) * 18f * progress
                    val coinSpin = (0.35f + 0.65f * abs(cos((progress * 10f + i).toDouble()).toFloat()))
                    val coinW = 18f * coinSpin
                    val coinH = 22f
                    drawOval(
                        color = Color(0xFFFFCA28).copy(alpha = fade),
                        topLeft = Offset(cx - coinW / 2f, cy - coinH / 2f),
                        size = Size(coinW, coinH)
                    )
                    drawOval(
                        color = Color(0xFFB26A00).copy(alpha = fade),
                        topLeft = Offset(cx - coinW / 2f, cy - coinH / 2f),
                        size = Size(coinW, coinH),
                        style = Stroke(width = 2.2f)
                    )
                    if (coinW > 7f) {
                        drawRect(
                            color = Color.White.copy(alpha = fade * 0.9f),
                            topLeft = Offset(cx - 1.5f, cy - coinH * 0.25f),
                            size = Size(3f, coinH * 0.5f)
                        )
                    }
                }

                for (i in 0 until 8) {
                    val angle = (i.toFloat() / 8f) * 2f * PI.toFloat() + 0.4f
                    val dist = boardWidth * 0.52f * progress
                    val bx = center.x + cos(angle) * dist
                    val by = center.y + sin(angle) * dist + progress * progress * 60f
                    val debrisSize = 13f * fade.coerceAtLeast(0.35f)
                    drawRect(
                        color = Color(0xFFD84315).copy(alpha = fade),
                        topLeft = Offset(bx - debrisSize / 2f, by - debrisSize / 2f),
                        size = Size(debrisSize, debrisSize)
                    )
                    drawRect(
                        color = Color.Black.copy(alpha = fade * 0.85f),
                        topLeft = Offset(bx - debrisSize / 2f, by - debrisSize / 2f),
                        size = Size(debrisSize, debrisSize),
                        style = Stroke(width = 2f)
                    )
                }
            }
        }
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
    rows: Int,
    ambientProgress: Float = 0f
) {
    when (theme) {
        AppTheme.NYANCAT -> drawNyanCatBackground(startX, startY, boardWidth, boardHeight)
        AppTheme.MARIO -> drawMarioBackground(startX, startY, boardWidth, boardHeight, cellSize, ambientProgress)
        AppTheme.ANIME -> drawAnimeBackground(startX, startY, boardWidth, boardHeight, ambientProgress)
        else -> {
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
    val frameColor = when (theme) {
        AppTheme.MARIO -> Color(0xFFFFCA28)
        AppTheme.ANIME -> Color(0xFFFF1744)
        else -> themeColors.grid
    }
    drawRect(
        color = frameColor,
        topLeft = Offset(startX, startY),
        size = Size(boardWidth, boardHeight),
        style = Stroke(if (theme == AppTheme.MARIO || theme == AppTheme.ANIME) 5f else 4f)
    )
    if (theme == AppTheme.ANIME) {
        drawRect(
            color = Color(0x8800E5FF),
            topLeft = Offset(startX + 4f, startY + 4f),
            size = Size((boardWidth - 8f).coerceAtLeast(1f), (boardHeight - 8f).coerceAtLeast(1f)),
            style = Stroke(1.6f)
        )
    }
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
        AppTheme.MARIO -> {
            if (isGhost) {
                drawRect(Color(0x38FFE066), Offset(absX + 1f, absY + 1f), Size(innerSize, innerSize))
                drawRect(
                    color = Color(0xCCFFE066),
                    topLeft = Offset(absX + 1.5f, absY + 1.5f),
                    size = Size((innerSize - 1f).coerceAtLeast(1f), (innerSize - 1f).coerceAtLeast(1f)),
                    style = Stroke(1.8f)
                )
            } else {
                val bevel = (cellSize * 0.14f).coerceAtLeast(2f)
                drawRect(color.copy(alpha = alpha), Offset(absX + 1f, absY + 1f), Size(innerSize, innerSize))
                drawRect(color.shade(0.28f).copy(alpha = alpha), Offset(absX + 1f, absY + 1f), Size(innerSize, bevel))
                drawRect(color.shade(0.22f).copy(alpha = alpha), Offset(absX + 1f, absY + 1f), Size(bevel, innerSize))
                drawRect(color.shade(-0.28f).copy(alpha = alpha), Offset(absX + 1f, absY + 1f + innerSize - bevel), Size(innerSize, bevel))
                drawRect(color.shade(-0.22f).copy(alpha = alpha), Offset(absX + 1f + innerSize - bevel, absY + 1f), Size(bevel, innerSize))

                val rivet = (cellSize * 0.1f).coerceAtLeast(1.8f)
                val inset = (cellSize * 0.18f).coerceAtLeast(2.5f)
                val rivetColor = Color(0xFF2B1300).copy(alpha = 0.72f * alpha)
                drawRect(rivetColor, Offset(absX + inset, absY + inset), Size(rivet, rivet))
                drawRect(rivetColor, Offset(absX + cellSize - inset - rivet, absY + inset), Size(rivet, rivet))
                drawRect(rivetColor, Offset(absX + inset, absY + cellSize - inset - rivet), Size(rivet, rivet))
                drawRect(rivetColor, Offset(absX + cellSize - inset - rivet, absY + cellSize - inset - rivet), Size(rivet, rivet))

                drawRect(
                    color = Color.White.copy(alpha = 0.35f * alpha),
                    topLeft = Offset(absX + cellSize * 0.34f, absY + cellSize * 0.34f),
                    size = Size(cellSize * 0.24f, cellSize * 0.16f)
                )
                drawRect(
                    color = Color(0xFF1A0D00).copy(alpha = alpha),
                    topLeft = Offset(absX + 0.5f, absY + 0.5f),
                    size = Size((cellSize - 1f).coerceAtLeast(1f), (cellSize - 1f).coerceAtLeast(1f)),
                    style = Stroke(2.2f)
                )
            }
        }
        AppTheme.ANIME -> {
            val cut = (cellSize * 0.2f).coerceAtLeast(2.5f)
            val left = absX + 1f
            val top = absY + 1f
            val right = absX + cellSize - 1f
            val bottom = absY + cellSize - 1f

            val bladePlate = Path().apply {
                moveTo(left + cut, top)
                lineTo(right, top)
                lineTo(right, bottom - cut)
                lineTo(right - cut, bottom)
                lineTo(left, bottom)
                lineTo(left, top + cut)
                close()
            }

            if (isGhost) {
                drawPath(bladePlate, color = Color(0x55080310))
                drawPath(bladePlate, color = color.copy(alpha = 0.78f), style = Stroke(width = 1.9f))
                drawLine(
                    color = color.copy(alpha = 0.55f),
                    start = Offset(left + cut, bottom - cut * 0.6f),
                    end = Offset(right - cut * 0.6f, top + cut),
                    strokeWidth = 1.5f
                )
            } else {
                val reiatsuPulse = 0.84f + 0.16f * sin(((timeMillis / 1000f) * 2f * PI.toFloat() * 2f).toDouble()).toFloat()

                drawPath(
                    path = bladePlate,
                    brush = Brush.linearGradient(
                        listOf(color.shade(-0.1f).copy(alpha = alpha), color.shade(0.18f).copy(alpha = alpha)),
                        start = Offset(left, top),
                        end = Offset(right, bottom)
                    )
                )

                val coreInset = (cellSize * 0.17f).coerceAtLeast(2.4f)
                val cLeft = left + coreInset
                val cTop = top + coreInset
                val cRight = right - coreInset
                val cBottom = bottom - coreInset
                val cCut = cut * 0.65f
                val darkCore = Path().apply {
                    moveTo(cLeft + cCut, cTop)
                    lineTo(cRight, cTop)
                    lineTo(cRight, cBottom - cCut)
                    lineTo(cRight - cCut, cBottom)
                    lineTo(cLeft, cBottom)
                    lineTo(cLeft, cTop + cCut)
                    close()
                }
                drawPath(
                    path = darkCore,
                    brush = Brush.linearGradient(
                        listOf(Color(0xFF0A0412).copy(alpha = alpha), Color(0xFF1A0D24).copy(alpha = alpha)),
                        start = Offset(cLeft, cTop),
                        end = Offset(cRight, cBottom)
                    )
                )

                val slashBlade = Path().apply {
                    moveTo(cLeft + (cRight - cLeft) * 0.08f, cBottom - (cBottom - cTop) * 0.12f)
                    lineTo(cRight - (cRight - cLeft) * 0.24f, cTop + (cBottom - cTop) * 0.08f)
                    lineTo(cRight - (cRight - cLeft) * 0.06f, cTop + (cBottom - cTop) * 0.24f)
                    lineTo(cLeft + (cRight - cLeft) * 0.26f, cBottom - (cBottom - cTop) * 0.06f)
                    close()
                }
                drawPath(slashBlade, color = color.copy(alpha = 0.92f * reiatsuPulse * alpha))

                drawLine(
                    color = Color.White.copy(alpha = 0.88f * alpha),
                    start = Offset(cLeft + (cRight - cLeft) * 0.14f, cBottom - (cBottom - cTop) * 0.14f),
                    end = Offset(cRight - (cRight - cLeft) * 0.14f, cTop + (cBottom - cTop) * 0.14f),
                    strokeWidth = (cellSize * 0.075f).coerceAtLeast(1.4f)
                )

                val topSpike = Path().apply {
                    moveTo(right - cut * 1.15f, top)
                    lineTo(right, top)
                    lineTo(right, top + cut * 1.15f)
                    close()
                }
                drawPath(topSpike, color = Color.White.copy(alpha = 0.7f * alpha))

                drawPath(
                    path = bladePlate,
                    color = color.shade(0.22f).copy(alpha = reiatsuPulse * alpha),
                    style = Stroke(width = 2.4f)
                )
                drawPath(
                    path = bladePlate,
                    color = Color(0xFF050208).copy(alpha = alpha),
                    style = Stroke(width = 1.4f)
                )
            }
        }
        else -> {
            drawRect(
                color = color.copy(alpha = if (isGhost) 0.2f else alpha),
                topLeft = Offset(absX + 1f, absY + 1f),
                size = Size(innerSize, innerSize)
            )
            if (!isGhost && theme != AppTheme.NYANCAT) {
                drawRect(Color.Black, Offset(absX, absY), Size(cellSize, cellSize), style = Stroke(2f))
            }
        }
    }
}

private fun DrawScope.drawHardDropTrail(
    state: GameState,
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
                        AppTheme.MARIO -> {
                            drawRect(
                                brush = Brush.verticalGradient(
                                    listOf(Color.Transparent, Color(0x55FF8C00), Color(0x99FFD600)),
                                    startY = tailTopY,
                                    endY = pieceY
                                ),
                                topLeft = Offset(blockX + cellSize * 0.12f, tailTopY),
                                size = Size(cellSize * 0.76f, height)
                            )
                            val coinStep = (cellSize * 1.4f).coerceAtLeast(14f)
                            var cy = pieceY - coinStep * 0.6f
                            var idx = 0
                            while (cy > tailTopY) {
                                val ratio = ((cy - tailTopY) / height).coerceIn(0f, 1f)
                                val spin = 0.4f + 0.6f * abs(sin(((timeMillis / 90f) + idx).toDouble()).toFloat())
                                val cw = cellSize * 0.45f * spin
                                val ch = cellSize * 0.55f
                                drawOval(
                                    color = Color(0xFFFFD600).copy(alpha = ratio * 0.9f),
                                    topLeft = Offset(blockX + cellSize / 2f - cw / 2f, cy - ch / 2f),
                                    size = Size(cw, ch)
                                )
                                cy -= coinStep
                                idx++
                            }
                        }
                        AppTheme.ANIME -> {
                            when (state.piecesPlaced % 4) {
                                0 -> {
                                    drawRect(
                                        brush = Brush.verticalGradient(
                                            listOf(Color.Transparent, Color(0x99FF1744), Color(0xEEFF1744)),
                                            startY = tailTopY,
                                            endY = pieceY
                                        ),
                                        topLeft = Offset(blockX + cellSize * 0.08f, tailTopY),
                                        size = Size(cellSize * 0.84f, height)
                                    )
                                    drawRect(
                                        brush = Brush.verticalGradient(
                                            listOf(Color.Transparent, Color(0xCC0A0310), Color(0xF508020D)),
                                            startY = tailTopY + height * 0.15f,
                                            endY = pieceY
                                        ),
                                        topLeft = Offset(blockX + cellSize * 0.28f, tailTopY + height * 0.15f),
                                        size = Size(cellSize * 0.44f, height * 0.85f)
                                    )
                                    val arcStep = (cellSize * 1.6f).coerceAtLeast(16f)
                                    var ay = pieceY - arcStep * 0.4f
                                    while (ay > tailTopY) {
                                        val ratio = ((ay - tailTopY) / height).coerceIn(0f, 1f)
                                        val crescent = Path().apply {
                                            moveTo(blockX - cellSize * 0.15f, ay - cellSize * 0.35f)
                                            quadraticTo(blockX + cellSize * 0.5f, ay + cellSize * 0.45f, blockX + cellSize * 1.15f, ay - cellSize * 0.35f)
                                        }
                                        drawPath(crescent, color = Color(0xFFFF1744).copy(alpha = ratio * 0.9f), style = Stroke(width = 3.5f))
                                        drawPath(crescent, color = Color.Black.copy(alpha = ratio * 0.8f), style = Stroke(width = 1.6f))
                                        ay -= arcStep
                                    }
                                }
                                1 -> {
                                    drawRect(
                                        brush = Brush.verticalGradient(
                                            listOf(Color.Transparent, Color(0x44FF4D94), Color(0x88FFB7D5)),
                                            startY = tailTopY,
                                            endY = pieceY
                                        ),
                                        topLeft = Offset(blockX + cellSize * 0.1f, tailTopY),
                                        size = Size(cellSize * 0.8f, height)
                                    )
                                    val petalStep = (cellSize * 0.95f).coerceAtLeast(10f)
                                    var py = pieceY - petalStep * 0.4f
                                    var pIdx = 0
                                    while (py > tailTopY) {
                                        val ratio = ((py - tailTopY) / height).coerceIn(0f, 1f)
                                        val sway = sin(((timeMillis / 80f) + pIdx * 1.3f).toDouble()).toFloat() * cellSize * 0.45f
                                        val px = blockX + cellSize * 0.5f + sway
                                        val petalColor = if (pIdx % 2 == 0) Color(0xFFFFB7D5) else Color(0xFFFF4D94)
                                        drawOval(
                                            color = petalColor.copy(alpha = ratio * 0.95f),
                                            topLeft = Offset(px - cellSize * 0.28f, py - cellSize * 0.14f),
                                            size = Size(cellSize * 0.56f, cellSize * 0.28f)
                                        )
                                        drawLine(
                                            color = Color.White.copy(alpha = ratio * 0.8f),
                                            start = Offset(px - cellSize * 0.16f, py),
                                            end = Offset(px + cellSize * 0.16f, py),
                                            strokeWidth = 1.3f
                                        )
                                        py -= petalStep
                                        pIdx++
                                    }
                                }
                                2 -> {
                                    drawRect(
                                        brush = Brush.verticalGradient(
                                            listOf(Color.Transparent, Color(0x5500E5FF), Color(0xAAE0F7FA)),
                                            startY = tailTopY,
                                            endY = pieceY
                                        ),
                                        topLeft = Offset(blockX + cellSize * 0.1f, tailTopY),
                                        size = Size(cellSize * 0.8f, height)
                                    )
                                    val flakeStep = (cellSize * 1.45f).coerceAtLeast(14f)
                                    var fy = pieceY - flakeStep * 0.5f
                                    var fIdx = 0
                                    while (fy > tailTopY) {
                                        val ratio = ((fy - tailTopY) / height).coerceIn(0f, 1f)
                                        val fx = blockX + cellSize * (0.25f + 0.5f * ((fIdx * 37) % 10) / 10f)
                                        drawIceSnowflake(
                                            center = Offset(fx, fy),
                                            radius = cellSize * 0.34f,
                                            color = Color.White.copy(alpha = ratio * 0.95f),
                                            strokeWidth = 1.8f
                                        )
                                        fy -= flakeStep
                                        fIdx++
                                    }
                                }
                                else -> {
                                    val cx = blockX + cellSize / 2f
                                    drawLine(
                                        brush = Brush.verticalGradient(
                                            listOf(Color.Transparent, Color(0xAA00B0FF), Color(0xFF00F0FF)),
                                            startY = tailTopY,
                                            endY = pieceY
                                        ),
                                        start = Offset(cx, tailTopY),
                                        end = Offset(cx, pieceY),
                                        strokeWidth = cellSize * 0.34f
                                    )
                                    drawLine(
                                        color = Color.White.copy(alpha = 0.92f),
                                        start = Offset(cx, tailTopY + height * 0.15f),
                                        end = Offset(cx, pieceY),
                                        strokeWidth = 2.4f
                                    )
                                    val arrowStep = (cellSize * 1.55f).coerceAtLeast(15f)
                                    var ay = pieceY - arrowStep * 0.3f
                                    while (ay > tailTopY) {
                                        val ratio = ((ay - tailTopY) / height).coerceIn(0f, 1f)
                                        val head = Path().apply {
                                            moveTo(cx, ay + cellSize * 0.32f)
                                            lineTo(cx - cellSize * 0.34f, ay - cellSize * 0.18f)
                                            lineTo(cx, ay - cellSize * 0.04f)
                                            lineTo(cx + cellSize * 0.34f, ay - cellSize * 0.18f)
                                            close()
                                        }
                                        drawPath(head, color = Color(0xFF00E5FF).copy(alpha = ratio * 0.95f))
                                        drawPath(head, color = Color.White.copy(alpha = ratio * 0.9f), style = Stroke(width = 1.3f))
                                        ay -= arrowStep
                                    }
                                }
                            }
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

    if (state.blindRemainingSec > 0) {
        val cx = previewX + previewBoxWidth / 2f
        val cy = previewY + previewBoxHeight / 2f
        drawCircle(
            color = PowerUpType.BLIND_NEXT.accentColor.copy(alpha = 0.7f),
            radius = previewCellSize * 1.1f,
            center = Offset(cx, cy),
            style = Stroke(width = 3f)
        )
        drawLine(
            color = PowerUpType.BLIND_NEXT.accentColor,
            start = Offset(cx - previewCellSize, cy - previewCellSize),
            end = Offset(cx + previewCellSize, cy + previewCellSize),
            strokeWidth = 3f
        )
        return
    }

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

private fun DrawScope.drawMarioBackground(
    startX: Float,
    startY: Float,
    width: Float,
    height: Float,
    cellSize: Float,
    ambientProgress: Float
) {
    clipRect(left = startX, top = startY, right = startX + width, bottom = startY + height) {
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFF2979FF), Color(0xFF5CA9FF), Color(0xFF9AD8FF)),
                startY = startY,
                endY = startY + height
            ),
            topLeft = Offset(startX, startY),
            size = Size(width, height)
        )

        val cloudShift1 = ((ambientProgress * 1.15f) % 1.35f - 0.18f) * width
        val cloudShift2 = (((ambientProgress + 0.52f) * 0.9f) % 1.35f - 0.18f) * width
        drawPixelCloud(startX + cloudShift1, startY + height * 0.14f, width * 0.24f)
        drawPixelCloud(startX + cloudShift2, startY + height * 0.28f, width * 0.19f)

        val coinBob = sin(ambientProgress * 2f * PI.toFloat() * 4f) * 6f
        val coinPositions = listOf(
            Offset(startX + width * 0.22f, startY + height * 0.44f + coinBob),
            Offset(startX + width * 0.50f, startY + height * 0.36f - coinBob),
            Offset(startX + width * 0.76f, startY + height * 0.48f + coinBob)
        )
        coinPositions.forEachIndexed { idx, pos ->
            val spin = 0.45f + 0.55f * abs(cos((ambientProgress * 2f * PI.toFloat() * 4f + idx).toDouble()).toFloat())
            val cw = width * 0.045f * spin
            val ch = width * 0.06f
            drawOval(
                color = Color(0xFFFFD600).copy(alpha = 0.85f),
                topLeft = Offset(pos.x - cw / 2f, pos.y - ch / 2f),
                size = Size(cw, ch)
            )
            drawOval(
                color = Color(0xFFB26A00).copy(alpha = 0.75f),
                topLeft = Offset(pos.x - cw / 2f, pos.y - ch / 2f),
                size = Size(cw, ch),
                style = Stroke(width = 1.8f)
            )
        }

        val groundTop = startY + height - cellSize * 2f
        val hill1 = Path().apply {
            moveTo(startX - width * 0.08f, groundTop)
            quadraticTo(startX + width * 0.22f, groundTop - height * 0.22f, startX + width * 0.54f, groundTop)
            close()
        }
        drawPath(hill1, color = Color(0xFF1B8E3E))
        drawPath(hill1, color = Color(0xFF0E5A24), style = Stroke(width = 3f))

        val hill2 = Path().apply {
            moveTo(startX + width * 0.32f, groundTop)
            quadraticTo(startX + width * 0.62f, groundTop - height * 0.14f, startX + width * 0.92f, groundTop)
            close()
        }
        drawPath(hill2, color = Color(0xFF2EBE55))
        drawPath(hill2, color = Color(0xFF0E5A24), style = Stroke(width = 2.5f))

        val pipeWidth = width * 0.18f
        val pipeHeight = height * 0.15f
        val pipeX = startX + width * 0.74f
        val pipeY = groundTop - pipeHeight
        val rimH = pipeHeight * 0.24f
        drawRect(Color(0xFF00B248), Offset(pipeX + 4f, pipeY + rimH), Size(pipeWidth - 8f, pipeHeight - rimH))
        drawRect(Color(0xFF69F0AE).copy(alpha = 0.6f), Offset(pipeX + 10f, pipeY + rimH), Size(pipeWidth * 0.16f, pipeHeight - rimH))
        drawRect(Color(0xFF006024), Offset(pipeX + pipeWidth * 0.72f, pipeY + rimH), Size(pipeWidth * 0.18f, pipeHeight - rimH))
        drawRect(Color(0xFF0A2E14), Offset(pipeX + 4f, pipeY + rimH), Size(pipeWidth - 8f, pipeHeight - rimH), style = Stroke(2.5f))

        drawRect(Color(0xFF00C853), Offset(pipeX, pipeY), Size(pipeWidth, rimH))
        drawRect(Color(0xFF69F0AE).copy(alpha = 0.7f), Offset(pipeX + 7f, pipeY + 2f), Size(pipeWidth * 0.18f, rimH - 4f))
        drawRect(Color(0xFF0A2E14), Offset(pipeX, pipeY), Size(pipeWidth, rimH), style = Stroke(2.5f))

        drawRect(
            color = Color(0xFFC84C0C),
            topLeft = Offset(startX, groundTop),
            size = Size(width, height - (groundTop - startY))
        )
        val brickW = cellSize * 1.4f
        val brickH = cellSize
        for (rowIdx in 0..2) {
            val by = groundTop + rowIdx * brickH
            drawLine(Color(0xFF4A1900), Offset(startX, by), Offset(startX + width, by), strokeWidth = 2.2f)
            val offset = if (rowIdx % 2 == 1) brickW / 2f else 0f
            var bx = startX - offset
            while (bx < startX + width) {
                drawLine(Color(0xFF4A1900), Offset(bx, by), Offset(bx, by + brickH), strokeWidth = 2f)
                drawRect(Color(0xFFFFAB76).copy(alpha = 0.3f), Offset(bx + 2f, by + 2f), Size(brickW - 6f, 3f))
                bx += brickW
            }
        }

        drawRect(
            color = Color(0x52091834),
            topLeft = Offset(startX, startY),
            size = Size(width, height)
        )
    }
}

private fun DrawScope.drawPixelCloud(x: Float, y: Float, cloudWidth: Float) {
    val h = cloudWidth * 0.42f
    val cColor = Color.White.copy(alpha = 0.88f)
    val shadow = Color(0xFFD6EEFF).copy(alpha = 0.8f)
    drawRoundRect(cColor, Offset(x, y + h * 0.35f), Size(cloudWidth, h * 0.65f), CornerRadius(h * 0.32f, h * 0.32f))
    drawCircle(cColor, radius = h * 0.44f, center = Offset(x + cloudWidth * 0.34f, y + h * 0.42f))
    drawCircle(cColor, radius = h * 0.52f, center = Offset(x + cloudWidth * 0.62f, y + h * 0.35f))
    drawRoundRect(shadow, Offset(x + 4f, y + h * 0.78f), Size(cloudWidth - 8f, h * 0.2f), CornerRadius(6f, 6f))
}

private fun DrawScope.drawIceSnowflake(
    center: Offset,
    radius: Float,
    color: Color,
    strokeWidth: Float
) {
    for (i in 0 until 3) {
        val angle = (i * PI / 3.0).toFloat()
        val dx = cos(angle) * radius
        val dy = sin(angle) * radius
        drawLine(
            color = color,
            start = Offset(center.x - dx, center.y - dy),
            end = Offset(center.x + dx, center.y + dy),
            strokeWidth = strokeWidth
        )
    }
    drawCircle(color = color, radius = radius * 0.24f, center = center)
}

private fun DrawScope.drawQuincyCross(
    center: Offset,
    radius: Float,
    color: Color,
    alpha: Float
) {
    val cross = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + radius * 0.2f, center.y - radius * 0.2f)
        lineTo(center.x + radius, center.y)
        lineTo(center.x + radius * 0.2f, center.y + radius * 0.2f)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - radius * 0.2f, center.y + radius * 0.2f)
        lineTo(center.x - radius, center.y)
        lineTo(center.x - radius * 0.2f, center.y - radius * 0.2f)
        close()
    }
    drawPath(cross, color = color.copy(alpha = alpha * 0.85f))
    drawPath(cross, color = Color.White.copy(alpha = alpha), style = Stroke(width = 2f))
}

private fun DrawScope.drawBleachGetsugaBurst(
    startX: Float,
    startY: Float,
    boardWidth: Float,
    boardHeight: Float,
    center: Offset,
    progress: Float,
    fade: Float
) {
    val maxR = maxOf(boardWidth, boardHeight) * 0.9f
    for (i in 0 until 20) {
        val angle = (i.toFloat() / 20f) * 2f * PI.toFloat()
        val innerR = maxR * 0.45f * (1f - progress * 0.3f)
        drawLine(
            color = if (i % 2 == 0) Color(0xFFFF1744).copy(alpha = fade * 0.72f) else Color.White.copy(alpha = fade * 0.55f),
            start = Offset(center.x + cos(angle) * innerR, center.y + sin(angle) * innerR),
            end = Offset(center.x + cos(angle) * maxR * 1.15f, center.y + sin(angle) * maxR * 1.15f),
            strokeWidth = (if (i % 3 == 0) 4.5f else 2f) * fade
        )
    }

    val sweepOffset = (progress - 0.5f) * boardWidth * 0.85f
    val crescent = Path().apply {
        moveTo(startX + boardWidth * 0.08f + sweepOffset, startY + boardHeight * 0.82f)
        quadraticTo(
            center.x + boardWidth * 0.42f + sweepOffset,
            center.y,
            startX + boardWidth * 0.14f + sweepOffset,
            startY + boardHeight * 0.14f
        )
        quadraticTo(
            center.x + boardWidth * 0.14f + sweepOffset,
            center.y,
            startX + boardWidth * 0.08f + sweepOffset,
            startY + boardHeight * 0.82f
        )
        close()
    }
    drawPath(crescent, color = Color(0xFFFF1744).copy(alpha = fade * 0.95f), style = Stroke(width = 22f * fade))
    drawPath(crescent, color = Color(0xFF0A030E).copy(alpha = fade * 0.95f))
    drawPath(crescent, color = Color(0xFFFF5252).copy(alpha = fade), style = Stroke(width = 7f * fade))
    drawPath(crescent, color = Color.White.copy(alpha = fade * 0.85f), style = Stroke(width = 2.5f * fade))
}

private fun DrawScope.drawBleachSenbonzakuraBurst(
    boardWidth: Float,
    center: Offset,
    progress: Float,
    fade: Float
) {
    drawCircle(
        color = Color(0xFFFF6BA9).copy(alpha = fade * 0.45f),
        radius = boardWidth * 0.75f * progress,
        center = center,
        style = Stroke(width = 12f * fade)
    )
    for (i in 0 until 34) {
        val spiral = (i.toFloat() / 34f) * 4f * PI.toFloat() + progress * 3.4f
        val dist = boardWidth * (0.1f + 0.85f * progress) * (0.4f + 0.6f * ((i % 5) / 4f))
        val px = center.x + cos(spiral) * dist
        val py = center.y + sin(spiral) * dist
        val pColor = when (i % 3) {
            0 -> Color(0xFFFFB7D5)
            1 -> Color(0xFFFF4D94)
            else -> Color(0xFFFFE4F0)
        }
        drawOval(
            color = pColor.copy(alpha = fade),
            topLeft = Offset(px - 9f, py - 4.5f),
            size = Size(18f, 9f)
        )
        if (i % 3 == 0) {
            drawLine(
                color = Color.White.copy(alpha = fade * 0.95f),
                start = Offset(px - 8f, py - 3f),
                end = Offset(px + 8f, py + 3f),
                strokeWidth = 2f
            )
        }
    }
}

private fun DrawScope.drawBleachIceNovaBurst(
    boardWidth: Float,
    boardHeight: Float,
    center: Offset,
    progress: Float,
    fade: Float
) {
    val maxR = maxOf(boardWidth, boardHeight) * 0.72f
    drawCircle(
        color = Color(0xFF00E5FF).copy(alpha = fade * 0.85f),
        radius = maxR * progress,
        center = center,
        style = Stroke(width = 10f * fade)
    )
    drawCircle(
        color = Color(0xFFE0F7FA).copy(alpha = fade * 0.9f),
        radius = maxR * progress * 0.6f,
        center = center,
        style = Stroke(width = 5f * fade)
    )

    for (i in 0 until 6) {
        val angle = (i.toFloat() / 6f) * 2f * PI.toFloat() + progress * 0.35f
        val spearLen = maxR * 0.85f * progress
        val tipX = center.x + cos(angle) * spearLen
        val tipY = center.y + sin(angle) * spearLen
        drawLine(
            color = Color(0xFF00E5FF).copy(alpha = fade * 0.9f),
            start = center,
            end = Offset(tipX, tipY),
            strokeWidth = 8f * fade
        )
        drawLine(
            color = Color.White.copy(alpha = fade),
            start = center,
            end = Offset(tipX, tipY),
            strokeWidth = 3f * fade
        )
        drawIceSnowflake(
            center = Offset(tipX, tipY),
            radius = 16f * fade.coerceAtLeast(0.4f),
            color = Color.White.copy(alpha = fade),
            strokeWidth = 2.4f
        )
    }

    for (i in 0 until 12) {
        val angle = (i.toFloat() / 12f) * 2f * PI.toFloat() + 0.25f
        val dist = maxR * (0.3f + 0.55f * progress)
        drawIceSnowflake(
            center = Offset(center.x + cos(angle) * dist, center.y + sin(angle) * dist),
            radius = 10f,
            color = Color(0xFFB2EBF2).copy(alpha = fade),
            strokeWidth = 1.8f
        )
    }
}

private fun DrawScope.drawBleachQuincyBarrageBurst(
    startX: Float,
    startY: Float,
    boardWidth: Float,
    boardHeight: Float,
    center: Offset,
    progress: Float,
    fade: Float
) {
    drawCircle(
        color = Color(0xFF2979FF).copy(alpha = fade * 0.6f),
        radius = boardWidth * 0.45f * (0.4f + 0.6f * progress),
        center = center,
        style = Stroke(width = 6f * fade)
    )
    drawQuincyCross(
        center = center,
        radius = boardWidth * 0.28f * (0.5f + 0.5f * progress),
        color = Color(0xFF00E5FF),
        alpha = fade
    )

    for (i in 0 until 10) {
        val laneX = startX + boardWidth * ((i + 0.5f) / 10f)
        val travelY = startY + boardHeight * ((progress * 1.4f + (i % 3) * 0.14f).coerceAtMost(1.1f))
        val tailY = (travelY - boardHeight * 0.26f).coerceAtLeast(startY)
        drawLine(
            color = Color(0xFF00B0FF).copy(alpha = fade * 0.85f),
            start = Offset(laneX, tailY),
            end = Offset(laneX, travelY),
            strokeWidth = 6f * fade
        )
        drawLine(
            color = Color.White.copy(alpha = fade),
            start = Offset(laneX, tailY + 14f),
            end = Offset(laneX, travelY),
            strokeWidth = 2.4f * fade
        )
        val tip = Path().apply {
            moveTo(laneX, travelY + 12f)
            lineTo(laneX - 9f, travelY - 6f)
            lineTo(laneX, travelY)
            lineTo(laneX + 9f, travelY - 6f)
            close()
        }
        drawPath(tip, color = Color(0xFF00F0FF).copy(alpha = fade))
        drawPath(tip, color = Color.White.copy(alpha = fade), style = Stroke(width = 1.4f))
    }
}

private fun DrawScope.drawAnimeBackground(
    startX: Float,
    startY: Float,
    width: Float,
    height: Float,
    ambientProgress: Float
) {
    clipRect(left = startX, top = startY, right = startX + width, bottom = startY + height) {
        drawRect(
            brush = Brush.verticalGradient(
                listOf(
                    Color(0xFF070411),
                    Color(0xFF140928),
                    Color(0xFF2B0E3A),
                    Color(0xFF541436),
                    Color(0xFF210A1E)
                ),
                startY = startY,
                endY = startY + height
            ),
            topLeft = Offset(startX, startY),
            size = Size(width, height)
        )

        val moonCenter = Offset(startX + width * 0.25f, startY + height * 0.18f)
        val moonR = width * 0.125f
        drawCircle(Color(0x1C00E5FF), radius = moonR * 2.2f, center = moonCenter)
        drawCircle(Color(0x2EFF1744), radius = moonR * 1.55f, center = moonCenter)
        drawCircle(Color(0xFFEAF8FF), radius = moonR, center = moonCenter)
        drawCircle(
            color = Color(0xFF120824),
            radius = moonR * 0.88f,
            center = Offset(moonCenter.x + moonR * 0.36f, moonCenter.y - moonR * 0.18f)
        )

        val crossPulse = 0.45f + 0.55f * abs(sin((ambientProgress * 2f * PI.toFloat() * 2f).toDouble()).toFloat())
        drawQuincyCross(
            center = Offset(startX + width * 0.78f, startY + height * 0.14f),
            radius = width * 0.065f,
            color = Color(0xFF00E5FF),
            alpha = crossPulse * 0.65f
        )

        val shootPhase = (ambientProgress * 2.2f) % 1f
        if (shootPhase < 0.38f) {
            val t = shootPhase / 0.38f
            val sx = startX + width * (0.95f - t * 0.65f)
            val sy = startY + height * (0.08f + t * 0.22f)
            drawLine(
                brush = Brush.linearGradient(
                    listOf(Color(0xFFFF1744).copy(alpha = 0.85f * (1f - t)), Color.Transparent),
                    start = Offset(sx, sy),
                    end = Offset(sx + width * 0.24f, sy - height * 0.08f)
                ),
                start = Offset(sx, sy),
                end = Offset(sx + width * 0.24f, sy - height * 0.08f),
                strokeWidth = 4f
            )
            drawLine(
                color = Color.White.copy(alpha = 0.8f * (1f - t)),
                start = Offset(sx, sy),
                end = Offset(sx + width * 0.12f, sy - height * 0.04f),
                strokeWidth = 1.8f
            )
        }

        val roofColor = Color(0xFF12071F).copy(alpha = 0.92f)
        val baseY = startY + height
        drawRect(roofColor, Offset(startX, baseY - height * 0.08f), Size(width, height * 0.08f))
        val pagoda = Path().apply {
            moveTo(startX + width * 0.56f, baseY - height * 0.08f)
            lineTo(startX + width * 0.56f, baseY - height * 0.16f)
            lineTo(startX + width * 0.48f, baseY - height * 0.16f)
            quadraticTo(startX + width * 0.72f, baseY - height * 0.20f, startX + width * 0.96f, baseY - height * 0.16f)
            lineTo(startX + width * 0.88f, baseY - height * 0.16f)
            lineTo(startX + width * 0.88f, baseY - height * 0.08f)
            close()
        }
        drawPath(pagoda, color = roofColor)
        val topRoof = Path().apply {
            moveTo(startX + width * 0.54f, baseY - height * 0.20f)
            quadraticTo(startX + width * 0.72f, baseY - height * 0.26f, startX + width * 0.90f, baseY - height * 0.20f)
            lineTo(startX + width * 0.82f, baseY - height * 0.20f)
            lineTo(startX + width * 0.62f, baseY - height * 0.20f)
            close()
        }
        drawPath(topRoof, color = roofColor)
        drawRect(Color(0xFFFFB74D).copy(alpha = 0.6f), Offset(startX + width * 0.66f, baseY - height * 0.135f), Size(6f, 8f))
        drawRect(Color(0xFFFFB74D).copy(alpha = 0.6f), Offset(startX + width * 0.76f, baseY - height * 0.135f), Size(6f, 8f))

        for (i in 0 until 10) {
            val rx = startX + width * (((i * 0.137f) + sin((ambientProgress * 2f * PI.toFloat() + i).toDouble()).toFloat() * 0.03f) % 1f)
            val ry = startY + height * (1f - ((i * 0.19f + ambientProgress) % 1f))
            drawCircle(
                color = Color(0xFF00E5FF).copy(alpha = 0.45f),
                radius = if (i % 2 == 0) 3.2f else 2f,
                center = Offset(rx, ry)
            )
        }

        for (i in 0 until 14) {
            val seedX = ((i * 0.173f) % 1f)
            val seedY = ((i * 0.291f) % 1f)
            val driftY = (seedY + ambientProgress) % 1f
            val driftX = (seedX + ambientProgress * 0.48f + sin((ambientProgress * 2f * PI.toFloat() * 2f + i).toDouble()).toFloat() * 0.05f) % 1f
            val px = startX + width * (if (driftX < 0f) driftX + 1f else driftX)
            val py = startY + height * driftY
            val petalColor = if (i % 2 == 0) Color(0xFFFFB7D5) else Color(0xFFFF4D94)
            drawOval(
                color = petalColor.copy(alpha = 0.78f),
                topLeft = Offset(px - 6.5f, py - 3.5f),
                size = Size(13f, 7f)
            )
        }

        drawRect(
            color = Color(0x52080412),
            topLeft = Offset(startX, startY),
            size = Size(width, height)
        )
    }
}
