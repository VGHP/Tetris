package com.example.tetris.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.tetris.audio.SoundManager
import com.example.tetris.data.MatchSession
import com.example.tetris.data.MultiplayerRepository
import com.example.tetris.data.OpponentSnapshot
import com.example.tetris.data.SavedGameData
import com.example.tetris.data.SettingsStore
import com.example.tetris.domain.TetrisEngine
import com.example.tetris.model.AppLanguage
import com.example.tetris.model.AppTheme
import com.example.tetris.model.BoardCell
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
import com.example.tetris.model.Tetromino
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

class TetrisViewModel(application: Application) : AndroidViewModel(application) {

    private val _state = MutableStateFlow(GameState())
    val state: StateFlow<GameState> = _state.asStateFlow()

    private val currentBag = ArrayDeque<Tetromino>()
    private var pieceRandom: Random = Random.Default
    private var garbageRandom: Random = Random.Default

    private val settingsStore = SettingsStore(application)
    private val soundManager = SoundManager(application)
    private val multiplayerRepository = MultiplayerRepository()

    private var hardDropJob: Job? = null
    private var lineClearJob: Job? = null

    private var totalGarbageSent: Int = 0
    private var lastObservedOpponentGarbage: Int = 0
    private var historyRecordedForCurrentMatch: Boolean = false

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

    fun startGame() {
        multiplayerRepository.leaveActiveRoom()
        startFreshSession(matchSession = null)
    }

    fun restartGame() {
        multiplayerRepository.leaveActiveRoom()
        startFreshSession(matchSession = null)
    }

