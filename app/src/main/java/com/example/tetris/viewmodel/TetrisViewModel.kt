package com.example.tetris.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.tetris.audio.SoundManager
import com.example.tetris.data.LobbyUpdate
import com.example.tetris.data.LocalPlayerSyncPayload
import com.example.tetris.data.MatchSession
import com.example.tetris.data.MultiplayerRepository
import com.example.tetris.data.OpponentSnapshot
import com.example.tetris.data.SavedGameData
import com.example.tetris.data.SettingsStore
import com.example.tetris.domain.TetrisEngine
import com.example.tetris.model.AppLanguage
import com.example.tetris.model.AppTheme
import com.example.tetris.model.BoardCell
import com.example.tetris.model.BoardEffectPulse
import com.example.tetris.model.GameConfig
import com.example.tetris.model.GameHistoryCodec
import com.example.tetris.model.GameHistoryEntry
import com.example.tetris.model.GameMode
import com.example.tetris.model.GameState
import com.example.tetris.model.GameStatus
import com.example.tetris.model.Locales
import com.example.tetris.model.MatchOutcome
import com.example.tetris.model.MultiplayerResult
import com.example.tetris.model.MultiplayerState
import com.example.tetris.model.OpponentState
import com.example.tetris.model.PiecePowerUp
import com.example.tetris.model.PowerUpBannerState
import com.example.tetris.model.PowerUpCategory
import com.example.tetris.model.PowerUpType
import com.example.tetris.model.RoomChatMessage
import com.example.tetris.model.RoomLoadingType
import com.example.tetris.model.SpectatorViewMode
import com.example.tetris.model.Tetromino
import com.example.tetris.model.VisualEventKind
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

class TetrisViewModel(application: Application) : AndroidViewModel(application) {

    private val _state = MutableStateFlow(GameState())
    val state: StateFlow<GameState> = _state.asStateFlow()

    private val currentBag = ArrayDeque<Tetromino>()
    private var pieceRandom: Random = Random.Default
    private var garbageRandom: Random = Random.Default
    private var powerUpRandom: Random = Random.Default

    private val settingsStore = SettingsStore(application)
    private val soundManager = SoundManager(application)
    private val multiplayerRepository = MultiplayerRepository()

    private var hardDropJob: Job? = null
    private var lineClearJob: Job? = null
    private var bannerClearJob: Job? = null
    private var effectPulseClearJob: Job? = null
    private var chatToastClearJob: Job? = null

    private var myUid: String = ""
    private var isAppInForeground: Boolean = true
    private var isChatDialogOpen: Boolean = false
    private var lastChatSentAtMs: Long = 0L
    private var lastSeenChatId: String? = null
    private var totalGarbageSent: Int = 0
    private var localAttackSeq: Int = 0
    private var lastSentAttackType: PowerUpType? = null
    private var lastAttackTargetUid: String = ""
    private var localVisualSeq: Int = 0
    private var lastLocalVisualEvent: VisualEventKind = VisualEventKind.NONE

    private val observedGarbageByUid = mutableMapOf<String, Int>()
    private val observedAttackSeqByUid = mutableMapOf<String, Int>()
    private var historyRecordedForCurrentMatch: Boolean = false
    private var piecesSinceLastPowerUp: Int = 0

    private var slowMoUntilMs: Long = 0L
    private var turboUntilMs: Long = 0L
    private var blindUntilMs: Long = 0L
    private var chaosSpinUntilMs: Long = 0L
    private var nextChaosSpinAtMs: Long = 0L
    private var boardSwapUntilMs: Long = 0L
    private var pausedAtMs: Long = 0L
    private var savedOwnGridBeforeSwap: List<List<BoardCell?>>? = null
    private var savedOwnPowerUpsBeforeSwap: Map<Pair<Int, Int>, PowerUpType>? = null

    init {
        viewModelScope.launch {
            val prefs = settingsStore.loadAppPreferences()
            soundManager.setVolume(prefs.volume)
            val achievements = Locales.getAchievements(prefs.language, prefs.unlockedAchievementIds)

            val firstPiece = popNextTetromino()
            val nextPiece = peekNextTetromino()

            _state.update { current ->
                current.copy(
                    highScore = prefs.highScore,
                    achievements = achievements,
                    gameHistory = prefs.gameHistory,
                    playerNickname = prefs.playerNickname,
                    volume = prefs.volume,
                    theme = prefs.theme,
                    language = prefs.language,
                    currentTetromino = firstPiece,
                    nextTetromino = nextPiece,
                    currentShape = firstPiece.shape,
                    currentX = GameConfig.spawnXFor(firstPiece.shape),
                    currentY = 0,
                    hasSavedGame = prefs.hasSavedGame
                )
            }
            startGameLoop()
            startEffectTicker()
        }
    }

    private fun ensureBagFilled() {
        if (currentBag.size < 2) {
            currentBag.addAll(Tetromino.entries.shuffled(pieceRandom))
        }
    }

    private fun popNextTetromino(): Tetromino {
        ensureBagFilled()
        return currentBag.removeFirst()
    }

    private fun peekNextTetromino(): Tetromino {
        ensureBagFilled()
        return currentBag.first()
    }

    private fun cancelActiveTransitions() {
        hardDropJob?.cancel()
        hardDropJob = null
        lineClearJob?.cancel()
        lineClearJob = null
    }

    private fun resetTimedEffects() {
        slowMoUntilMs = 0L
        turboUntilMs = 0L
        blindUntilMs = 0L
        chaosSpinUntilMs = 0L
        nextChaosSpinAtMs = 0L
        boardSwapUntilMs = 0L
        pausedAtMs = 0L
        savedOwnGridBeforeSwap = null
        savedOwnPowerUpsBeforeSwap = null
        piecesSinceLastPowerUp = 0
    }

    fun setVolume(vol: Float) {
        val clamped = vol.coerceIn(0f, 1f)
        _state.update { it.copy(volume = clamped) }
        soundManager.setVolume(clamped)
        viewModelScope.launch { settingsStore.saveVolume(clamped) }
    }

    fun setTheme(theme: AppTheme) {
        _state.update { it.copy(theme = theme) }
        if (_state.value.status == GameStatus.PLAYING) {
            soundManager.playBackgroundMusic(theme)
        }
        viewModelScope.launch { settingsStore.saveTheme(theme) }
    }

    fun setLanguage(lang: AppLanguage) {
        viewModelScope.launch {
            val unlockedIds = settingsStore.loadUnlockedAchievementIds()
            _state.update {
                it.copy(
                    language = lang,
                    achievements = Locales.getAchievements(lang, unlockedIds)
                )
            }
            settingsStore.saveLanguage(lang)
        }
    }

    private fun shiftActiveEffectTimers(deltaMs: Long) {
        if (deltaMs <= 0L) return
        if (slowMoUntilMs > 0L) slowMoUntilMs += deltaMs
        if (turboUntilMs > 0L) turboUntilMs += deltaMs
        if (blindUntilMs > 0L) blindUntilMs += deltaMs
        if (chaosSpinUntilMs > 0L) chaosSpinUntilMs += deltaMs
        if (nextChaosSpinAtMs > 0L) nextChaosSpinAtMs += deltaMs
        if (boardSwapUntilMs > 0L) boardSwapUntilMs += deltaMs
    }

    private fun setPlayerNickname(raw: String) {
        val trimmed = raw
            .replace(Regex("[\\r\\n\\t]+"), " ")
            .replace(Regex("\\p{Cc}"), "")
            .take(MultiplayerRepository.MAX_NICKNAME_LENGTH)
        _state.update { it.copy(playerNickname = trimmed) }
        viewModelScope.launch { settingsStore.savePlayerNickname(trimmed) }
    }

    fun minimizeWaitingLobby() {
        if (_state.value.multiplayerState == MultiplayerState.WAITING_FOR_OPPONENT) {
            _state.update { it.copy(isLobbyMinimized = true, showCloseLobbyConfirmDialog = false) }
        }
    }

    fun reopenWaitingLobby() {
        if (_state.value.multiplayerState == MultiplayerState.WAITING_FOR_OPPONENT) {
            _state.update { it.copy(isLobbyMinimized = false) }
        }
    }

    fun requestCloseWaitingLobby() {
        if (_state.value.multiplayerState == MultiplayerState.WAITING_FOR_OPPONENT) {
            _state.update { it.copy(showCloseLobbyConfirmDialog = true) }
        }
    }

    fun cancelCloseWaitingLobby() {
        _state.update { it.copy(showCloseLobbyConfirmDialog = false) }
    }

    fun confirmCloseWaitingLobby() {
        _state.update { it.copy(showCloseLobbyConfirmDialog = false, isLobbyMinimized = false) }
        cancelMultiplayerMenu()
    }

    fun startPvpRoundLocally() {
        val current = _state.value
        if (current.multiplayerState == MultiplayerState.PLAYING_NETWORK && current.status == GameStatus.START_SCREEN) {
            _state.update { it.copy(status = GameStatus.PLAYING) }
            if (isAppInForeground) {
                soundManager.playBackgroundMusic(current.theme)
            }
        }
    }

    fun selectOpponentTarget(uid: String) {
        val current = _state.value
        if (current.multiplayerState != MultiplayerState.PLAYING_NETWORK) return
        val valid = current.opponents.any { it.uid == uid && it.alive && it.connected }
        if (valid) {
            _state.update { it.copy(selectedTargetUid = uid) }
        }
    }

