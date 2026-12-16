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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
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
import com.example.tetris.model.GameState
import com.example.tetris.model.GameStatus
import com.example.tetris.model.Locales
import com.example.tetris.model.MultiplayerState
import com.example.tetris.model.OpponentState
import com.example.tetris.model.PowerUpType
import com.example.tetris.model.RoomChatMessage
import com.example.tetris.model.SpectatorViewMode
import com.example.tetris.model.ThemeColors
import com.example.tetris.model.ThemeConfig
import com.example.tetris.ui.theme.NeonPalette
import com.example.tetris.viewmodel.TetrisViewModel
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun TetrisScreen(viewModel: TetrisViewModel, onExitApp: () -> Unit) {
    val state by viewModel.state.collectAsState()

    var showMenu by remember { mutableStateOf(false) }
    var showAchievements by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    var showChat by remember { mutableStateOf(false) }
    var showRoomPlayers by remember { mutableStateOf(false) }
    var showStartHint by rememberSaveable { mutableStateOf(true) }

    val openChat = {
        showChat = true
        viewModel.setChatDialogOpen(true)
    }
    val closeChat = {
        showChat = false
        viewModel.setChatDialogOpen(false)
    }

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

    val screenBackgroundModifier = when (state.theme) {
        AppTheme.MARIO -> Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0xFF1F66E5), Color(0xFF4BA3FF), Color(0xFF1D6E37)))
        )
        AppTheme.ANIME -> Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0xFF080512), Color(0xFF1A0B2B), Color(0xFF3B0E2A)))
        )
        else -> Modifier.fillMaxSize().background(themeColors.bg)
    }

    Box(modifier = screenBackgroundModifier) {
        Column(
            modifier = Modifier.fillMaxSize().safeDrawingPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(10.dp))
            ScoreHeader(
                score = state.score,
                level = state.level,
                highScore = state.highScore,
                theme = state.theme,
                language = state.language,
                themeColors = themeColors
            )

            if (state.multiplayerState == MultiplayerState.WAITING_FOR_OPPONENT && state.isLobbyMinimized) {
                Spacer(modifier = Modifier.height(6.dp))
                MinimizedLobbyPill(
                    roomCode = state.roomCode,
                    playerCount = state.lobbyPlayerCount,
                    maxPlayers = state.maxPlayers,
                    language = state.language,
                    onOpen = viewModel::reopenWaitingLobby
                )
            }

            if (isNetworkMatch && !state.isSpectating) {
                Spacer(modifier = Modifier.height(6.dp))
                OpponentsHudSection(
                    state = state,
                    themeColors = themeColors,
                    onSelectTarget = viewModel::selectOpponentTarget,
                    onOpenPlayersList = { showRoomPlayers = true }
                )

                ActiveEffectPillsRow(state = state)
            }

            Spacer(modifier = Modifier.height(8.dp))

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (isNetworkMatch && state.isSpectating) {
                    SpectatorArena(
                        opponents = state.opponents,
                        viewMode = state.spectatorViewMode,
                        spectatedUid = state.spectatedOpponentUid,
                        language = state.language,
                        themeColors = themeColors,
                        onChangeViewMode = viewModel::setSpectatorViewMode,
                        onSelectOpponent = viewModel::selectSpectatedOpponent,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    TetrisBoard(
                        state = state,
                        themeColors = themeColors,
                        onMoveLeft = viewModel::moveLeft,
                        onMoveRight = viewModel::moveRight,
                        onRotate = viewModel::rotate,
                        onHardDrop = viewModel::hardDrop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                ChatToastOverlay(
                    message = state.latestChatToast,
                    language = state.language,
                    onClick = openChat,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }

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
                        language = state.language,
                        isSingleWideButton = !isNetworkMatch && !state.hasSavedGame
                    )
                }

                when (state.status) {
                    GameStatus.START_SCREEN -> {
                        if (isNetworkMatch) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(18.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                LabeledActionButton(
                                    icon = Icons.Filled.PlayArrow,
                                    label = Locales.t("action_play", state.language),
                                    containerColor = Color(0xFF00C853),
                                    labelColor = themeColors.text
                                ) {
                                    showStartHint = false
                                    viewModel.startPvpRoundLocally()
                                }
                                Box {
                                    LabeledActionButton(
                                        icon = Icons.Rounded.ChatBubbleOutline,
                                        label = Locales.t("chat_title", state.language).substringBefore(" "),
                                        containerColor = NeonPalette.Violet,
                                        labelColor = themeColors.text
                                    ) {
                                        openChat()
                                    }
                                    if (state.unreadChatCount > 0) {
                                        UnreadBadgeDot(
                                            count = state.unreadChatCount,
                                            modifier = Modifier.align(Alignment.TopEnd)
                                        )
                                    }
                                }
                                LabeledActionButton(
                                    icon = Icons.Filled.Close,
                                    label = Locales.t("action_leave", state.language),
                                    containerColor = NeonPalette.Coral,
                                    labelColor = themeColors.text
                                ) {
                                    viewModel.requestLeaveMultiplayerMatch()
                                }
                            }
                        } else if (!state.hasSavedGame) {
                            WideActionButton(
                                icon = Icons.Filled.PlayArrow,
                                label = Locales.t("action_play", state.language),
                                containerColor = Color(0xFF00C853),
                                accentColor = NeonPalette.Lime,
                                width = 186.dp,
                                height = 52.dp
                            ) {
                                showStartHint = false
                                viewModel.startGame()
                            }
                        } else {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(22.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                LabeledActionButton(
                                    icon = Icons.Filled.PlayArrow,
                                    label = Locales.t("action_continue", state.language),
                                    containerColor = Color(0xFF00B8D4),
                                    labelColor = themeColors.text
                                ) {
                                    showStartHint = false
                                    viewModel.resumeSavedGame()
                                }
                                LabeledActionButton(
                                    icon = Icons.Filled.Refresh,
                                    label = Locales.t("action_new_game", state.language),
                                    containerColor = Color(0xFF00C853),
                                    labelColor = themeColors.text
                                ) {
                                    showStartHint = false
                                    viewModel.startGame()
                                }
                            }
                        }
                    }

                    GameStatus.PLAYING -> {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            if (isNetworkMatch) {
                                Box(modifier = Modifier.align(Alignment.CenterStart)) {
                                    ChatBadgeButton(
                                        unreadCount = state.unreadChatCount,
                                        iconTint = NeonPalette.Cyan,
                                        onClick = openChat
                                    )
                                }
                            }
                            Box(modifier = Modifier.align(Alignment.Center)) {
                                WideActionButton(
                                    icon = Icons.Filled.Pause,
                                    label = Locales.t("action_pause", state.language),
                                    containerColor = NeonPalette.CardSurfaceAlt,
                                    accentColor = NeonPalette.Cyan,
                                    contentColor = NeonPalette.TextPrimary,
                                    width = 176.dp,
                                    height = 46.dp
                                ) {
                                    viewModel.pauseGame()
                                }
                            }
                            Box(modifier = Modifier.align(Alignment.CenterEnd)) {
                                AnimatedSquareButton(
                                    icon = Icons.Filled.Settings,
                                    containerColor = Color.Transparent,
                                    iconColor = NeonPalette.Lime,
                                    size = 42,
                                    cornerRadius = 12.dp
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
                            if (isNetworkMatch) {
                                Box {
                                    LabeledActionButton(
                                        icon = Icons.Rounded.ChatBubbleOutline,
                                        label = Locales.t("chat_title", state.language).substringBefore(" "),
                                        containerColor = Color(0xFF7B1FA2),
                                        labelColor = themeColors.text
                                    ) {
                                        openChat()
                                    }
                                    if (state.unreadChatCount > 0) {
                                        UnreadBadgeDot(
                                            count = state.unreadChatCount,
                                            modifier = Modifier.align(Alignment.TopEnd)
                                        )
                                    }
                                }
                                LabeledActionButton(
                                    icon = Icons.Filled.Close,
                                    label = Locales.t("action_leave", state.language),
                                    containerColor = Color(0xFFD50000),
                                    labelColor = themeColors.text
                                ) {
                                    viewModel.requestLeaveMultiplayerMatch()
                                }
                            } else {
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
                    }

                    GameStatus.GAME_OVER -> {
                        val connectedOpponents = state.opponents.count { it.connected }
                        val canRematchInRoom = isNetworkMatch && state.opponents.count { it.alive && it.connected } <= 1
                        val isAloneInRoom = isNetworkMatch && connectedOpponents == 0
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isNetworkMatch) {
                                if (isAloneInRoom) {
                                    LabeledActionButton(
                                        icon = Icons.Rounded.PersonAdd,
                                        label = Locales.t("invite_same_room", state.language),
                                        containerColor = Color(0xFF00C853),
                                        labelColor = themeColors.text
                                    ) {
                                        viewModel.reopenRoomForInvite { errKey ->
                                            Toast.makeText(context, Locales.t(errKey, state.language), Toast.LENGTH_LONG).show()
                                        }
                                    }
                                } else if (canRematchInRoom) {
                                    LabeledActionButton(
                                        icon = Icons.Filled.Refresh,
                                        label = Locales.t("rematch_new_game", state.language),
                                        containerColor = Color(0xFF00C853),
                                        labelColor = themeColors.text
                                    ) {
                                        viewModel.requestRematchInRoom { errKey ->
                                            Toast.makeText(context, Locales.t(errKey, state.language), Toast.LENGTH_LONG).show()
                                        }
                                    }
                                    LabeledActionButton(
                                        icon = Icons.Rounded.PersonAdd,
                                        label = Locales.t("invite_same_room", state.language),
                                        containerColor = Color(0xFF8E24AA),
                                        labelColor = themeColors.text
                                    ) {
                                        viewModel.reopenRoomForInvite { errKey ->
                                            Toast.makeText(context, Locales.t(errKey, state.language), Toast.LENGTH_LONG).show()
                                        }
                                    }
                                }
                                if (state.opponents.isNotEmpty() && !isAloneInRoom) {
                                    if (state.isSpectating) {
                                        LabeledActionButton(
                                            icon = Icons.Rounded.GridView,
                                            label = Locales.t(
                                                if (state.spectatorViewMode == SpectatorViewMode.SINGLE) "spectate_all" else "spectate_single",
                                                state.language
                                            ),
                                            containerColor = Color(0xFF00ACC1),
                                            labelColor = themeColors.text
                                        ) {
                                            val nextMode = if (state.spectatorViewMode == SpectatorViewMode.SINGLE) {
                                                SpectatorViewMode.ALL
                                            } else {
                                                SpectatorViewMode.SINGLE
                                            }
                                            viewModel.setSpectatorViewMode(nextMode)
                                        }
                                    } else {
                                        LabeledActionButton(
                                            icon = Icons.Rounded.Visibility,
                                            label = Locales.t("spectate_watch", state.language),
                                            containerColor = Color(0xFF00ACC1),
                                            labelColor = themeColors.text
                                        ) {
                                            viewModel.enterSpectatorMode()
                                        }
                                    }
                                }
                                Box {
                                    LabeledActionButton(
                                        icon = Icons.Rounded.ChatBubbleOutline,
                                        label = Locales.t("chat_title", state.language).substringBefore(" "),
                                        containerColor = Color(0xFF7B1FA2),
                                        labelColor = themeColors.text
                                    ) {
                                        openChat()
                                    }
                                    if (state.unreadChatCount > 0) {
                                        UnreadBadgeDot(
                                            count = state.unreadChatCount,
                                            modifier = Modifier.align(Alignment.TopEnd)
                                        )
                                    }
                                }
                                LabeledActionButton(
                                    icon = Icons.Filled.Home,
                                    label = Locales.t("action_menu", state.language),
                                    containerColor = Color(0xFF00BFFF),
                                    labelColor = themeColors.text
                                ) {
                                    viewModel.requestLeaveMultiplayerMatch()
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
        isHost = state.isHost,
        isLobbyMinimized = state.isLobbyMinimized,
        lobbyPlayerCount = state.lobbyPlayerCount,
        maxPlayers = state.maxPlayers,
        powerUpsEnabled = state.powerUpsEnabled,
        lobbyMembers = state.lobbyMembers,
        roomLoadingType = state.roomLoadingType,
        savedNickname = state.playerNickname,
        language = state.language,
        onCreateRoom = { maxP, powerUps, nickname ->
            viewModel.createMultiplayerRoom(maxP, powerUps, nickname) { errKey ->
                Toast.makeText(context, Locales.t(errKey, state.language), Toast.LENGTH_LONG).show()
            }
        },
        onJoinRoom = { code, nickname ->
            viewModel.joinMultiplayerRoom(code, nickname) { errKey ->
                Toast.makeText(context, Locales.t(errKey, state.language), Toast.LENGTH_LONG).show()
            }
        },
        onStartNow = viewModel::startWaitingLobbyNow,
        onMinimizeLobby = viewModel::minimizeWaitingLobby,
        onRequestCloseLobby = viewModel::requestCloseWaitingLobby,
        onCancelChoosing = viewModel::cancelMultiplayerMenu
    )

    if (showRoomPlayers && isNetworkMatch) {
        RoomPlayersDialog(
            state = state,
            onSelectTarget = viewModel::selectOpponentTarget,
            onDismiss = { showRoomPlayers = false }
        )
    }

    if (state.showCloseLobbyConfirmDialog) {
        CloseLobbyConfirmDialog(
            language = state.language,
            onStay = viewModel::cancelCloseWaitingLobby,
            onConfirmClose = viewModel::confirmCloseWaitingLobby
        )
    }

    if (showChat && isNetworkMatch) {
        RoomChatDialog(
            messages = state.chatMessages,
            draft = state.chatDraft,
            language = state.language,
            onDraftChange = viewModel::updateChatDraft,
            onSendMessage = { text, clearDraft -> viewModel.sendRoomChatMessage(text, clearDraft) },
            onDismiss = closeChat
        )
    }

    if (showHistory) {
        HistoryDialog(
            entries = state.gameHistory,
            language = state.language,
            onClearHistory = viewModel::clearGameHistory,
            onDismiss = { showHistory = false }
        )
    }

    if (state.showLeavePvpDialog) {
        LeavePvpRoomDialog(
            language = state.language,
            onStay = viewModel::cancelLeaveMultiplayerMatch,
            onConfirmLeave = viewModel::confirmLeaveMultiplayerMatch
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
    theme: AppTheme,
    language: AppLanguage,
    themeColors: ThemeColors
) {
    val isLight = theme == AppTheme.RETRO
    val cardBg = if (isLight) Color(0x14000000) else NeonPalette.CardSurface.copy(alpha = 0.78f)
    val labelColor = if (isLight) Color(0xFF555555) else NeonPalette.TextSecondary

    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ScoreStatTile(
            label = Locales.t("score", language),
            value = "$score",
            accentColor = NeonPalette.Cyan,
            valueColor = themeColors.text,
            labelColor = labelColor,
            cardBg = cardBg,
            modifier = Modifier.weight(1f)
        )
        ScoreStatTile(
            label = Locales.t("level", language),
            value = "$level",
            accentColor = NeonPalette.Magenta,
            valueColor = NeonPalette.Cyan,
            labelColor = labelColor,
            cardBg = cardBg,
            modifier = Modifier.weight(0.85f)
        )
        ScoreStatTile(
            label = Locales.t("record", language),
            value = "$highScore",
            accentColor = NeonPalette.Gold,
            valueColor = NeonPalette.Gold,
            labelColor = labelColor,
            cardBg = cardBg,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ScoreStatTile(
    label: String,
    value: String,
    accentColor: Color,
    valueColor: Color,
    labelColor: Color,
    cardBg: Color,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(shape)
            .background(cardBg)
            .border(1.1.dp, accentColor.copy(alpha = 0.55f), shape)
            .padding(horizontal = 8.dp, vertical = 5.dp)
    ) {
        Text(
            text = label,
            color = labelColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp
        )
        Text(
            text = value,
            color = valueColor,
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun OpponentsHudSection(
    state: GameState,
    themeColors: ThemeColors,
    onSelectTarget: (String) -> Unit,
    onOpenPlayersList: () -> Unit
) {
    val opponents = state.opponents
    val language = state.language
    val connectedTotal = opponents.count { it.connected } + 1

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        RoomRosterStrip(
            state = state,
            onOpenPlayersList = onOpenPlayersList
        )

        if (opponents.size <= 1) {
            val opp = opponents.firstOrNull() ?: OpponentState()
            val shape = RoundedCornerShape(13.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(NeonPalette.CardSurface.copy(alpha = 0.86f))
                    .border(1.2.dp, NeonPalette.Magenta.copy(alpha = 0.55f), shape)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OpponentMiniBoard(
                        opponent = opp,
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
                                    .background(if (opp.connected && opp.alive) NeonPalette.Green else NeonPalette.Coral)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = opp.displayName(language),
                                color = NeonPalette.TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            if (opp.shields > 0) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = "🛡×${opp.shields}", color = PowerUpType.SHIELD.accentColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Text(
                            text = "${opp.score}",
                            color = NeonPalette.Cyan,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "${Locales.t("lines", language)}: ${opp.linesCleared}",
                            color = NeonPalette.TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (state.pendingGarbage > 0) {
                        IncomingGarbageChip(state.pendingGarbage, language)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        RoomPlayersCountChip(
                            connected = connectedTotal,
                            maxPlayers = state.maxPlayers,
                            onClick = onOpenPlayersList
                        )
                        CopyRoomCodeChip(roomCode = state.roomCode, language = language)
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                opponents.forEach { opp ->
                    val isTargeted = opp.uid == state.selectedTargetUid && opp.alive && opp.connected
                    val tileShape = RoundedCornerShape(11.dp)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .clip(tileShape)
                            .background(NeonPalette.CardSurface.copy(alpha = 0.86f))
                            .border(
                                width = if (isTargeted) 2.dp else 1.dp,
                                color = if (isTargeted) NeonPalette.Coral else NeonPalette.BorderMuted,
                                shape = tileShape
                            )
                            .clickable(enabled = opp.alive && opp.connected) { onSelectTarget(opp.uid) }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    ) {
                        OpponentMiniBoard(
                            opponent = opp,
                            themeColors = themeColors,
                            modifier = Modifier.size(width = 26.dp, height = 39.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = opp.displayName(language),
                                    color = if (opp.alive && opp.connected) NeonPalette.Green else NeonPalette.Coral,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (isTargeted) {
                                    Text(text = " 🎯", fontSize = 9.sp)
                                } else if (opp.shields > 0) {
                                    Text(text = " 🛡", fontSize = 9.sp)
                                }
                            }
                            Text(
                                text = "${opp.score}",
                                color = NeonPalette.TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    RoomPlayersCountChip(
                        connected = connectedTotal,
                        maxPlayers = state.maxPlayers,
                        onClick = onOpenPlayersList
                    )
                    CopyRoomCodeChip(roomCode = state.roomCode, language = language)
                }
                if (state.pendingGarbage > 0) {
                    IncomingGarbageChip(state.pendingGarbage, language)
                }
            }
        }
    }
}

@Composable
private fun RoomRosterStrip(
    state: GameState,
    onOpenPlayersList: () -> Unit
) {
    val lang = state.language
    val myName = state.playerNickname.ifBlank { "${Locales.t("player_short", lang)}${state.mySlot}" }
    val iAmAlive = state.status != GameStatus.GAME_OVER

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
    ) {
        RosterChip(
            slot = state.mySlot,
            name = "$myName (${Locales.t("you", lang)})",
            alive = iAmAlive,
            connected = true,
            isMe = true,
            onClick = onOpenPlayersList
        )
        state.opponents.sortedBy { it.slot }.forEach { opp ->
            RosterChip(
                slot = opp.slot,
                name = opp.displayName(lang),
                alive = opp.alive,
                connected = opp.connected,
                isMe = false,
                onClick = onOpenPlayersList
            )
        }
    }
}

@Composable
private fun RosterChip(
    slot: Int,
    name: String,
    alive: Boolean,
    connected: Boolean,
    isMe: Boolean,
    onClick: () -> Unit
) {
    val slotColor = NeonPalette.slotColor(slot)
    val dotColor = when {
        !connected -> NeonPalette.TextSecondary
        !alive -> NeonPalette.Coral
        else -> NeonPalette.Green
    }
    val shape = RoundedCornerShape(9.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(shape)
            .background(if (isMe) slotColor.copy(alpha = 0.2f) else NeonPalette.InputBg.copy(alpha = 0.85f))
            .border(1.dp, if (isMe) slotColor else NeonPalette.BorderMuted, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = name,
            color = if (isMe) slotColor else NeonPalette.TextPrimary,
            fontSize = 11.sp,
            fontWeight = if (isMe) FontWeight.ExtraBold else FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun RoomPlayersCountChip(
    connected: Int,
    maxPlayers: Int,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(8.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(shape)
            .background(NeonPalette.Violet.copy(alpha = 0.24f))
            .border(1.dp, NeonPalette.Violet, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Groups,
            contentDescription = null,
            tint = NeonPalette.Magenta,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = "$connected/$maxPlayers",
            color = NeonPalette.TextPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

@Composable
private fun CopyRoomCodeChip(roomCode: String, language: AppLanguage) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0x2800BFFF))
            .border(1.dp, Color(0x8800BFFF), RoundedCornerShape(8.dp))
            .clickable {
                clipboard.setText(AnnotatedString(roomCode))
                Toast.makeText(context, Locales.t("code_copied", language), Toast.LENGTH_SHORT).show()
            }
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.ContentCopy,
            contentDescription = Locales.t("copy_code", language),
            tint = Color(0xFF00BFFF),
            modifier = Modifier.size(13.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = roomCode,
            color = Color(0xFF00BFFF),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.5.sp
        )
    }
}

@Composable
private fun IncomingGarbageChip(pendingGarbage: Int, language: AppLanguage) {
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
}

@Composable
private fun ActiveEffectPillsRow(state: GameState) {
    val pills = buildList {
        if (state.shields > 0) add(Triple("🛡", "×${state.shields}", PowerUpType.SHIELD.accentColor))
        if (state.boardSwapRemainingSec > 0) add(Triple("⇄", "${state.boardSwapRemainingSec}s", PowerUpType.BOARD_SWAP.accentColor))
        if (state.slowMoRemainingSec > 0) add(Triple("❄", "${state.slowMoRemainingSec}s", PowerUpType.SLOW_MO.accentColor))
        if (state.turboRemainingSec > 0) add(Triple("⚡", "${state.turboRemainingSec}s", PowerUpType.TURBO_CURSE.accentColor))
        if (state.chaosSpinRemainingSec > 0) add(Triple("🌀", "${state.chaosSpinRemainingSec}s", PowerUpType.CHAOS_SPIN.accentColor))
        if (state.blindRemainingSec > 0) add(Triple("👁", "${state.blindRemainingSec}s", PowerUpType.BLIND_NEXT.accentColor))
    }
    if (pills.isEmpty()) return

    Spacer(modifier = Modifier.height(6.dp))
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .horizontalScroll(rememberScrollState())
    ) {
        pills.forEach { (badge, value, color) ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(color.copy(alpha = 0.2f))
                    .border(1.dp, color, RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(text = "$badge $value", color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ChatBadgeButton(
    unreadCount: Int,
    iconTint: Color,
    onClick: () -> Unit
) {
    Box {
        AnimatedSquareButton(
            icon = Icons.Rounded.ChatBubbleOutline,
            containerColor = Color.Transparent,
            iconColor = iconTint,
            size = 42,
            cornerRadius = 12.dp,
            onClick = onClick
        )
        if (unreadCount > 0) {
            UnreadBadgeDot(
                count = unreadCount,
                modifier = Modifier.align(Alignment.TopEnd)
            )
        }
    }
}

@Composable
private fun UnreadBadgeDot(count: Int, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(18.dp)
            .clip(CircleShape)
            .background(Color(0xFFFF1744))
    ) {
        Text(
            text = if (count > 9) "9+" else "$count",
            color = Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun ChatToastOverlay(
    message: RoomChatMessage?,
    language: AppLanguage,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        AnimatedVisibility(
            visible = message != null,
            enter = fadeIn(tween(180)) + slideInVertically(initialOffsetY = { it / 2 }),
            exit = fadeOut(tween(200)) + slideOutVertically(targetOffsetY = { it / 2 })
        ) {
            message?.let { msg ->
                val displayName = msg.senderName.ifBlank { "${Locales.t("player_short", language)}${msg.senderSlot}" }
                val sender = if (msg.senderAlive) "💬 $displayName" else "👻 $displayName"
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black.copy(alpha = 0.78f))
                        .border(1.dp, Color(0x8000E5FF), RoundedCornerShape(14.dp))
                        .clickable(onClick = onClick)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "$sender: ",
                        color = if (msg.senderAlive) Color(0xFF00E5FF) else Color(0xFFCE93D8),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = msg.text,
                        color = Color.White,
                        fontSize = 12.sp,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun MinimizedLobbyPill(
    roomCode: String,
    playerCount: Int,
    maxPlayers: Int,
    language: AppLanguage,
    onOpen: () -> Unit
) {
    val shape = RoundedCornerShape(13.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(NeonPalette.Violet, NeonPalette.Magenta)))
            .border(1.3.dp, NeonPalette.Cyan, shape)
            .clickable(onClick = onOpen)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "⚡ ${Locales.t("lobby_pill_open", language)} $roomCode  •  $playerCount/$maxPlayers",
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.ExtraBold
        )
        Text(
            text = "▲",
            color = NeonPalette.Cyan,
            fontSize = 12.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

@Composable
private fun StartHintBubble(
    visible: Boolean,
    theme: AppTheme,
    language: AppLanguage,
    isSingleWideButton: Boolean = false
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
            .padding(bottom = if (isSingleWideButton) 66.dp else 80.dp)
            .offset(y = (-offsetY).dp)
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(500)) + slideInVertically(initialOffsetY = { 20 }),
            exit = fadeOut(tween(300)) + slideOutVertically(targetOffsetY = { 20 })
        ) {
            val isLightTheme = theme == AppTheme.RETRO
            val bubbleColor = if (isLightTheme) Color.White else NeonPalette.DialogTop
            val textColor = if (isLightTheme) Color.Black else NeonPalette.TextPrimary
            val borderColor = if (isLightTheme) NeonPalette.Magenta else NeonPalette.Lime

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
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}