    private fun startFreshSession(matchSession: MatchSession?) {
        cancelActiveTransitions()
        currentBag.clear()
        totalGarbageSent = 0
        lastObservedOpponentGarbage = 0
        historyRecordedForCurrentMatch = false

        if (matchSession != null) {
            pieceRandom = Random(matchSession.seed)
            garbageRandom = Random(matchSession.seed xor 0x5A5A5A5AL)
        } else {
            pieceRandom = Random.Default
            garbageRandom = Random.Default
        }

        val firstPiece = popNextTetromino()
        val nextPiece = peekNextTetromino()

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
                status = GameStatus.PLAYING,
                isHardDropping = false,
                notificationAchievement = null,
                hardDropsCount = 0,
                piecesPlaced = 0,
                rotationsCount = 0,
                sessionAchievementsUnlocked = 0,
                showExitDialog = false,
                hasSavedGame = if (matchSession != null) current.hasSavedGame else false,
                multiplayerState = if (matchSession != null) MultiplayerState.PLAYING_NETWORK else MultiplayerState.INACTIVE,
                multiplayerResult = MultiplayerResult.NONE,
                roomCode = matchSession?.roomCode.orEmpty(),
                isHost = matchSession?.isHost ?: false,
                pendingGarbage = 0,
                opponent = OpponentState()
            )
        }

        if (matchSession == null) {
            viewModelScope.launch { settingsStore.clearSavedGame() }
        }
        soundManager.playBackgroundMusic(_state.value.theme)
    }

    fun pauseGame() {
        val current = _state.value
        if (current.status == GameStatus.PLAYING && current.multiplayerState != MultiplayerState.PLAYING_NETWORK) {
            hardDropJob?.cancel()
            hardDropJob = null
            _state.update { it.copy(status = GameStatus.PAUSED, isHardDropping = false) }
            soundManager.pauseBackgroundMusic()
        }
    }

    fun onAppBackgrounded() {
        val current = _state.value
        if (current.multiplayerState == MultiplayerState.PLAYING_NETWORK) {
            soundManager.pauseBackgroundMusic()
        } else if (current.status == GameStatus.PLAYING) {
            pauseGame()
        } else {
            soundManager.pauseBackgroundMusic()
        }
    }

    fun onAppResumed() {
        val current = _state.value
        if (current.multiplayerState == MultiplayerState.PLAYING_NETWORK && current.status == GameStatus.PLAYING) {
            soundManager.resumeBackgroundMusic(current.theme)
        }
    }

    fun resumeGame() {
        if (_state.value.status == GameStatus.PAUSED) {
            _state.update { it.copy(status = GameStatus.PLAYING, hasSavedGame = false) }
            viewModelScope.launch { settingsStore.clearSavedGame() }
            soundManager.resumeBackgroundMusic(_state.value.theme)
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
                val delayMs = GameConfig.dropDelayForLevel(_state.value.level)
                delay(delayMs.milliseconds)
                val current = _state.value
                if (current.status == GameStatus.PLAYING && !current.isHardDropping && current.clearingLines.isEmpty()) {
                    moveDown()
                }
            }
        }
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

        _state.update {
            it.copy(
                currentShape = result.shape,
                currentX = result.x,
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
        val linesToClear = TetrisEngine.findCompletedLines(updatedGrid)

        if (linesToClear.isNotEmpty()) {
            _state.update {
                it.copy(
                    grid = updatedGrid,
                    clearingLines = linesToClear,
                    isHardDropping = false
                )
            }

            lineClearJob?.cancel()
            lineClearJob = viewModelScope.launch {
                delay(GameConfig.LINE_CLEAR_ANIMATION_MS.milliseconds)
                val finalGrid = TetrisEngine.removeLines(updatedGrid, linesToClear.toSet())
                finalizeTurn(
                    baseState = _state.value,
                    finalGrid = finalGrid,
                    clearedCount = linesToClear.size,
                    isPerfectClear = TetrisEngine.isBoardEmpty(finalGrid)
                )
            }
        } else {
            finalizeTurn(
                baseState = lockedState,
                finalGrid = updatedGrid,
                clearedCount = 0,
                isPerfectClear = false
            )
        }
    }

    private fun finalizeTurn(
        baseState: GameState,
        finalGrid: List<List<BoardCell?>>,
        clearedCount: Int,
        isPerfectClear: Boolean
    ) {
        if (baseState.status == GameStatus.GAME_OVER) return

        val isNetworkMatch = baseState.multiplayerState == MultiplayerState.PLAYING_NETWORK
        val gainedScore = GameConfig.scoreForClearedLines(clearedCount, baseState.level)
        val newScore = baseState.score + gainedScore
        val newLevel = if (clearedCount > 0) GameConfig.levelForScore(newScore) else baseState.level
        val newLinesTotal = baseState.linesCleared + clearedCount
        val newHighScore = maxOf(baseState.highScore, newScore)

        if (newHighScore > baseState.highScore) {
            viewModelScope.launch { settingsStore.saveHighScore(newHighScore) }
        }

        var boardAfterGarbage = finalGrid
        var overflowedByGarbage = false
        var nextPendingGarbage = baseState.pendingGarbage

        if (isNetworkMatch) {
            val rawAttack = GameConfig.garbageForClearedLines(clearedCount, isPerfectClear)
            val resolution = TetrisEngine.resolveGarbageExchange(baseState.pendingGarbage, rawAttack)
            if (resolution.attackToSend > 0) {
                totalGarbageSent += resolution.attackToSend
            }
            if (clearedCount == 0 && resolution.remainingPending > 0) {
                val holeColumn = garbageRandom.nextInt(GameConfig.BOARD_COLS)
                val applied = TetrisEngine.applyGarbageLines(
                    grid = finalGrid,
                    lineCount = resolution.remainingPending,
                    holeColumn = holeColumn
                )
                boardAfterGarbage = applied.grid
                overflowedByGarbage = applied.overflowed
                nextPendingGarbage = 0
            } else {
                nextPendingGarbage = resolution.remainingPending
            }
        }

        val nextPiece = popNextTetromino()
        val upcomingPiece = peekNextTetromino()
        val spawnX = GameConfig.spawnXFor(nextPiece.shape)

        var nextState = baseState.copy(
            grid = boardAfterGarbage,
            clearingLines = emptyList(),
            currentTetromino = nextPiece,
            nextTetromino = upcomingPiece,
            currentShape = nextPiece.shape,
            currentX = spawnX,
            currentY = 0,
            score = newScore,
            highScore = newHighScore,
            linesCleared = newLinesTotal,
            level = newLevel,
            piecesPlaced = baseState.piecesPlaced + 1,
            isHardDropping = false,
            pendingGarbage = nextPendingGarbage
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

        val isGameOver = overflowedByGarbage || !TetrisEngine.isValidMove(boardAfterGarbage, nextPiece.shape, spawnX, 0)
        if (isGameOver) {
            nextState = nextState.copy(
                status = GameStatus.GAME_OVER,
                multiplayerResult = if (isNetworkMatch) MultiplayerResult.DEFEAT else MultiplayerResult.NONE
            )
            soundManager.stopBackgroundMusic()
            soundManager.playGameOver()
            if (!isNetworkMatch) {
                viewModelScope.launch { settingsStore.clearSavedGame() }
            }
        }

        _state.value = nextState

        if (isGameOver) {
            recordMatchHistory(
                finalState = nextState,
                mode = if (isNetworkMatch) GameMode.PVP else GameMode.SOLO,
                outcome = if (isNetworkMatch) MatchOutcome.DEFEAT else MatchOutcome.COMPLETED
            )
        }

        if (isNetworkMatch) {
            multiplayerRepository.publishPlayerState(
                score = newScore,
                linesCleared = newLinesTotal,
                level = newLevel,
                alive = !isGameOver,
                garbageSent = totalGarbageSent,
                grid = boardAfterGarbage
            )
        }
    }

    private fun recordMatchHistory(
        finalState: GameState,
        mode: GameMode,
        outcome: MatchOutcome
    ) {
        if (historyRecordedForCurrentMatch) return
        historyRecordedForCurrentMatch = true

        val entry = GameHistoryEntry(
            id = System.nanoTime(),
            timestampMillis = System.currentTimeMillis(),
            mode = mode,
            outcome = outcome,
            score = finalState.score,
            opponentScore = if (mode == GameMode.PVP) finalState.opponent.score else null,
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

    private fun handleOpponentUpdate(snapshot: OpponentSnapshot) {
        val current = _state.value
        if (current.multiplayerState != MultiplayerState.PLAYING_NETWORK) return

        val incomingGarbage = if (snapshot.garbageSent > lastObservedOpponentGarbage) {
            val delta = (snapshot.garbageSent - lastObservedOpponentGarbage).coerceIn(0, GameConfig.MAX_GARBAGE_PER_WAVE)
            lastObservedOpponentGarbage = snapshot.garbageSent
            delta
        } else {
            0
        }

        val updatedOpponent = OpponentState(
            score = snapshot.score,
            linesCleared = snapshot.linesCleared,
            level = snapshot.level,
            alive = snapshot.alive,
            connected = snapshot.connected,
            grid = snapshot.grid
        )

        val newPendingGarbage = (current.pendingGarbage + incomingGarbage).coerceAtMost(GameConfig.MAX_PENDING_GARBAGE)
        _state.update {
            it.copy(
                opponent = updatedOpponent,
                pendingGarbage = newPendingGarbage
            )
        }

        if (_state.value.status == GameStatus.PLAYING) {
            when {
                !snapshot.alive -> finishNetworkMatch(MultiplayerResult.VICTORY)
                !snapshot.connected -> finishNetworkMatch(MultiplayerResult.OPPONENT_LEFT)
            }
        }
    }

    private fun handleOpponentDisconnected() {
        val current = _state.value
        if (current.multiplayerState != MultiplayerState.PLAYING_NETWORK) return
        _state.update { it.copy(opponent = it.opponent.copy(connected = false)) }
        if (current.status == GameStatus.PLAYING) {
            finishNetworkMatch(MultiplayerResult.OPPONENT_LEFT)
        }
    }

    private fun finishNetworkMatch(result: MultiplayerResult) {
        cancelActiveTransitions()
        multiplayerRepository.markMatchFinished()
        soundManager.stopBackgroundMusic()

        val finishedState = _state.value.copy(
            status = GameStatus.GAME_OVER,
            isHardDropping = false,
            clearingLines = emptyList(),
            multiplayerResult = result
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

    fun leaveMultiplayerMatch() {
        val snapshot = _state.value
        if (snapshot.multiplayerState == MultiplayerState.PLAYING_NETWORK && snapshot.status == GameStatus.PLAYING) {
            recordMatchHistory(snapshot, GameMode.PVP, MatchOutcome.ABANDONED)
        }

        cancelActiveTransitions()
        multiplayerRepository.leaveActiveRoom()
        soundManager.stopBackgroundMusic()
        totalGarbageSent = 0
        lastObservedOpponentGarbage = 0
        pieceRandom = Random.Default
        garbageRandom = Random.Default

        _state.update {
            it.copy(
                grid = GameState.emptyGrid(),
                clearingLines = emptyList(),
                status = GameStatus.START_SCREEN,
                isHardDropping = false,
                multiplayerState = MultiplayerState.INACTIVE,
                multiplayerResult = MultiplayerResult.NONE,
                roomCode = "",
                isHost = false,
                pendingGarbage = 0,
                opponent = OpponentState()
            )
        }
    }

    fun returnToMainMenu() {
        val current = _state.value
        if (current.multiplayerState == MultiplayerState.PLAYING_NETWORK) {
            leaveMultiplayerMatch()
            return
        }
        if (current.multiplayerState == MultiplayerState.CHOOSING || current.multiplayerState == MultiplayerState.WAITING_FOR_OPPONENT) {
            cancelMultiplayerMenu()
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
            MultiplayerState.CHOOSING, MultiplayerState.WAITING_FOR_OPPONENT -> {
                cancelMultiplayerMenu()
                return
            }
            MultiplayerState.PLAYING_NETWORK -> {
                leaveMultiplayerMatch()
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
        viewModelScope.launch {
            persistGameSnapshot(snapshot)
            onExitApp()
        }
    }

    fun exitWithoutSaving(onExitApp: () -> Unit) {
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

            cancelActiveTransitions()
            multiplayerRepository.leaveActiveRoom()
            pieceRandom = Random.Default
            garbageRandom = Random.Default
            historyRecordedForCurrentMatch = false

            val currentPiece = Tetromino.fromNameOrNull(saved.currentPieceName) ?: Tetromino.T
            val nextPiece = Tetromino.fromNameOrNull(saved.nextPieceName) ?: Tetromino.I
            val spawnX = GameConfig.spawnXFor(currentPiece.shape)

            _state.update { current ->
                current.copy(
                    grid = parsedGrid,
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
                    multiplayerState = MultiplayerState.INACTIVE,
                    multiplayerResult = MultiplayerResult.NONE,
                    roomCode = "",
                    isHost = false,
                    pendingGarbage = 0,
                    opponent = OpponentState()
                )
            }
            settingsStore.clearSavedGame()
            soundManager.playBackgroundMusic(_state.value.theme)
        }
    }

    fun openMultiplayerMenu() {
        val current = _state.value
        if (current.multiplayerState == MultiplayerState.PLAYING_NETWORK && current.status == GameStatus.PLAYING) {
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
                isHost = false
            )
        }
    }

    fun createMultiplayerRoom(onError: (String) -> Unit) {
        multiplayerRepository.createRoom(
            onRoomCreated = { code ->
                _state.update {
                    it.copy(
                        multiplayerState = MultiplayerState.WAITING_FOR_OPPONENT,
                        roomCode = code,
                        isHost = true
                    )
                }
            },
            onMatchStarted = { session ->
                startFreshSession(matchSession = session)
            },
            onOpponentUpdate = ::handleOpponentUpdate,
            onOpponentDisconnected = ::handleOpponentDisconnected,
            onError = onError
        )
    }

    fun joinMultiplayerRoom(code: String, onError: (String) -> Unit) {
        multiplayerRepository.joinRoom(
            rawCode = code,
            onMatchStarted = { session ->
                startFreshSession(matchSession = session)
            },
            onOpponentUpdate = ::handleOpponentUpdate,
            onOpponentDisconnected = ::handleOpponentDisconnected,
            onError = onError
        )
    }

    override fun onCleared() {
        super.onCleared()
        cancelActiveTransitions()
        multiplayerRepository.release()
        soundManager.release()
    }
}