    fun setChatDialogOpen(open: Boolean) {
        isChatDialogOpen = open
        if (open) {
            _state.update { it.copy(unreadChatCount = 0, latestChatToast = null) }
        }
    }

    fun updateChatDraft(draft: String) {
        val clipped = draft.take(MultiplayerRepository.MAX_CHAT_MESSAGE_LENGTH)
        _state.update { it.copy(chatDraft = clipped) }
    }

    fun sendRoomChatMessage(rawText: String, clearDraft: Boolean = false) {
        val current = _state.value
        if (current.multiplayerState != MultiplayerState.PLAYING_NETWORK) return
        val now = System.currentTimeMillis()
        if (now - lastChatSentAtMs < 800L) return
        val senderName = MultiplayerRepository.sanitizeNickname(current.playerNickname, current.mySlot)
        val sent = multiplayerRepository.sendChatMessage(
            rawText = rawText,
            senderSlot = current.mySlot,
            senderName = senderName,
            senderAlive = current.status == GameStatus.PLAYING || current.status == GameStatus.PAUSED || current.status == GameStatus.START_SCREEN
        )
        if (sent) {
            lastChatSentAtMs = now
            if (clearDraft) {
                _state.update { it.copy(chatDraft = "") }
            }
        }
    }

    fun enterSpectatorMode(mode: SpectatorViewMode = SpectatorViewMode.SINGLE) {
        val current = _state.value
        if (current.multiplayerState != MultiplayerState.PLAYING_NETWORK || current.status != GameStatus.GAME_OVER) return
        if (current.opponents.isEmpty()) return

        val preferred = current.opponents.firstOrNull { it.alive && it.connected } ?: current.opponents.first()
        _state.update {
            it.copy(
                isSpectating = true,
                spectatorViewMode = mode,
                spectatedOpponentUid = it.spectatedOpponentUid ?: preferred.uid
            )
        }
    }

    fun setSpectatorViewMode(mode: SpectatorViewMode) {
        _state.update { it.copy(spectatorViewMode = mode) }
    }

    fun selectSpectatedOpponent(uid: String, switchToSingle: Boolean = false) {
        val current = _state.value
        if (current.opponents.none { it.uid == uid }) return
        _state.update {
            it.copy(
                spectatedOpponentUid = uid,
                spectatorViewMode = if (switchToSingle) SpectatorViewMode.SINGLE else it.spectatorViewMode
            )
        }
    }

    fun startGame() {
        val keepMinimizedLobby = _state.value.multiplayerState == MultiplayerState.WAITING_FOR_OPPONENT &&
            _state.value.isLobbyMinimized
        if (!keepMinimizedLobby) {
            multiplayerRepository.leaveActiveRoom()
        }
        startFreshSession(matchSession = null, keepMinimizedLobby = keepMinimizedLobby)
    }

    fun restartGame() {
        val keepMinimizedLobby = _state.value.multiplayerState == MultiplayerState.WAITING_FOR_OPPONENT &&
            _state.value.isLobbyMinimized
        if (!keepMinimizedLobby) {
            multiplayerRepository.leaveActiveRoom()
        }
        startFreshSession(matchSession = null, keepMinimizedLobby = keepMinimizedLobby)
    }

    private fun startFreshSession(
        matchSession: MatchSession?,
        preserveChat: Boolean = false,
        keepMinimizedLobby: Boolean = false
    ) {
        val prevState = _state.value
        if (matchSession != null &&
            prevState.multiplayerState == MultiplayerState.WAITING_FOR_OPPONENT &&
            (prevState.status == GameStatus.PLAYING || prevState.status == GameStatus.PAUSED)
        ) {
            val soloSnapshot = prevState
            viewModelScope.launch { persistGameSnapshot(soloSnapshot) }
        }

        cancelActiveTransitions()
        resetTimedEffects()
        currentBag.clear()

        if (matchSession != null) {
            myUid = matchSession.myUid
        } else if (!keepMinimizedLobby) {
            myUid = ""
        }
        totalGarbageSent = 0
        localAttackSeq = 0
        lastSentAttackType = null
        lastAttackTargetUid = ""
        localVisualSeq = 0
        lastLocalVisualEvent = VisualEventKind.NONE
        observedGarbageByUid.clear()
        observedAttackSeqByUid.clear()
        historyRecordedForCurrentMatch = false
        if (!preserveChat) {
            lastSeenChatId = null
            lastChatSentAtMs = 0L
        }

        if (matchSession != null) {
            pieceRandom = Random(matchSession.seed)
            garbageRandom = Random(matchSession.seed xor 0x5A5A5A5AL)
            powerUpRandom = Random(matchSession.seed xor (matchSession.mySlot.toLong() * 0x1F1F1F1FL))
        } else {
            pieceRandom = Random.Default
            garbageRandom = Random.Default
            powerUpRandom = Random.Default
        }

        val firstPiece = popNextTetromino()
        val nextPiece = peekNextTetromino()
        val autoSavedSolo = matchSession != null &&
            prevState.multiplayerState == MultiplayerState.WAITING_FOR_OPPONENT &&
            (prevState.status == GameStatus.PLAYING || prevState.status == GameStatus.PAUSED)

        _state.update { current ->
            current.copy(
                grid = GameState.emptyGrid(),
                currentTetromino = firstPiece,
                nextTetromino = nextPiece,
                currentShape = firstPiece.shape,
                currentX = GameConfig.spawnXFor(firstPiece.shape),
                currentY = 0,
                clearingLines = emptyList(),
                score = 0,
                level = 1,
                linesCleared = 0,
                status = if (matchSession != null) GameStatus.START_SCREEN else GameStatus.PLAYING,
                isHardDropping = false,
                notificationAchievement = null,
                hardDropsCount = 0,
                piecesPlaced = 0,
                rotationsCount = 0,
                sessionAchievementsUnlocked = 0,
                showExitDialog = false,
                showLeavePvpDialog = false,
                showCloseLobbyConfirmDialog = false,
                isLobbyMinimized = if (keepMinimizedLobby) true else false,
                roomLoadingType = RoomLoadingType.NONE,
                hasSavedGame = when {
                    autoSavedSolo -> true
                    matchSession != null -> current.hasSavedGame
                    else -> false
                },
                multiplayerState = when {
                    matchSession != null -> MultiplayerState.PLAYING_NETWORK
                    keepMinimizedLobby -> MultiplayerState.WAITING_FOR_OPPONENT
                    else -> MultiplayerState.INACTIVE
                },
                multiplayerResult = MultiplayerResult.NONE,
                roomCode = matchSession?.roomCode ?: if (keepMinimizedLobby) current.roomCode else "",
                isHost = matchSession?.isHost ?: if (keepMinimizedLobby) current.isHost else false,
                maxPlayers = matchSession?.maxPlayers ?: if (keepMinimizedLobby) current.maxPlayers else 2,
                lobbyPlayerCount = matchSession?.maxPlayers ?: if (keepMinimizedLobby) current.lobbyPlayerCount else 1,
                powerUpsEnabled = matchSession?.powerUpsEnabled ?: if (keepMinimizedLobby) current.powerUpsEnabled else false,
                currentRound = matchSession?.round ?: 1,
                pausedBySlot = 0,
                pausedByName = "",
                mySlot = matchSession?.mySlot ?: 1,
                myPlacement = 0,
                pendingGarbage = 0,
                opponents = emptyList(),
                selectedTargetUid = null,
                activePiecePowerUp = null,
                boardPowerUps = emptyMap(),
                shields = 0,
                slowMoRemainingSec = 0,
                turboRemainingSec = 0,
                blindRemainingSec = 0,
                chaosSpinRemainingSec = 0,
                boardSwapRemainingSec = 0,
                powerUpBanner = null,
                boardEffectPulse = null,
                isSpectating = false,
                spectatorViewMode = SpectatorViewMode.SINGLE,
                spectatedOpponentUid = null,
                chatMessages = if (preserveChat) current.chatMessages else emptyList(),
                chatDraft = if (preserveChat) current.chatDraft else "",
                latestChatToast = null,
                unreadChatCount = if (preserveChat) current.unreadChatCount else 0
            )
        }

        if (matchSession == null) {
            viewModelScope.launch { settingsStore.clearSavedGame() }
            if (isAppInForeground) {
                soundManager.playBackgroundMusic(_state.value.theme)
            }
        } else {
            soundManager.stopBackgroundMusic()
        }
    }

    fun pauseGame() {
        val current = _state.value
        if (current.status != GameStatus.PLAYING) return

        hardDropJob?.cancel()
        hardDropJob = null
        if (current.multiplayerState == MultiplayerState.PLAYING_NETWORK) {
            if (pausedAtMs == 0L) {
                pausedAtMs = System.currentTimeMillis()
            }
            val myName = MultiplayerRepository.sanitizeNickname(current.playerNickname, current.mySlot)
            _state.update {
                it.copy(
                    status = GameStatus.PAUSED,
                    isHardDropping = false,
                    pausedBySlot = it.mySlot,
                    pausedByName = myName
                )
            }
            soundManager.pauseBackgroundMusic()
            multiplayerRepository.setRoomPaused(paused = true, slot = current.mySlot)
        } else {
            _state.update { it.copy(status = GameStatus.PAUSED, isHardDropping = false) }
            soundManager.pauseBackgroundMusic()
        }
    }

    fun onAppBackgrounded() {
        isAppInForeground = false
        soundManager.pauseBackgroundMusic()
    }

