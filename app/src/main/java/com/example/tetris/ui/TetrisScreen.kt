package com.example.tetris.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.rounded.People
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tetris.model.AppLanguage
import com.example.tetris.model.AppTheme
import com.example.tetris.model.GameStatus
import com.example.tetris.model.Locales
import com.example.tetris.model.MultiplayerState
import com.example.tetris.model.OpponentState
import com.example.tetris.model.ThemeColors
import com.example.tetris.model.ThemeConfig
import com.example.tetris.viewmodel.TetrisViewModel
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun TetrisScreen(viewModel: TetrisViewModel, onExitApp: () -> Unit) {
    val state by viewModel.state.collectAsState()

    var showMenu by remember { mutableStateOf(false) }
    var showAchievements by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    var showStartHint by rememberSaveable { mutableStateOf(true) }

    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val themeColors = ThemeConfig.getColors(state.theme)
    val isNetworkMatch = state.multiplayerState == MultiplayerState.PLAYING_NETWORK
    val showNavBar = state.status != GameStatus.PLAYING

    BackHandler { viewModel.onBackPressed(onExitApp) }

    LaunchedEffect(state.clearingLines) {
        if (state.clearingLines.isNotEmpty()) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            delay(150.milliseconds)
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    LaunchedEffect(state.piecesPlaced) {
        if (state.piecesPlaced > 0 && !state.isHardDropping && state.clearingLines.isEmpty()) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(themeColors.bg)) {
        Column(
            modifier = Modifier.fillMaxSize().safeDrawingPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(10.dp))
            ScoreHeader(
                score = state.score,
                level = state.level,
                highScore = state.highScore,
                language = state.language,
                themeColors = themeColors
            )

            if (isNetworkMatch) {
                Spacer(modifier = Modifier.height(8.dp))
                OpponentHudBar(
                    opponent = state.opponent,
                    pendingGarbage = state.pendingGarbage,
                    roomCode = state.roomCode,
                    language = state.language,
                    themeColors = themeColors
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            TetrisBoard(
                state = state,
                themeColors = themeColors,
                onMoveLeft = viewModel::moveLeft,
                onMoveRight = viewModel::moveRight,
                onRotate = viewModel::rotate,
                onHardDrop = viewModel::hardDrop,
                modifier = Modifier.weight(1f).fillMaxWidth()
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                if (state.status == GameStatus.START_SCREEN) {
                    StartHintBubble(
                        visible = showStartHint,
                        theme = state.theme,
                        language = state.language
                    )
                }

                when (state.status) {
                    GameStatus.START_SCREEN -> {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(24.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (state.hasSavedGame) {
                                LabeledActionButton(
                                    icon = Icons.Filled.PlayArrow,
                                    label = Locales.t("action_continue", state.language),
                                    containerColor = Color(0xFF00BFFF),
                                    labelColor = themeColors.text
                                ) {
                                    showStartHint = false
                                    viewModel.resumeSavedGame()
                                }
                            }
                            LabeledActionButton(
                                icon = if (state.hasSavedGame) Icons.Filled.Refresh else Icons.Filled.PlayArrow,
                                label = Locales.t(if (state.hasSavedGame) "action_new_game" else "action_play", state.language),
                                containerColor = Color(0xFF00C853),
                                labelColor = themeColors.text
                            ) {
                                showStartHint = false
                                viewModel.startGame()
                            }
                        }
                    }

                    GameStatus.PLAYING -> {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalArrangement = Arrangement.spacedBy(20.dp)
                            ) {
                                if (isNetworkMatch) {
                                    LabeledActionButton(
                                        icon = Icons.Filled.Close,
                                        label = Locales.t("action_leave", state.language),
                                        containerColor = Color(0xFFD50000),
                                        labelColor = themeColors.text,
                                        size = 48
                                    ) {
                                        viewModel.leaveMultiplayerMatch()
                                    }
                                } else {
                                    LabeledActionButton(
                                        icon = Icons.Filled.Pause,
                                        label = Locales.t("action_pause", state.language),
                                        containerColor = Color(0xFF424242),
                                        labelColor = themeColors.text,
                                        size = 48
                                    ) {
                                        viewModel.pauseGame()
                                    }
                                }
                            }
                            Box(modifier = Modifier.align(Alignment.CenterEnd)) {
                                AnimatedCircleButton(
                                    icon = Icons.Filled.Settings,
                                    containerColor = Color.Transparent,
                                    iconColor = themeColors.text.copy(alpha = 0.8f),
                                    size = 44
                                ) {
                                    showMenu = true
                                }
                            }
                        }
                    }

                    GameStatus.PAUSED -> {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(22.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LabeledActionButton(
                                icon = Icons.Filled.PlayArrow,
                                label = Locales.t("action_resume", state.language),
                                containerColor = Color(0xFF00C853),
                                labelColor = themeColors.text
                            ) {
                                viewModel.resumeGame()
                            }
                            LabeledActionButton(
                                icon = Icons.Filled.Save,
                                label = Locales.t("action_save", state.language),
                                containerColor = Color(0xFF00BFFF),
                                labelColor = themeColors.text
                            ) {
                                viewModel.saveCurrentGame()
                                Toast.makeText(
                                    context,
                                    Locales.t("game_saved", state.language),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                            LabeledActionButton(
                                icon = Icons.Filled.Refresh,
                                label = Locales.t("action_restart", state.language),
                                containerColor = Color(0xFFD50000),
                                labelColor = themeColors.text
                            ) {
                                viewModel.restartGame()
                            }
                        }
                    }

                    GameStatus.GAME_OVER -> {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(22.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isNetworkMatch) {
                                LabeledActionButton(
                                    icon = Icons.Rounded.People,
                                    label = Locales.t("nav_pvp", state.language),
                                    containerColor = Color(0xFF9C27B0),
                                    labelColor = themeColors.text
                                ) {
                                    viewModel.openMultiplayerMenu()
                                }
                                LabeledActionButton(
                                    icon = Icons.Filled.Home,
                                    label = Locales.t("action_menu", state.language),
                                    containerColor = Color(0xFF00BFFF),
                                    labelColor = themeColors.text
                                ) {
                                    viewModel.leaveMultiplayerMatch()
                                }
                            } else {
                                LabeledActionButton(
                                    icon = Icons.Filled.Refresh,
                                    label = Locales.t("action_restart", state.language),
                                    containerColor = Color(0xFF00C853),
                                    labelColor = themeColors.text
                                ) {
                                    viewModel.restartGame()
                                }
                                LabeledActionButton(
                                    icon = Icons.Filled.Home,
                                    label = Locales.t("action_menu", state.language),
                                    containerColor = Color(0xFF00BFFF),
                                    labelColor = themeColors.text
                                ) {
                                    viewModel.returnToMainMenu()
                                }
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = showNavBar,
                enter = fadeIn(tween(180)) + expandVertically(),
                exit = fadeOut(tween(150)) + shrinkVertically()
            ) {
                AdaptiveBottomNavBar(
                    theme = state.theme,
                    language = state.language,
                    isHomeActive = state.status == GameStatus.START_SCREEN && state.multiplayerState == MultiplayerState.INACTIVE,
                    isPvpActive = state.multiplayerState != MultiplayerState.INACTIVE,
                    onMenuClick = viewModel::returnToMainMenu,
                    onPvpClick = {
                        showStartHint = false
                        viewModel.openMultiplayerMenu()
                    },
                    onHistoryClick = { showHistory = true },
                    onAchievementsClick = { showAchievements = true },
                    onSettingsClick = { showMenu = true }
                )
            }
        }

        AchievementNotification(
            achievement = state.notificationAchievement,
            lang = state.language,
            onClear = viewModel::clearNotification,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .safeDrawingPadding()
                .padding(top = 16.dp)
        )
    }

    MultiplayerDialogs(
        multiplayerState = state.multiplayerState,
        roomCode = state.roomCode,
        language = state.language,
        onCreateRoom = {
            viewModel.createMultiplayerRoom { errKey ->
                Toast.makeText(context, Locales.t(errKey, state.language), Toast.LENGTH_LONG).show()
            }
        },
        onJoinRoom = { code ->
            viewModel.joinMultiplayerRoom(code) { errKey ->
                Toast.makeText(context, Locales.t(errKey, state.language), Toast.LENGTH_LONG).show()
            }
        },
        onCancel = viewModel::cancelMultiplayerMenu
    )

    if (showHistory) {
        HistoryDialog(
            entries = state.gameHistory,
            language = state.language,
            onClearHistory = viewModel::clearGameHistory,
            onDismiss = { showHistory = false }
        )
    }

    if (state.showExitDialog) {
        ExitGameDialog(
            language = state.language,
            onDismiss = viewModel::cancelExit,
            onSaveAndExit = { viewModel.saveAndExit(onExitApp) },
            onExitWithoutSaving = { viewModel.exitWithoutSaving(onExitApp) }
        )
    }

    if (showAchievements) {
        AchievementsDialog(
            achievements = state.achievements,
            language = state.language,
            onDismiss = { showAchievements = false }
        )
    }

    if (showMenu) {
        SettingsDialog(
            volume = state.volume,
            theme = state.theme,
            language = state.language,
            onVolumeChange = viewModel::setVolume,
            onThemeChange = viewModel::setTheme,
            onLanguageChange = viewModel::setLanguage,
            onDismiss = { showMenu = false }
        )
    }
}

@Composable
private fun ScoreHeader(
    score: Int,
    level: Int,
    highScore: Int,
    language: AppLanguage,
    themeColors: ThemeColors
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(Locales.t("score", language), color = Color.Gray, fontSize = 12.sp)
            Text("$score", color = themeColors.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(Locales.t("level", language), color = Color.Gray, fontSize = 12.sp)
            Text("$level", color = Color(0xFF00BFFF), fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(Locales.t("record", language), color = Color.Gray, fontSize = 12.sp)
            Text("$highScore", color = Color(0xFFFFD700), fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun OpponentHudBar(
    opponent: OpponentState,
    pendingGarbage: Int,
    roomCode: String,
    language: AppLanguage,
    themeColors: ThemeColors
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Black.copy(alpha = 0.25f))
            .border(1.dp, themeColors.grid, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OpponentMiniBoard(
                grid = opponent.grid,
                themeColors = themeColors,
                modifier = Modifier.size(width = 34.dp, height = 51.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (opponent.connected && opponent.alive) Color(0xFF00E676) else Color(0xFFFF5252))
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = Locales.t("opponent", language),
                        color = Color.Gray,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text(
                    text = "${opponent.score}",
                    color = themeColors.text,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${Locales.t("lines", language)}: ${opponent.linesCleared}",
                    color = Color.Gray,
                    fontSize = 11.sp
                )
            }
        }

        Column(horizontalAlignment = Alignment.End) {
            if (pendingGarbage > 0) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFFFF1744))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "${Locales.t("incoming", language)} +$pendingGarbage",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
            }
            Text(
                text = roomCode,
                color = Color(0xFF00BFFF),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp
            )
        }
    }
}

@Composable
private fun StartHintBubble(
    visible: Boolean,
    theme: AppTheme,
    language: AppLanguage
) {
    val bounceTransition = rememberInfiniteTransition(label = "bounce")
    val offsetY by bounceTransition.animateFloat(
        initialValue = 0f,
        targetValue = 10f,
        animationSpec = infiniteRepeatable(tween(800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "bounceAnim"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .padding(bottom = 78.dp)
            .offset(y = (-offsetY).dp)
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(500)) + slideInVertically(initialOffsetY = { 20 }),
            exit = fadeOut(tween(300)) + slideOutVertically(targetOffsetY = { 20 })
        ) {
            val isLightTheme = theme == AppTheme.RETRO || theme == AppTheme.MINIMAL
            val bubbleColor = if (isLightTheme) Color.White else Color(0x80222222)
            val textColor = if (isLightTheme) Color.Black else Color.White
            val borderColor = if (isLightTheme) Color.Black else Color(0xFF00C853)

            Box(
                modifier = Modifier
                    .clip(SpeechBubbleShape())
                    .background(bubbleColor)
                    .border(2.dp, borderColor, SpeechBubbleShape())
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 14.dp)
            ) {
                Text(
                    text = Locales.t("tap_to_start", language),
                    color = textColor,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