    fun onAppResumed() {
        isAppInForeground = true
        val current = _state.value
        if (current.status == GameStatus.PLAYING) {
            soundManager.resumeBackgroundMusic(current.theme)
        }
    }

    fun resumeGame() {
        val current = _state.value
        if (current.status != GameStatus.PAUSED) return

        if (current.multiplayerState == MultiplayerState.PLAYING_NETWORK) {
            if (pausedAtMs > 0L) {
                shiftActiveEffectTimers(System.currentTimeMillis() - pausedAtMs)
                pausedAtMs = 0L
            }
            _state.update { it.copy(status = GameStatus.PLAYING, pausedBySlot = 0, pausedByName = "") }
            if (isAppInForeground) {
                soundManager.resumeBackgroundMusic(current.theme)
            }
            multiplayerRepository.setRoomPaused(paused = false, slot = 0)
        } else {
            _state.update { it.copy(status = GameStatus.PLAYING, hasSavedGame = false) }
            viewModelScope.launch { settingsStore.clearSavedGame() }
            if (isAppInForeground) {
                soundManager.resumeBackgroundMusic(current.theme)
            }
        }
    }

    fun requestRematchInRoom(onError: (String) -> Unit) {
        val current = _state.value
        if (current.multiplayerState != MultiplayerState.PLAYING_NETWORK) return
        if (current.opponents.none { it.connected }) {
            reopenRoomForInvite(onError)
        } else {
            multiplayerRepository.requestNewRound(onError)
        }
    }

    fun reopenRoomForInvite(onError: (String) -> Unit) {
        if (_state.value.multiplayerState != MultiplayerState.PLAYING_NETWORK) return
        if (_state.value.roomLoadingType != RoomLoadingType.NONE) return
        _state.update { it.copy(roomLoadingType = RoomLoadingType.REOPENING) }
        multiplayerRepository.reopenRoomForInvite { errKey ->
            _state.update { it.copy(roomLoadingType = RoomLoadingType.NONE) }
            onError(errKey)
        }
    }

    fun requestLeaveMultiplayerMatch() {
        if (_state.value.multiplayerState != MultiplayerState.PLAYING_NETWORK) return
        _state.update { it.copy(showLeavePvpDialog = true) }
    }

    fun cancelLeaveMultiplayerMatch() {
        _state.update { it.copy(showLeavePvpDialog = false) }
    }

    fun confirmLeaveMultiplayerMatch() {
        _state.update { it.copy(showLeavePvpDialog = false) }
        leaveMultiplayerMatch()
    }

    private fun handleRoomPauseChanged(paused: Boolean, pausedBySlot: Int, pausedByName: String) {
        val current = _state.value
        if (current.multiplayerState != MultiplayerState.PLAYING_NETWORK) return

        if (paused) {
            if (current.status == GameStatus.PLAYING) {
                if (pausedAtMs == 0L) {
                    pausedAtMs = System.currentTimeMillis()
                }
                hardDropJob?.cancel()
                hardDropJob = null
                _state.update {
                    it.copy(
                        status = GameStatus.PAUSED,
                        isHardDropping = false,
                        pausedBySlot = pausedBySlot,
                        pausedByName = pausedByName
                    )
                }
                soundManager.pauseBackgroundMusic()
            } else {
                _state.update { it.copy(pausedBySlot = pausedBySlot, pausedByName = pausedByName) }
            }
        } else {
            if (pausedAtMs > 0L) {
                shiftActiveEffectTimers(System.currentTimeMillis() - pausedAtMs)
                pausedAtMs = 0L
            }
            if (current.status == GameStatus.PAUSED) {
                _state.update { it.copy(status = GameStatus.PLAYING, pausedBySlot = 0, pausedByName = "") }
                if (isAppInForeground) {
                    soundManager.resumeBackgroundMusic(current.theme)
                }
            } else {
                _state.update { it.copy(pausedBySlot = 0, pausedByName = "") }
            }
        }
    }

    fun clearNotification() {
        _state.update { it.copy(notificationAchievement = null) }
    }

    fun clearGameHistory() {
        _state.update { it.copy(gameHistory = emptyList()) }
        viewModelScope.launch { settingsStore.clearGameHistory() }
    }

    private fun startGameLoop() {
        viewModelScope.launch {
            while (isActive) {
                val snap = _state.value
                val delayMs = GameConfig.dropDelayForLevel(
                    level = snap.level,
                    turboActive = snap.turboRemainingSec > 0,
                    slowMoActive = snap.slowMoRemainingSec > 0
                )
                delay(delayMs.milliseconds)
                val current = _state.value
                if (isAppInForeground && current.status == GameStatus.PLAYING && !current.isHardDropping && current.clearingLines.isEmpty()) {
                    moveDown()
                }
            }
        }
    }

    private fun startEffectTicker() {
        viewModelScope.launch {
            while (isActive) {
                delay(250.milliseconds)
                val current = _state.value
                if (current.status != GameStatus.PLAYING || current.multiplayerState != MultiplayerState.PLAYING_NETWORK) {
                    continue
                }
                val now = System.currentTimeMillis()
                val slowSec = remainingSeconds(slowMoUntilMs, now)
                val turboSec = remainingSeconds(turboUntilMs, now)
                val blindSec = remainingSeconds(blindUntilMs, now)
                val chaosSec = remainingSeconds(chaosSpinUntilMs, now)
                val swapSec = remainingSeconds(boardSwapUntilMs, now)

                if (boardSwapUntilMs > 0L && now >= boardSwapUntilMs) {
                    restoreSwappedBoard()
                }

                if (chaosSpinUntilMs > now && nextChaosSpinAtMs > 0L && now >= nextChaosSpinAtMs) {
                    nextChaosSpinAtMs = now + 2200L
                    performChaosSpin()
                }

                if (slowSec != current.slowMoRemainingSec ||
                    turboSec != current.turboRemainingSec ||
                    blindSec != current.blindRemainingSec ||
                    chaosSec != current.chaosSpinRemainingSec ||
                    swapSec != current.boardSwapRemainingSec
                ) {
                    _state.update {
                        it.copy(
                            slowMoRemainingSec = slowSec,
                            turboRemainingSec = turboSec,
                            blindRemainingSec = blindSec,
                            chaosSpinRemainingSec = chaosSec,
                            boardSwapRemainingSec = swapSec
                        )
                    }
                }
            }
        }
    }

    private fun remainingSeconds(untilMs: Long, nowMs: Long): Int {
        val diff = untilMs - nowMs
        if (diff <= 0L) return 0
        return ceil(diff / 1000.0).toInt()
    }

    private fun performChaosSpin() {
        val current = _state.value
        if (!canAcceptInput(current)) return
        val result = TetrisEngine.tryRotateWithWallKick(
            grid = current.grid,
            shape = current.currentShape,
            currentX = current.currentX,
            currentY = current.currentY
        ) ?: return

        val rotatedPowerUp = TetrisEngine.rotatePiecePowerUp(current.activePiecePowerUp, current.currentShape.size)
        _state.update {
            it.copy(
                currentShape = result.shape,
                currentX = result.x,
                activePiecePowerUp = rotatedPowerUp
            )
        }
        emitLocalVisualPulse(VisualEventKind.ATTACK_HIT, PowerUpType.CHAOS_SPIN.accentColor)
    }

    fun moveLeft() {
        val current = _state.value
        if (!canAcceptInput(current)) return
        if (TetrisEngine.isValidMove(current.grid, current.currentShape, current.currentX - 1, current.currentY)) {
            _state.update { it.copy(currentX = it.currentX - 1) }
        }
    }

    fun moveRight() {
        val current = _state.value
        if (!canAcceptInput(current)) return
        if (TetrisEngine.isValidMove(current.grid, current.currentShape, current.currentX + 1, current.currentY)) {
            _state.update { it.copy(currentX = it.currentX + 1) }
        }
    }

    fun rotate() {
        val current = _state.value
        if (!canAcceptInput(current)) return
        val result = TetrisEngine.tryRotateWithWallKick(
            grid = current.grid,
            shape = current.currentShape,
            currentX = current.currentX,
            currentY = current.currentY
        ) ?: return

        val rotatedPowerUp = TetrisEngine.rotatePiecePowerUp(current.activePiecePowerUp, current.currentShape.size)
        _state.update {
            it.copy(
                currentShape = result.shape,
                currentX = result.x,
                activePiecePowerUp = rotatedPowerUp,
                rotationsCount = it.rotationsCount + 1
            )
        }
    }

    fun hardDrop() {
        val current = _state.value
        if (!canAcceptInput(current)) return

        hardDropJob?.cancel()
        hardDropJob = viewModelScope.launch {
            _state.update { it.copy(isHardDropping = true, hardDropsCount = it.hardDropsCount + 1) }
            while (isActive) {
                val snap = _state.value
                if (snap.status != GameStatus.PLAYING || snap.clearingLines.isNotEmpty()) {
                    _state.update { it.copy(isHardDropping = false) }
                    return@launch
                }
                if (!TetrisEngine.isValidMove(snap.grid, snap.currentShape, snap.currentX, snap.currentY + 1)) {
                    break
                }
                _state.update { it.copy(currentY = it.currentY + 1) }
                delay(GameConfig.HARD_DROP_STEP_DELAY_MS.milliseconds)
            }
            if (_state.value.status == GameStatus.PLAYING) {
                lockTetromino()
            } else {
                _state.update { it.copy(isHardDropping = false) }
            }
        }
    }

    private fun canAcceptInput(state: GameState): Boolean {
        return state.status == GameStatus.PLAYING && !state.isHardDropping && state.clearingLines.isEmpty()
    }

    private fun moveDown() {
        val current = _state.value
        if (TetrisEngine.isValidMove(current.grid, current.currentShape, current.currentX, current.currentY + 1)) {
            _state.update { it.copy(currentY = it.currentY + 1) }
        } else {
            lockTetromino()
        }
    }

    private fun lockTetromino() {
        val lockedState = _state.value
        val updatedGrid = TetrisEngine.placePiece(
            grid = lockedState.grid,
            tetromino = lockedState.currentTetromino,
            shape = lockedState.currentShape,
            posX = lockedState.currentX,
            posY = lockedState.currentY
        )
        val updatedBoardPowerUps = TetrisEngine.lockPiecePowerUp(
            boardPowerUps = lockedState.boardPowerUps,
            piecePowerUp = lockedState.activePiecePowerUp,
            posX = lockedState.currentX,
            posY = lockedState.currentY
        )
        val linesToClear = TetrisEngine.findCompletedLines(updatedGrid)

        if (linesToClear.isNotEmpty()) {
            _state.update {
                it.copy(
                    grid = updatedGrid,
                    boardPowerUps = updatedBoardPowerUps,
                    activePiecePowerUp = null,
                    clearingLines = linesToClear,
                    isHardDropping = false
                )
            }

            lineClearJob?.cancel()
            lineClearJob = viewModelScope.launch {
                delay(GameConfig.LINE_CLEAR_ANIMATION_MS.milliseconds)
                val latestAfterDelay = _state.value
                if (latestAfterDelay.status == GameStatus.GAME_OVER || latestAfterDelay.clearingLines != linesToClear) {
                    return@launch
                }
                val clearedSet = linesToClear.toSet()
                val triggeredPowerUps = TetrisEngine.extractPowerUpsOnLines(updatedBoardPowerUps, clearedSet)
                val shiftedPowerUps = TetrisEngine.shiftPowerUpsAfterLineClear(updatedBoardPowerUps, clearedSet)
                val finalGrid = TetrisEngine.removeLines(updatedGrid, clearedSet)
                finalizeTurn(
                    baseState = latestAfterDelay.copy(boardPowerUps = shiftedPowerUps),
                    finalGrid = finalGrid,
                    clearedCount = linesToClear.size,
                    isPerfectClear = TetrisEngine.isBoardEmpty(finalGrid),
                    triggeredPowerUps = triggeredPowerUps
                )
            }
        } else {
            finalizeTurn(
                baseState = lockedState.copy(boardPowerUps = updatedBoardPowerUps, activePiecePowerUp = null),
                finalGrid = updatedGrid,
                clearedCount = 0,
                isPerfectClear = false,
                triggeredPowerUps = emptyList()
            )
        }
    }

    private fun finalizeTurn(
        baseState: GameState,
        finalGrid: List<List<BoardCell?>>,
        clearedCount: Int,
        isPerfectClear: Boolean,
        triggeredPowerUps: List<PowerUpType>
    ) {
        if (baseState.status == GameStatus.GAME_OVER) return

        val isNetworkMatch = baseState.multiplayerState == MultiplayerState.PLAYING_NETWORK
        val gainedScore = GameConfig.scoreForClearedLines(clearedCount, baseState.level)
        var newScore = baseState.score + gainedScore
        var newLevel = if (clearedCount > 0) GameConfig.levelForScore(newScore) else baseState.level
        val newLinesTotal = baseState.linesCleared + clearedCount

        var workingGrid = finalGrid
        var workingPowerUps = baseState.boardPowerUps
        var overflowedByGarbage = false
        var nextPendingGarbage = baseState.pendingGarbage
        var nextShields = baseState.shields
        var forcedNextPiece: Tetromino? = null
        var pendingPulseKind: VisualEventKind? = null
        var pendingPulseColor: androidx.compose.ui.graphics.Color? = null
        var pendingPulseRow: Int? = null
        var pendingBannerText: String? = null
        var pendingBannerBadge = ""
        var pendingBannerColor = androidx.compose.ui.graphics.Color.White
        var pendingBannerSubtitle = ""
        var pendingBannerOutgoing = false

        if (clearedCount >= 1) {
            pendingPulseKind = VisualEventKind.LINE_CLEAR
            pendingPulseColor = when (clearedCount) {
                4 -> androidx.compose.ui.graphics.Color(0xFFFF1744)
                3 -> androidx.compose.ui.graphics.Color(0xFFFF6BA9)
                2 -> androidx.compose.ui.graphics.Color(0xFF00E5FF)
                else -> PowerUpType.SCORE_BOOST.accentColor
            }
        }

        if (isNetworkMatch) {

            val rawAttack = GameConfig.garbageForClearedLines(clearedCount, isPerfectClear)
            val resolution = TetrisEngine.resolveGarbageExchange(baseState.pendingGarbage, rawAttack)
            if (resolution.attackToSend > 0) {
                totalGarbageSent += resolution.attackToSend
                val targetName = baseState.primaryOpponent?.displayName(baseState.language)
                    ?: Locales.t("all_opponents", baseState.language)
                pendingBannerText = "${Locales.t("pu_garbage_sent", baseState.language)} +${resolution.attackToSend}"
                pendingBannerBadge = "🔥"
                pendingBannerColor = androidx.compose.ui.graphics.Color(0xFFFF6D00)
                pendingBannerSubtitle = "${Locales.t("pu_applied_to", baseState.language)} $targetName"
                pendingBannerOutgoing = true
            }
            if (clearedCount == 0 && resolution.remainingPending > 0) {
                val holeColumn = garbageRandom.nextInt(GameConfig.BOARD_COLS)
                val applied = TetrisEngine.applyGarbageLines(
                    grid = workingGrid,
                    lineCount = resolution.remainingPending,
                    holeColumn = holeColumn
                )
                workingGrid = applied.grid
                workingPowerUps = TetrisEngine.shiftPowerUpsAfterGarbage(workingPowerUps, resolution.remainingPending)
                overflowedByGarbage = applied.overflowed
                nextPendingGarbage = 0
                pendingPulseKind = VisualEventKind.ATTACK_HIT
                pendingPulseColor = PowerUpType.BOMB_PIECE.accentColor
                pendingPulseRow = null
            } else {
                nextPendingGarbage = resolution.remainingPending
            }

            if (baseState.powerUpsEnabled && triggeredPowerUps.isNotEmpty()) {
                for (powerUp in triggeredPowerUps) {
                    if (powerUp.category == PowerUpCategory.BUFF) {
                        when (powerUp) {
                            PowerUpType.LINE_LASER -> {
                                val res = TetrisEngine.applyLineLaser(workingGrid, workingPowerUps)
                                workingGrid = res.grid
                                workingPowerUps = res.boardPowerUps
                                newScore += 100 * newLevel
                                pendingPulseKind = VisualEventKind.LASER_CLEAR
                                pendingPulseColor = powerUp.accentColor
                                pendingPulseRow = res.affectedRow
                            }
                            PowerUpType.BLOCK_ZAP -> {
                                val res = TetrisEngine.applyBlockZap(workingGrid, workingPowerUps, 5, powerUpRandom)
                                workingGrid = res.grid
                                workingPowerUps = res.boardPowerUps
                                pendingPulseKind = VisualEventKind.BUFF_TRIGGER
                                pendingPulseColor = powerUp.accentColor
                                pendingPulseRow = null
                            }
                            PowerUpType.SLOW_MO -> {
                                slowMoUntilMs = System.currentTimeMillis() + powerUp.durationMs
                                pendingPulseKind = VisualEventKind.BUFF_TRIGGER
                                pendingPulseColor = powerUp.accentColor
                                pendingPulseRow = null
                            }
                            PowerUpType.SCORE_BOOST -> {
                                newScore += GameConfig.SCORE_BOOST_PER_LEVEL * newLevel
                                newLevel = GameConfig.levelForScore(newScore)
                                pendingPulseKind = VisualEventKind.BUFF_TRIGGER
                                pendingPulseColor = powerUp.accentColor
                                pendingPulseRow = null
                            }
                            PowerUpType.SHIELD -> {
                                nextShields = (nextShields + 1).coerceAtMost(GameConfig.MAX_SHIELDS)
                                pendingPulseKind = VisualEventKind.SHIELD_BLOCK
                                pendingPulseColor = powerUp.accentColor
                                pendingPulseRow = null
                            }
                            PowerUpType.GARBAGE_PURGE -> {
                                nextPendingGarbage = 0
                                val res = TetrisEngine.applyGarbagePurge(workingGrid, workingPowerUps, maxRows = 2)
                                workingGrid = res.grid
                                workingPowerUps = res.boardPowerUps
                                pendingPulseKind = VisualEventKind.LASER_CLEAR
                                pendingPulseColor = powerUp.accentColor
                                pendingPulseRow = res.affectedRow
                            }
                            PowerUpType.LUCKY_I_PIECE -> {
                                forcedNextPiece = Tetromino.I
                                pendingPulseKind = VisualEventKind.BUFF_TRIGGER
                                pendingPulseColor = powerUp.accentColor
                                pendingPulseRow = null
                            }
                            else -> Unit
                        }
                        pendingBannerText = Locales.t(powerUp.titleKey, baseState.language)
                        pendingBannerBadge = powerUp.badge
                        pendingBannerColor = powerUp.accentColor
                        pendingBannerSubtitle = Locales.t("pu_self_buff", baseState.language)
                        pendingBannerOutgoing = false
                    } else {
                        val targetOpponent = baseState.primaryOpponent
                        val targetUid = targetOpponent?.uid ?: MultiplayerRepository.TARGET_ALL
                        val targetName = targetOpponent?.displayName(baseState.language)
                            ?: Locales.t("all_opponents", baseState.language)
                        localAttackSeq += 1
                        lastSentAttackType = powerUp
                        lastAttackTargetUid = targetUid

                        if (powerUp == PowerUpType.BOARD_SWAP && targetOpponent != null) {
                            savedOwnGridBeforeSwap = workingGrid
                            savedOwnPowerUpsBeforeSwap = workingPowerUps
                            workingGrid = TetrisEngine.sanitizeSwappedBoardForSpawn(targetOpponent.grid)
                            workingPowerUps = emptyMap()
                            boardSwapUntilMs = System.currentTimeMillis() + powerUp.durationMs
                            pendingPulseKind = VisualEventKind.BOARD_SWAP
                            pendingPulseColor = powerUp.accentColor
                            pendingPulseRow = null
                        } else {
                            pendingPulseKind = VisualEventKind.BUFF_TRIGGER
                            pendingPulseColor = powerUp.accentColor
                            pendingPulseRow = null
                        }

                        pendingBannerText = "${Locales.t("pu_sent_prefix", baseState.language)} ${Locales.t(powerUp.titleKey, baseState.language)}"
                        pendingBannerBadge = powerUp.badge
                        pendingBannerColor = powerUp.accentColor
                        pendingBannerSubtitle = "${Locales.t("pu_applied_to", baseState.language)} $targetName"
                        pendingBannerOutgoing = true
                    }
                }
            }
        }

        val newHighScore = maxOf(baseState.highScore, newScore)
        if (newHighScore > baseState.highScore) {
            viewModelScope.launch { settingsStore.saveHighScore(newHighScore) }
        }

        val nextPiece = popNextTetromino()
        val upcomingPiece = forcedNextPiece ?: peekNextTetromino()
        if (forcedNextPiece != null && currentBag.isNotEmpty()) {
            currentBag[0] = forcedNextPiece
        }
        val spawnX = GameConfig.spawnXFor(nextPiece.shape)
        val spawnedPowerUp = maybeGeneratePowerUpForPiece(
            enabled = isNetworkMatch && baseState.powerUpsEnabled,
            shape = nextPiece.shape,
            existingBoardPowerUps = workingPowerUps.size
        )

        val now = System.currentTimeMillis()
        var nextState = baseState.copy(
            grid = workingGrid,
            boardPowerUps = workingPowerUps,
            clearingLines = emptyList(),
            currentTetromino = nextPiece,
            nextTetromino = upcomingPiece,
            currentShape = nextPiece.shape,
            currentX = spawnX,
            currentY = 0,
            activePiecePowerUp = spawnedPowerUp,
            score = newScore,
            highScore = newHighScore,
            linesCleared = newLinesTotal,
            level = newLevel,
            piecesPlaced = baseState.piecesPlaced + 1,
            isHardDropping = false,
            pendingGarbage = nextPendingGarbage,
            shields = nextShields,
            slowMoRemainingSec = remainingSeconds(slowMoUntilMs, now),
            turboRemainingSec = remainingSeconds(turboUntilMs, now),
            blindRemainingSec = remainingSeconds(blindUntilMs, now),
            chaosSpinRemainingSec = remainingSeconds(chaosSpinUntilMs, now),
            boardSwapRemainingSec = remainingSeconds(boardSwapUntilMs, now)
        )

        val evaluation = TetrisEngine.evaluateAchievements(nextState, clearedCount, isPerfectClear)
        if (evaluation.newlyUnlockedIds.isNotEmpty()) {
            viewModelScope.launch { settingsStore.saveUnlockedAchievements(evaluation.newlyUnlockedIds) }
        }
        nextState = nextState.copy(
            achievements = evaluation.achievements,
            sessionAchievementsUnlocked = nextState.sessionAchievementsUnlocked + evaluation.newlyUnlockedIds.size,
            notificationAchievement = evaluation.firstNotification ?: nextState.notificationAchievement
        )

        val isGameOver = overflowedByGarbage || !TetrisEngine.isValidMove(workingGrid, nextPiece.shape, spawnX, 0)
        if (isGameOver) {
            val aliveOpponents = nextState.opponents.count { it.alive && it.connected }
            nextState = nextState.copy(
                status = GameStatus.GAME_OVER,
                multiplayerResult = if (isNetworkMatch) MultiplayerResult.DEFEAT else MultiplayerResult.NONE,
                myPlacement = if (isNetworkMatch) aliveOpponents + 1 else 0
            )
            soundManager.stopBackgroundMusic()
            soundManager.playGameOver()
            if (!isNetworkMatch) {
                viewModelScope.launch { settingsStore.clearSavedGame() }
            }
        }

        _state.value = nextState

        if (pendingPulseKind != null && pendingPulseColor != null) {
            emitLocalVisualPulse(pendingPulseKind, pendingPulseColor, pendingPulseRow)
        }
        if (pendingBannerText != null) {
            showPowerUpBanner(
                text = pendingBannerText,
                badge = pendingBannerBadge,
                accentColor = pendingBannerColor,
                subtitle = pendingBannerSubtitle,
                isOutgoingAttack = pendingBannerOutgoing
            )
        }

        if (isGameOver) {
            recordMatchHistory(
                finalState = _state.value,
                mode = if (isNetworkMatch) GameMode.PVP else GameMode.SOLO,
                outcome = if (isNetworkMatch) MatchOutcome.DEFEAT else MatchOutcome.COMPLETED
            )
        }

        if (isNetworkMatch) {
            publishCurrentNetworkState(_state.value, alive = !isGameOver)
        }
    }

    private fun maybeGeneratePowerUpForPiece(
        enabled: Boolean,
        shape: List<List<Int>>,
        existingBoardPowerUps: Int
    ): PiecePowerUp? {
        if (!enabled) return null
        piecesSinceLastPowerUp += 1
        if (piecesSinceLastPowerUp < GameConfig.POWERUP_MIN_PIECE_COOLDOWN) return null
        if (existingBoardPowerUps >= GameConfig.MAX_ACTIVE_BOARD_POWERUPS) return null
        if (powerUpRandom.nextInt(100) >= GameConfig.POWERUP_SPAWN_CHANCE_PERCENT) return null
        piecesSinceLastPowerUp = 0
        return TetrisEngine.pickPiecePowerUp(shape, powerUpRandom)
    }

    private fun activateIncomingBoardSwap(opponentGrid: List<List<BoardCell?>>) {
        lineClearJob?.cancel()
        lineClearJob = null
        val current = _state.value
        if (savedOwnGridBeforeSwap == null) {
            savedOwnGridBeforeSwap = current.grid
            savedOwnPowerUpsBeforeSwap = current.boardPowerUps
        }
        val swappedGrid = TetrisEngine.sanitizeSwappedBoardForSpawn(opponentGrid)
        boardSwapUntilMs = System.currentTimeMillis() + PowerUpType.BOARD_SWAP.durationMs
        _state.update {
            it.copy(
                grid = swappedGrid,
                boardPowerUps = emptyMap(),
                clearingLines = emptyList(),
                currentY = 0,
                currentX = GameConfig.spawnXFor(it.currentShape),
                boardSwapRemainingSec = 5
            )
        }
    }

    private fun restoreSwappedBoard() {
        val ownGrid = savedOwnGridBeforeSwap
        val ownPowerUps = savedOwnPowerUpsBeforeSwap
        boardSwapUntilMs = 0L
        savedOwnGridBeforeSwap = null
        savedOwnPowerUpsBeforeSwap = null
        if (ownGrid == null) return

        val restored = TetrisEngine.sanitizeSwappedBoardForSpawn(ownGrid)
        _state.update {
            it.copy(
                grid = restored,
                boardPowerUps = ownPowerUps ?: emptyMap(),
                currentY = 0,
                currentX = GameConfig.spawnXFor(it.currentShape),
                boardSwapRemainingSec = 0
            )
        }
        emitLocalVisualPulse(VisualEventKind.BOARD_SWAP, PowerUpType.BOARD_SWAP.accentColor)
        showPowerUpBanner(
            text = Locales.t("pu_swap_restored", _state.value.language),
            badge = PowerUpType.BOARD_SWAP.badge,
            accentColor = PowerUpType.BOARD_SWAP.accentColor
        )
        if (_state.value.multiplayerState == MultiplayerState.PLAYING_NETWORK) {
            publishCurrentNetworkState(_state.value, alive = _state.value.status == GameStatus.PLAYING)
        }
    }

    private fun applyIncomingAttack(
        attackType: PowerUpType,
        attackerGrid: List<List<BoardCell?>>,
        attackerName: String
    ) {
        val current = _state.value
        if (current.status != GameStatus.PLAYING) return

        if (current.shields > 0) {
            val remainingShields = current.shields - 1
            _state.update { it.copy(shields = remainingShields) }
            emitLocalVisualPulse(VisualEventKind.SHIELD_BLOCK, PowerUpType.SHIELD.accentColor)
            showPowerUpBanner(
                text = Locales.t("pu_shield_blocked", current.language),
                badge = PowerUpType.SHIELD.badge,
                accentColor = PowerUpType.SHIELD.accentColor,
                subtitle = "${Locales.t("pu_from_opponent", current.language)} $attackerName"
            )
            publishCurrentNetworkState(_state.value, alive = true)
            return
        }

        val now = System.currentTimeMillis()
        when (attackType) {
            PowerUpType.BOMB_PIECE -> {
                hardDropJob?.cancel()
                hardDropJob = null
                val nextPiece = popNextTetromino()
                val upcoming = peekNextTetromino()
                val spawnX = GameConfig.spawnXFor(nextPiece.shape)
                _state.update {
                    it.copy(
                        currentTetromino = nextPiece,
                        nextTetromino = upcoming,
                        currentShape = nextPiece.shape,
                        currentX = spawnX,
                        currentY = 0,
                        activePiecePowerUp = null,
                        isHardDropping = false
                    )
                }
                emitLocalVisualPulse(VisualEventKind.ATTACK_HIT, attackType.accentColor)
            }

            PowerUpType.METEOR_CLUTTER -> {
                val res = TetrisEngine.applyMeteorClutter(current.grid, current.boardPowerUps, 4, garbageRandom)
                _state.update { it.copy(grid = res.grid, boardPowerUps = res.boardPowerUps) }
                emitLocalVisualPulse(VisualEventKind.ATTACK_HIT, attackType.accentColor)
            }

            PowerUpType.CHAOS_SPIN -> {
                chaosSpinUntilMs = now + attackType.durationMs
                nextChaosSpinAtMs = now + 1800L
                _state.update { it.copy(chaosSpinRemainingSec = remainingSeconds(chaosSpinUntilMs, now)) }
                performChaosSpin()
            }

            PowerUpType.SWISS_CHEESE -> {
                val res = TetrisEngine.applySwissCheese(current.grid, current.boardPowerUps, 3, garbageRandom)
                _state.update { it.copy(grid = res.grid, boardPowerUps = res.boardPowerUps) }
                emitLocalVisualPulse(VisualEventKind.ATTACK_HIT, attackType.accentColor)
            }

            PowerUpType.TURBO_CURSE -> {
                turboUntilMs = now + attackType.durationMs
                _state.update { it.copy(turboRemainingSec = remainingSeconds(turboUntilMs, now)) }
                emitLocalVisualPulse(VisualEventKind.ATTACK_HIT, attackType.accentColor)
            }

            PowerUpType.BLIND_NEXT -> {
                blindUntilMs = now + attackType.durationMs
                _state.update { it.copy(blindRemainingSec = remainingSeconds(blindUntilMs, now)) }
                emitLocalVisualPulse(VisualEventKind.ATTACK_HIT, attackType.accentColor)
            }

            PowerUpType.QUAKE_SHIFT -> {
                val res = TetrisEngine.applyQuakeShift(current.grid, current.boardPowerUps, garbageRandom)
                _state.update { it.copy(grid = res.grid, boardPowerUps = res.boardPowerUps) }
                emitLocalVisualPulse(VisualEventKind.QUAKE, attackType.accentColor)
            }

            PowerUpType.BOARD_SWAP -> {
                activateIncomingBoardSwap(attackerGrid)
                emitLocalVisualPulse(VisualEventKind.BOARD_SWAP, attackType.accentColor)
            }

            else -> Unit
        }

        showPowerUpBanner(
            text = Locales.t(attackType.titleKey, current.language),
            badge = attackType.badge,
            accentColor = attackType.accentColor,
            subtitle = "${Locales.t("pu_from_opponent", current.language)} $attackerName"
        )
        publishCurrentNetworkState(_state.value, alive = true)
    }

    private fun emitLocalVisualPulse(kind: VisualEventKind, color: androidx.compose.ui.graphics.Color, rowIndex: Int? = null) {
        localVisualSeq += 1
        lastLocalVisualEvent = kind
        val pulse = BoardEffectPulse(
            id = System.nanoTime(),
            kind = kind,
            accentColor = color,
            rowIndex = rowIndex
        )
        _state.update { it.copy(boardEffectPulse = pulse) }
        effectPulseClearJob?.cancel()
        effectPulseClearJob = viewModelScope.launch {
            delay(GameConfig.EFFECT_PULSE_DURATION_MS.milliseconds)
            _state.update { current ->
                if (current.boardEffectPulse?.id == pulse.id) current.copy(boardEffectPulse = null) else current
            }
        }
    }

    private fun showPowerUpBanner(
        text: String,
        badge: String,
        accentColor: androidx.compose.ui.graphics.Color,
        subtitle: String = "",
        isOutgoingAttack: Boolean = false
    ) {
        val banner = PowerUpBannerState(
            id = System.nanoTime(),
            text = text,
            badge = badge,
            accentColor = accentColor,
            subtitle = subtitle,
            isOutgoingAttack = isOutgoingAttack
        )
        _state.update { it.copy(powerUpBanner = banner) }
        bannerClearJob?.cancel()
        bannerClearJob = viewModelScope.launch {
            delay(GameConfig.POWERUP_BANNER_DURATION_MS.milliseconds)
            _state.update { current ->
                if (current.powerUpBanner?.id == banner.id) current.copy(powerUpBanner = null) else current
            }
        }
    }

    private fun publishCurrentNetworkState(snapshot: GameState, alive: Boolean) {
        val myName = MultiplayerRepository.sanitizeNickname(snapshot.playerNickname, snapshot.mySlot)
        multiplayerRepository.publishPlayerState(
            LocalPlayerSyncPayload(
                slot = snapshot.mySlot,
                nickname = myName,
                score = snapshot.score,
                linesCleared = snapshot.linesCleared,
                level = snapshot.level,
                alive = alive,
                shields = snapshot.shields,
                garbageSent = totalGarbageSent,
                attackSeq = localAttackSeq,
                lastAttackType = lastSentAttackType,
                attackTargetUid = lastAttackTargetUid,
                visualEventSeq = localVisualSeq,
                lastVisualEvent = lastLocalVisualEvent,
                grid = snapshot.grid
            )
        )
    }

    private fun recordMatchHistory(
        finalState: GameState,
        mode: GameMode,
        outcome: MatchOutcome
    ) {
        if (historyRecordedForCurrentMatch) return
        historyRecordedForCurrentMatch = true

        val topOpponentScore = finalState.opponents.maxOfOrNull { it.score }
        val entry = GameHistoryEntry(
            id = System.nanoTime(),
            timestampMillis = System.currentTimeMillis(),
            mode = mode,
            outcome = outcome,
            score = finalState.score,
            opponentScore = if (mode == GameMode.PVP) topOpponentScore ?: 0 else null,
            level = finalState.level,
            linesCleared = finalState.linesCleared,
            achievementsUnlockedInGame = finalState.sessionAchievementsUnlocked
        )

        _state.update { current ->
            val updated = (listOf(entry) + current.gameHistory).take(GameHistoryCodec.MAX_HISTORY_ENTRIES)
            current.copy(gameHistory = updated)
        }

        viewModelScope.launch {
            val persisted = settingsStore.appendGameHistory(entry)
            _state.update { it.copy(gameHistory = persisted) }
        }
    }

    private fun handleOpponentsUpdate(snapshots: List<OpponentSnapshot>) {
        val current = _state.value
        if (current.multiplayerState != MultiplayerState.PLAYING_NETWORK) return

        var totalIncomingGarbage = 0
        val incomingAttacks = mutableListOf<Triple<PowerUpType, List<List<BoardCell?>>, String>>()

        for (opp in snapshots) {
            val prevGarbage = observedGarbageByUid[opp.uid] ?: 0
            if (opp.garbageSent > prevGarbage) {
                val delta = (opp.garbageSent - prevGarbage).coerceIn(0, GameConfig.MAX_GARBAGE_PER_WAVE)
                observedGarbageByUid[opp.uid] = opp.garbageSent
                val targetsMe = opp.attackTargetUid.isEmpty() ||
                    opp.attackTargetUid == myUid ||
                    opp.attackTargetUid == MultiplayerRepository.TARGET_ALL ||
                    current.maxPlayers == 2
                if (targetsMe) {
                    totalIncomingGarbage += delta
                }
            }

            val prevAttackSeq = observedAttackSeqByUid[opp.uid] ?: 0
            if (opp.attackSeq > prevAttackSeq) {
                observedAttackSeqByUid[opp.uid] = opp.attackSeq
                val attackType = opp.lastAttackType
                val targetsMe = opp.attackTargetUid == myUid ||
                    opp.attackTargetUid == MultiplayerRepository.TARGET_ALL ||
                    current.maxPlayers == 2
                if (attackType != null && targetsMe && current.powerUpsEnabled) {
                    val oppName = opp.nickname.ifBlank { "${Locales.t("player_short", current.language)}${opp.slot}" }
                    incomingAttacks.add(Triple(attackType, opp.grid, oppName))
                }
            }
        }

        val updatedOpponents = snapshots.map { opp ->
            OpponentState(
                uid = opp.uid,
                slot = opp.slot,
                nickname = opp.nickname,
                score = opp.score,
                linesCleared = opp.linesCleared,
                level = opp.level,
                alive = opp.alive,
                connected = opp.connected,
                shields = opp.shields,
                lastVisualEvent = opp.lastVisualEvent,
                visualEventSeq = opp.visualEventSeq,
                grid = opp.grid
            )
        }

        val validTarget = current.selectedTargetUid?.takeIf { uid ->
            updatedOpponents.any { it.uid == uid && it.alive && it.connected }
        }
        val validSpectated = current.spectatedOpponentUid?.takeIf { uid ->
            updatedOpponents.any { it.uid == uid }
        } ?: updatedOpponents.firstOrNull { it.alive && it.connected }?.uid ?: updatedOpponents.firstOrNull()?.uid

        if (totalIncomingGarbage > 0 && current.status == GameStatus.PLAYING) {
            if (_state.value.shields > 0) {
                _state.update {
                    it.copy(
                        opponents = updatedOpponents,
                        selectedTargetUid = validTarget,
                        spectatedOpponentUid = validSpectated,
                        shields = it.shields - 1
                    )
                }
                emitLocalVisualPulse(VisualEventKind.SHIELD_BLOCK, PowerUpType.SHIELD.accentColor)
                showPowerUpBanner(
                    text = Locales.t("pu_shield_blocked", current.language),
                    badge = PowerUpType.SHIELD.badge,
                    accentColor = PowerUpType.SHIELD.accentColor
                )
                publishCurrentNetworkState(_state.value, alive = true)
            } else {
                _state.update {
                    it.copy(
                        opponents = updatedOpponents,
                        selectedTargetUid = validTarget,
                        spectatedOpponentUid = validSpectated,
                        pendingGarbage = (it.pendingGarbage + totalIncomingGarbage).coerceAtMost(GameConfig.MAX_PENDING_GARBAGE)
                    )
                }
            }
        } else {
            _state.update {
                it.copy(
                    opponents = updatedOpponents,
                    selectedTargetUid = validTarget,
                    spectatedOpponentUid = validSpectated
                )
            }
        }

        if (_state.value.status == GameStatus.PLAYING || _state.value.status == GameStatus.PAUSED || _state.value.status == GameStatus.START_SCREEN) {
            if (_state.value.status == GameStatus.PLAYING) {
                for ((attackType, attackerGrid, attackerName) in incomingAttacks) {
                    applyIncomingAttack(attackType, attackerGrid, attackerName)
                }
            }

            val aliveOpponents = updatedOpponents.count { it.alive && it.connected }
            if (updatedOpponents.isNotEmpty() && aliveOpponents == 0) {
                val anyToppedOut = updatedOpponents.any { !it.alive && it.connected }
                val result = if (anyToppedOut) MultiplayerResult.VICTORY else MultiplayerResult.OPPONENT_LEFT
                finishNetworkMatch(result)
            }
        }
    }

    private fun handleChatUpdate(messages: List<RoomChatMessage>) {
        val current = _state.value
        if (current.multiplayerState != MultiplayerState.PLAYING_NETWORK) return

        val latest = messages.lastOrNull()
        val isNewMessage = latest != null && latest.id != lastSeenChatId
        if (latest != null) {
            lastSeenChatId = latest.id
        }

        val addUnread = if (isNewMessage && !isChatDialogOpen && latest.senderUid != myUid) 1 else 0
        _state.update {
            it.copy(
                chatMessages = messages,
                unreadChatCount = if (isChatDialogOpen) 0 else it.unreadChatCount + addUnread
            )
        }

        if (isNewMessage && !isChatDialogOpen) {
            _state.update { it.copy(latestChatToast = latest) }
            chatToastClearJob?.cancel()
            chatToastClearJob = viewModelScope.launch {
                delay(3500.milliseconds)
                _state.update { stateNow ->
                    if (stateNow.latestChatToast?.id == latest.id) stateNow.copy(latestChatToast = null) else stateNow
                }
            }
        }
    }

    private fun handleRoomDeleted() {
        val current = _state.value
        if (current.multiplayerState != MultiplayerState.PLAYING_NETWORK) return
        if (current.status == GameStatus.PLAYING) {
            finishNetworkMatch(MultiplayerResult.OPPONENT_LEFT)
        }
    }

    private fun finishNetworkMatch(result: MultiplayerResult) {
        cancelActiveTransitions()
        resetTimedEffects()
        multiplayerRepository.markMatchFinished()
        soundManager.stopBackgroundMusic()

        val finishedState = _state.value.copy(
            status = GameStatus.GAME_OVER,
            isHardDropping = false,
            clearingLines = emptyList(),
            multiplayerResult = result,
            myPlacement = 1,
            slowMoRemainingSec = 0,
            turboRemainingSec = 0,
            blindRemainingSec = 0,
            chaosSpinRemainingSec = 0,
            boardSwapRemainingSec = 0
        )
        _state.value = finishedState

        val outcome = when (result) {
            MultiplayerResult.VICTORY -> MatchOutcome.VICTORY
            MultiplayerResult.OPPONENT_LEFT -> MatchOutcome.OPPONENT_LEFT
            MultiplayerResult.DEFEAT -> MatchOutcome.DEFEAT
            MultiplayerResult.NONE -> MatchOutcome.COMPLETED
        }
        recordMatchHistory(finishedState, GameMode.PVP, outcome)
    }

    private fun leaveMultiplayerMatch() {
        val snapshot = _state.value
        if (snapshot.multiplayerState == MultiplayerState.PLAYING_NETWORK && snapshot.status == GameStatus.PLAYING) {
            recordMatchHistory(snapshot, GameMode.PVP, MatchOutcome.ABANDONED)
        }

        cancelActiveTransitions()
        resetTimedEffects()
        multiplayerRepository.leaveActiveRoom()
        soundManager.stopBackgroundMusic()
        totalGarbageSent = 0
        localAttackSeq = 0
        lastSentAttackType = null
        lastAttackTargetUid = ""
        localVisualSeq = 0
        lastLocalVisualEvent = VisualEventKind.NONE
        observedGarbageByUid.clear()
        observedAttackSeqByUid.clear()
        pieceRandom = Random.Default
        garbageRandom = Random.Default
        powerUpRandom = Random.Default

        _state.update {
            it.copy(
                grid = GameState.emptyGrid(),
                boardPowerUps = emptyMap(),
                activePiecePowerUp = null,
                clearingLines = emptyList(),
                status = GameStatus.START_SCREEN,
                isHardDropping = false,
                multiplayerState = MultiplayerState.INACTIVE,
                multiplayerResult = MultiplayerResult.NONE,
                roomCode = "",
                isHost = false,
                currentRound = 1,
                pausedBySlot = 0,
                showLeavePvpDialog = false,
                lobbyMembers = emptyList(),
                roomLoadingType = RoomLoadingType.NONE,
                myPlacement = 0,
                pendingGarbage = 0,
                opponents = emptyList(),
                selectedTargetUid = null,
                shields = 0,
                slowMoRemainingSec = 0,
                turboRemainingSec = 0,
                blindRemainingSec = 0,
                chaosSpinRemainingSec = 0,
                boardSwapRemainingSec = 0,
                powerUpBanner = null,
                boardEffectPulse = null,
                isSpectating = false,
                spectatorViewMode = SpectatorViewMode.SINGLE,
                spectatedOpponentUid = null,
                chatMessages = emptyList(),
                chatDraft = "",
                latestChatToast = null,
                unreadChatCount = 0
            )
        }
    }

    fun returnToMainMenu() {
        val current = _state.value
        if (current.multiplayerState == MultiplayerState.PLAYING_NETWORK) {
            requestLeaveMultiplayerMatch()
            return
        }
        if (current.multiplayerState == MultiplayerState.CHOOSING) {
            cancelMultiplayerMenu()
        } else if (current.multiplayerState == MultiplayerState.WAITING_FOR_OPPONENT && !current.isLobbyMinimized) {
            requestCloseWaitingLobby()
            return
        }

        if (current.status == GameStatus.PAUSED) {
            val pausedSnapshot = current
            cancelActiveTransitions()
            soundManager.stopBackgroundMusic()
            _state.update {
                it.copy(
                    status = GameStatus.START_SCREEN,
                    isHardDropping = false,
                    clearingLines = emptyList(),
                    hasSavedGame = true
                )
            }
            viewModelScope.launch { persistGameSnapshot(pausedSnapshot) }
        } else if (current.status == GameStatus.GAME_OVER) {
            cancelActiveTransitions()
            soundManager.stopBackgroundMusic()
            _state.update {
                it.copy(
                    grid = GameState.emptyGrid(),
                    clearingLines = emptyList(),
                    status = GameStatus.START_SCREEN,
                    isHardDropping = false
                )
            }
        }
    }

    fun onBackPressed(onExitApp: () -> Unit) {
        val current = _state.value
        when (current.multiplayerState) {
            MultiplayerState.CHOOSING -> {
                cancelMultiplayerMenu()
                return
            }
            MultiplayerState.WAITING_FOR_OPPONENT -> {
                if (!current.isLobbyMinimized) {
                    requestCloseWaitingLobby()
                    return
                }
            }
            MultiplayerState.PLAYING_NETWORK -> {
                requestLeaveMultiplayerMatch()
                return
            }
            MultiplayerState.INACTIVE -> Unit
        }
        if ((current.status == GameStatus.PLAYING || current.status == GameStatus.PAUSED) && !current.hasSavedGame) {
            pauseGame()
            _state.update { it.copy(showExitDialog = true) }
        } else {
            onExitApp()
        }
    }

    fun cancelExit() {
        _state.update { it.copy(showExitDialog = false) }
    }

    fun saveCurrentGame() {
        val snapshot = _state.value
        if (snapshot.multiplayerState == MultiplayerState.PLAYING_NETWORK) return
        viewModelScope.launch {
            persistGameSnapshot(snapshot)
            _state.update { it.copy(hasSavedGame = true) }
        }
    }

    fun saveAndExit(onExitApp: () -> Unit) {
        val snapshot = _state.value
        multiplayerRepository.leaveActiveRoom()
        viewModelScope.launch {
            persistGameSnapshot(snapshot)
            onExitApp()
        }
    }

    fun exitWithoutSaving(onExitApp: () -> Unit) {
        multiplayerRepository.leaveActiveRoom()
        viewModelScope.launch {
            settingsStore.clearSavedGame()
            onExitApp()
        }
    }

    private suspend fun persistGameSnapshot(snapshot: GameState) {
        settingsStore.saveGameState(
            SavedGameData(
                gridSerialized = TetrisEngine.serializeGrid(snapshot.grid),
                score = snapshot.score,
                level = snapshot.level,
                linesCleared = snapshot.linesCleared,
                currentPieceName = snapshot.currentTetromino.name,
                nextPieceName = snapshot.nextTetromino.name,
                hardDropsCount = snapshot.hardDropsCount,
                piecesPlaced = snapshot.piecesPlaced,
                rotationsCount = snapshot.rotationsCount,
                sessionAchievementsUnlocked = snapshot.sessionAchievementsUnlocked
            )
        )
    }

    fun resumeSavedGame() {
        viewModelScope.launch {
            val saved = settingsStore.loadSavedGame()
            val parsedGrid = saved?.let { TetrisEngine.deserializeGrid(it.gridSerialized) }

            if (saved == null || parsedGrid == null) {
                settingsStore.clearSavedGame()
                _state.update { it.copy(hasSavedGame = false) }
                startGame()
                return@launch
            }

            val keepMinimizedLobby = _state.value.multiplayerState == MultiplayerState.WAITING_FOR_OPPONENT &&
                _state.value.isLobbyMinimized
            cancelActiveTransitions()
            resetTimedEffects()
            if (!keepMinimizedLobby) {
                multiplayerRepository.leaveActiveRoom()
            }
            pieceRandom = Random.Default
            garbageRandom = Random.Default
            powerUpRandom = Random.Default
            historyRecordedForCurrentMatch = false

            val currentPiece = Tetromino.fromNameOrNull(saved.currentPieceName) ?: Tetromino.T
            val nextPiece = Tetromino.fromNameOrNull(saved.nextPieceName) ?: Tetromino.I
            val spawnX = GameConfig.spawnXFor(currentPiece.shape)

            _state.update { current ->
                current.copy(
                    grid = parsedGrid,
                    boardPowerUps = emptyMap(),
                    activePiecePowerUp = null,
                    score = saved.score,
                    level = saved.level,
                    linesCleared = saved.linesCleared,
                    currentTetromino = currentPiece,
                    nextTetromino = nextPiece,
                    currentShape = currentPiece.shape,
                    currentX = spawnX,
                    currentY = 0,
                    clearingLines = emptyList(),
                    isHardDropping = false,
                    hardDropsCount = saved.hardDropsCount,
                    piecesPlaced = saved.piecesPlaced,
                    rotationsCount = saved.rotationsCount,
                    sessionAchievementsUnlocked = saved.sessionAchievementsUnlocked,
                    status = GameStatus.PLAYING,
                    hasSavedGame = false,
                    multiplayerState = if (keepMinimizedLobby) MultiplayerState.WAITING_FOR_OPPONENT else MultiplayerState.INACTIVE,
                    multiplayerResult = MultiplayerResult.NONE,
                    roomCode = if (keepMinimizedLobby) current.roomCode else "",
                    isHost = if (keepMinimizedLobby) current.isHost else false,
                    myPlacement = 0,
                    pendingGarbage = 0,
                    opponents = emptyList(),
                    selectedTargetUid = null,
                    shields = 0,
                    powerUpBanner = null,
                    boardEffectPulse = null
                )
            }
            settingsStore.clearSavedGame()
            soundManager.playBackgroundMusic(_state.value.theme)
        }
    }

    fun openMultiplayerMenu() {
        val current = _state.value
        if (current.multiplayerState == MultiplayerState.WAITING_FOR_OPPONENT) {
            _state.update { it.copy(isLobbyMinimized = false) }
            return
        }
        if (current.multiplayerState == MultiplayerState.PLAYING_NETWORK &&
            (current.status == GameStatus.PLAYING || current.status == GameStatus.PAUSED || current.status == GameStatus.START_SCREEN)
        ) {
            requestLeaveMultiplayerMatch()
            return
        }

        if (current.multiplayerState == MultiplayerState.PLAYING_NETWORK) {
            leaveMultiplayerMatch()
        } else if (current.status == GameStatus.PAUSED || current.status == GameStatus.GAME_OVER) {
            returnToMainMenu()
        }

        _state.update { it.copy(multiplayerState = MultiplayerState.CHOOSING) }
    }

    fun cancelMultiplayerMenu() {
        multiplayerRepository.leaveActiveRoom()
        _state.update {
            it.copy(
                multiplayerState = MultiplayerState.INACTIVE,
                multiplayerResult = MultiplayerResult.NONE,
                roomCode = "",
                isHost = false,
                lobbyPlayerCount = 1,
                lobbyMembers = emptyList(),
                roomLoadingType = RoomLoadingType.NONE,
                isLobbyMinimized = false,
                showCloseLobbyConfirmDialog = false
            )
        }
    }

    fun createMultiplayerRoom(maxPlayers: Int, powerUpsEnabled: Boolean, rawNickname: String, onError: (String) -> Unit) {
        if (_state.value.roomLoadingType != RoomLoadingType.NONE) return
        val cleanNickname = MultiplayerRepository.sanitizeNicknameOrNull(rawNickname)
        if (cleanNickname == null) {
            onError(MultiplayerRepository.ERROR_NICKNAME_REQUIRED)
            return
        }
        setPlayerNickname(cleanNickname)
        _state.update { it.copy(roomLoadingType = RoomLoadingType.CREATING) }
        multiplayerRepository.createRoom(
            maxPlayers = maxPlayers,
            powerUpsEnabled = powerUpsEnabled,
            rawNickname = cleanNickname,
            onLobbyUpdate = ::handleLobbyUpdate,
            onLobbyClosed = ::cancelMultiplayerMenu,
            onMatchStarted = { session ->
                startFreshSession(matchSession = session, preserveChat = session.round > 1)
            },
            onRoomPauseChanged = ::handleRoomPauseChanged,
            onOpponentsUpdate = ::handleOpponentsUpdate,
            onChatUpdate = ::handleChatUpdate,
            onRoomDeleted = ::handleRoomDeleted,
            onError = { errKey ->
                _state.update { it.copy(roomLoadingType = RoomLoadingType.NONE) }
                onError(errKey)
            }
        )
    }

    fun joinMultiplayerRoom(code: String, rawNickname: String, onError: (String) -> Unit) {
        if (_state.value.roomLoadingType != RoomLoadingType.NONE) return
        val cleanNickname = MultiplayerRepository.sanitizeNicknameOrNull(rawNickname)
        if (cleanNickname == null) {
            onError(MultiplayerRepository.ERROR_NICKNAME_REQUIRED)
            return
        }
        setPlayerNickname(cleanNickname)
        _state.update { it.copy(roomLoadingType = RoomLoadingType.JOINING) }
        multiplayerRepository.joinRoom(
            rawCode = code,
            rawNickname = cleanNickname,
            onLobbyUpdate = ::handleLobbyUpdate,
            onLobbyClosed = ::cancelMultiplayerMenu,
            onMatchStarted = { session ->
                startFreshSession(matchSession = session, preserveChat = session.round > 1)
            },
            onRoomPauseChanged = ::handleRoomPauseChanged,
            onOpponentsUpdate = ::handleOpponentsUpdate,
            onChatUpdate = ::handleChatUpdate,
            onRoomDeleted = ::handleRoomDeleted,
            onError = { errKey ->
                _state.update { it.copy(roomLoadingType = RoomLoadingType.NONE) }
                onError(errKey)
            }
        )
    }

    fun startWaitingLobbyNow() {
        multiplayerRepository.startWaitingMatchNow()
    }

    private fun handleLobbyUpdate(update: LobbyUpdate) {
        val wasInNetworkMatch = _state.value.multiplayerState == MultiplayerState.PLAYING_NETWORK
        if (wasInNetworkMatch) {
            cancelActiveTransitions()
            resetTimedEffects()
            soundManager.stopBackgroundMusic()
        }
        _state.update {
            it.copy(
                status = if (wasInNetworkMatch) GameStatus.START_SCREEN else it.status,
                multiplayerState = MultiplayerState.WAITING_FOR_OPPONENT,
                multiplayerResult = if (wasInNetworkMatch) MultiplayerResult.NONE else it.multiplayerResult,
                isSpectating = if (wasInNetworkMatch) false else it.isSpectating,
                isLobbyMinimized = if (wasInNetworkMatch) false else it.isLobbyMinimized,
                opponents = if (wasInNetworkMatch) emptyList() else it.opponents,
                pendingGarbage = if (wasInNetworkMatch) 0 else it.pendingGarbage,
                roomCode = update.roomCode,
                maxPlayers = update.maxPlayers,
                lobbyPlayerCount = update.playerCount,
                powerUpsEnabled = update.powerUpsEnabled,
                isHost = update.isHost,
                lobbyMembers = update.members,
                roomLoadingType = RoomLoadingType.NONE
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        cancelActiveTransitions()
        bannerClearJob?.cancel()
        effectPulseClearJob?.cancel()
        chatToastClearJob?.cancel()
        multiplayerRepository.release()
        soundManager.release()
    }
}
