package com.example.tetris

import com.example.tetris.data.MultiplayerRepository
import com.example.tetris.domain.TetrisEngine
import com.example.tetris.model.AppLanguage
import com.example.tetris.model.AppTheme
import com.example.tetris.model.BoardCell
import com.example.tetris.model.GameConfig
import com.example.tetris.model.GameHistoryCodec
import com.example.tetris.model.GameHistoryEntry
import com.example.tetris.model.GameMode
import com.example.tetris.model.GameState
import com.example.tetris.model.Locales
import com.example.tetris.model.MatchOutcome
import com.example.tetris.model.OpponentState
import com.example.tetris.model.PiecePowerUp
import com.example.tetris.model.PowerUpType
import com.example.tetris.model.Tetromino
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class TetrisEngineTest {

    @Test
    fun rotateClockwise_fourRotationsRestoreAllTetrominoes() {
        for (tetromino in Tetromino.entries) {
            var shape = tetromino.shape
            repeat(4) {
                shape = TetrisEngine.rotateClockwise(shape)
            }
            assertEquals("4 rotations failed for ${tetromino.name}", tetromino.shape, shape)
        }
    }

    @Test
    fun tryRotateWithWallKick_shiftsAwayFromWallAndReturnsNullWhenBlocked() {
        val grid = GameState.emptyGrid()
        val verticalI = TetrisEngine.rotateClockwise(Tetromino.I.shape)
        val kicked = TetrisEngine.tryRotateWithWallKick(
            grid = grid,
            shape = verticalI,
            currentX = GameConfig.BOARD_COLS - 1,
            currentY = 4
        )
        assertNotNull(kicked)
        assertTrue(kicked!!.x <= GameConfig.BOARD_COLS - 4)
        assertTrue(TetrisEngine.isValidMove(grid, kicked.shape, kicked.x, 4))

        val fullyBlocked = List(GameConfig.BOARD_ROWS) { List<BoardCell?>(GameConfig.BOARD_COLS) { BoardCell.GARBAGE } }
        assertNull(TetrisEngine.tryRotateWithWallKick(fullyBlocked, Tetromino.T.shape, 5, 5))
    }

    @Test
    fun isValidMove_allowsNegativeYSpawnAndRejectsInvalidGridShape() {
        val empty = GameState.emptyGrid()
        assertTrue(TetrisEngine.isValidMove(empty, Tetromino.T.shape, 6, -1))
        assertFalse(TetrisEngine.isValidMove(empty, Tetromino.T.shape, -1, 0))
        assertFalse(TetrisEngine.isValidMove(empty, Tetromino.T.shape, GameConfig.BOARD_COLS, 0))
        assertFalse(TetrisEngine.isValidMove(emptyList(), Tetromino.T.shape, 5, 5))
    }

    @Test
    fun calculateGhostY_stopsAboveFloorOrOccupiedCell() {
        val emptyGrid = GameState.emptyGrid()
        val ghostOnEmpty = TetrisEngine.calculateGhostY(emptyGrid, Tetromino.O.shape, 5, 0)
        assertEquals(GameConfig.BOARD_ROWS - 2, ghostOnEmpty)

        val gridWithObstacle = TetrisEngine.placePiece(emptyGrid, Tetromino.I, Tetromino.I.shape, 4, 10)
        val ghostAboveObstacle = TetrisEngine.calculateGhostY(gridWithObstacle, Tetromino.O.shape, 5, 0)
        assertEquals(8, ghostAboveObstacle)
    }

    @Test
    fun lineClearAndRemoveLines_handlesNonContiguousRowsAndOutOfBoundsIndices() {
        val fullRow = List<BoardCell?>(GameConfig.BOARD_COLS) { BoardCell.I }
        val markerRow = List<BoardCell?>(GameConfig.BOARD_COLS) { col -> if (col == 0) BoardCell.T else null }
        val emptyRow = List<BoardCell?>(GameConfig.BOARD_COLS) { null }

        val grid = MutableList(GameConfig.BOARD_ROWS) { emptyRow }
        grid[GameConfig.BOARD_ROWS - 1] = fullRow
        grid[GameConfig.BOARD_ROWS - 2] = markerRow
        grid[GameConfig.BOARD_ROWS - 3] = fullRow

        val completed = TetrisEngine.findCompletedLines(grid)
        assertEquals(listOf(GameConfig.BOARD_ROWS - 3, GameConfig.BOARD_ROWS - 1), completed)

        val cleared = TetrisEngine.removeLines(grid, completed.toSet() + setOf(-1, 999))
        assertEquals(GameConfig.BOARD_ROWS, cleared.size)
        assertTrue(cleared.all { it.size == GameConfig.BOARD_COLS })
        assertEquals(BoardCell.T, cleared[GameConfig.BOARD_ROWS - 1][0])
        assertTrue(cleared[GameConfig.BOARD_ROWS - 2].all { it == null })
    }

    @Test
    fun gridSerialization_roundTripsAndRejectsCorruptInput() {
        val grid = TetrisEngine.placePiece(GameState.emptyGrid(), Tetromino.T, Tetromino.T.shape, 6, 12)
        val serialized = TetrisEngine.serializeGrid(grid)
        val deserialized = TetrisEngine.deserializeGrid(serialized)

        assertEquals(grid, deserialized)
        assertNull(TetrisEngine.deserializeGrid(""))
        assertNull(TetrisEngine.deserializeGrid("T,I;O"))
        assertNull(TetrisEngine.deserializeGrid(serialized.replace("T", "INVALID")))
    }

    @Test
    fun compactBoardEncoding_roundTripsWithGarbageAndRejectsMalformedPayloads() {
        val withPiece = TetrisEngine.placePiece(GameState.emptyGrid(), Tetromino.Z, Tetromino.Z.shape, 4, 10)
        val withGarbage = TetrisEngine.applyGarbageLines(withPiece, lineCount = 2, holeColumn = 3).grid

        val encoded = TetrisEngine.encodeCompactBoard(withGarbage)
        assertEquals(GameConfig.BOARD_CELL_COUNT, encoded.length)
        assertEquals(withGarbage, TetrisEngine.decodeCompactBoard(encoded))

        assertNull(TetrisEngine.decodeCompactBoard(""))
        assertNull(TetrisEngine.decodeCompactBoard(".".repeat(100)))
        assertNull(TetrisEngine.decodeCompactBoard("X" + ".".repeat(GameConfig.BOARD_CELL_COUNT - 1)))
    }

    @Test
    fun garbageExchangeAndApplication_handlesCancellationClampingAndOverflow() {
        val canceledAll = TetrisEngine.resolveGarbageExchange(pendingGarbage = 2, rawAttack = 4)
        assertEquals(0, canceledAll.remainingPending)
        assertEquals(2, canceledAll.attackToSend)

        val exactCancel = TetrisEngine.resolveGarbageExchange(pendingGarbage = 3, rawAttack = 3)
        assertEquals(0, exactCancel.remainingPending)
        assertEquals(0, exactCancel.attackToSend)

        val negativeGuarded = TetrisEngine.resolveGarbageExchange(pendingGarbage = -5, rawAttack = -2)
        assertEquals(0, negativeGuarded.remainingPending)
        assertEquals(0, negativeGuarded.attackToSend)

        assertEquals(0, GameConfig.garbageForClearedLines(1, isPerfectClear = false))
        assertEquals(4, GameConfig.garbageForClearedLines(1, isPerfectClear = true))
        assertEquals(1, GameConfig.garbageForClearedLines(2, isPerfectClear = false))
        assertEquals(2, GameConfig.garbageForClearedLines(3, isPerfectClear = false))
        assertEquals(4, GameConfig.garbageForClearedLines(4, isPerfectClear = false))
        assertEquals(8, GameConfig.garbageForClearedLines(4, isPerfectClear = true))

        val empty = GameState.emptyGrid()
        val applied = TetrisEngine.applyGarbageLines(empty, lineCount = 3, holeColumn = 999)
        assertFalse(applied.overflowed)
        assertEquals(GameConfig.BOARD_ROWS, applied.grid.size)
        for (rowIdx in GameConfig.BOARD_ROWS - 3 until GameConfig.BOARD_ROWS) {
            assertNull(applied.grid[rowIdx][GameConfig.BOARD_COLS - 1])
            assertEquals(GameConfig.BOARD_COLS - 1, applied.grid[rowIdx].count { it == BoardCell.GARBAGE })
        }

        val topOccupied = TetrisEngine.placePiece(empty, Tetromino.O, Tetromino.O.shape, 6, 0)
        val overflowed = TetrisEngine.applyGarbageLines(topOccupied, lineCount = 1, holeColumn = 0)
        assertTrue(overflowed.overflowed)
    }

    @Test
    fun powerUpPickAndFullRotationCycle_staysOnOccupiedCells() {
        assertEquals(15, PowerUpType.entries.size)
        assertEquals(8, PowerUpType.attacks.size)
        assertEquals(7, PowerUpType.buffs.size)

        val random = Random(123)
        assertNull(TetrisEngine.pickPiecePowerUp(emptyList(), random))
        assertNull(TetrisEngine.pickPiecePowerUp(listOf(listOf(0, 0)), random))

        for (tetromino in Tetromino.entries) {
            val picked = TetrisEngine.pickPiecePowerUp(tetromino.shape, random)!!
            assertEquals(1, tetromino.shape[picked.localRow][picked.localCol])

            var shape = tetromino.shape
            var currentPu: PiecePowerUp? = picked
            repeat(4) {
                currentPu = TetrisEngine.rotatePiecePowerUp(currentPu, shape.size)
                shape = TetrisEngine.rotateClockwise(shape)
                val rotated = currentPu
                assertNotNull(rotated)
                assertEquals(1, shape[rotated!!.localRow][rotated.localCol])
            }
            assertEquals(picked, currentPu)
        }
        assertNull(TetrisEngine.rotatePiecePowerUp(PiecePowerUp(0, 0, PowerUpType.SHIELD), oldRowCount = 0))
    }

    @Test
    fun powerUpShifting_handlesNonContiguousLineClearsGarbageAndBounds() {
        val outOfBounds = TetrisEngine.lockPiecePowerUp(
            emptyMap(),
            PiecePowerUp(0, 0, PowerUpType.SHIELD),
            posX = -2,
            posY = 5
        )
        assertTrue(outOfBounds.isEmpty())

        val map = mapOf(
            (18 to 4) to PowerUpType.SLOW_MO,
            (20 to 2) to PowerUpType.BOARD_SWAP,
            (21 to 5) to PowerUpType.BOMB_PIECE,
            (23 to 7) to PowerUpType.SHIELD
        )
        val clearedLines = setOf(20, 23)
        val extracted = TetrisEngine.extractPowerUpsOnLines(map, clearedLines).toSet()
        assertEquals(setOf(PowerUpType.BOARD_SWAP, PowerUpType.SHIELD), extracted)

        val shiftedAfterClear = TetrisEngine.shiftPowerUpsAfterLineClear(map, clearedLines)
        assertEquals(
            mapOf(
                (20 to 4) to PowerUpType.SLOW_MO,
                (22 to 5) to PowerUpType.BOMB_PIECE
            ),
            shiftedAfterClear
        )

        val shiftedAfterGarbage = TetrisEngine.shiftPowerUpsAfterGarbage(
            mapOf((1 to 3) to PowerUpType.SHIELD, (10 to 5) to PowerUpType.LINE_LASER),
            lineCount = 2
        )
        assertEquals(mapOf((8 to 5) to PowerUpType.LINE_LASER), shiftedAfterGarbage)
    }

    @Test
    fun powerUpBoardMutations_handleEdgeCasesAndMalformedGridsSafely() {
        val random = Random(42)
        val baseWithGarbage = TetrisEngine.applyGarbageLines(GameState.emptyGrid(), lineCount = 4, holeColumn = 5).grid
        val baseCount = baseWithGarbage.sumOf { row -> row.count { it != null } }

        val meteor = TetrisEngine.applyMeteorClutter(baseWithGarbage, emptyMap(), count = 4, random = random)
        assertEquals(baseCount + 4, meteor.grid.sumOf { row -> row.count { it != null } })
        assertTrue(meteor.grid.take(3).all { row -> row.all { it == null } })
        assertEquals(baseWithGarbage, TetrisEngine.applyMeteorClutter(baseWithGarbage, emptyMap(), count = 0, random = random).grid)

        val puOnBottom = mapOf((GameConfig.BOARD_ROWS - 1 to 0) to PowerUpType.SHIELD)
        val cheese = TetrisEngine.applySwissCheese(baseWithGarbage, puOnBottom, holesCount = 3, random = random)
        assertEquals(baseCount - 3, cheese.grid.sumOf { row -> row.count { it != null } })
        for ((pos, _) in cheese.boardPowerUps) {
            assertNotNull(cheese.grid[pos.first][pos.second])
        }

        val laserEmpty = TetrisEngine.applyLineLaser(GameState.emptyGrid(), emptyMap())
        assertNull(laserEmpty.affectedRow)
        val laser = TetrisEngine.applyLineLaser(baseWithGarbage, mapOf((20 to 1) to PowerUpType.SLOW_MO))
        assertEquals(GameConfig.BOARD_ROWS - 1, laser.affectedRow)
        assertEquals(mapOf((21 to 1) to PowerUpType.SLOW_MO), laser.boardPowerUps)

        val noGarbageGrid = TetrisEngine.placePiece(GameState.emptyGrid(), Tetromino.I, Tetromino.I.shape, 0, 23)
        val purgeNoOp = TetrisEngine.applyGarbagePurge(noGarbageGrid, emptyMap(), maxRows = 2)
        assertEquals(noGarbageGrid, purgeNoOp.grid)
        val purge = TetrisEngine.applyGarbagePurge(baseWithGarbage, mapOf((20 to 1) to PowerUpType.SHIELD), maxRows = 2)
        assertTrue(purge.grid.sumOf { row -> row.count { it != null } } < baseCount)
        assertEquals(mapOf((22 to 1) to PowerUpType.SHIELD), purge.boardPowerUps)

        val zap = TetrisEngine.applyBlockZap(baseWithGarbage, emptyMap(), count = 5, random = random)
        assertEquals(baseCount - 5, zap.grid.sumOf { row -> row.count { it != null } })

        val quake = TetrisEngine.applyQuakeShift(baseWithGarbage, mapOf((22 to 0) to PowerUpType.SHIELD), random = random)
        assertEquals(baseCount, quake.grid.sumOf { row -> row.count { it != null } })
        assertEquals(1, quake.boardPowerUps.size)
        val shiftedPos = quake.boardPowerUps.keys.first()
        assertEquals(22, shiftedPos.first)
        assertTrue(shiftedPos.second == 1 || shiftedPos.second == GameConfig.BOARD_COLS - 1)

        val topFilled = TetrisEngine.placePiece(baseWithGarbage, Tetromino.O, Tetromino.O.shape, 6, 0)
        val sanitized = TetrisEngine.sanitizeSwappedBoardForSpawn(topFilled)
        assertTrue(sanitized[0].all { it == null })
        assertTrue(sanitized[1].all { it == null })
        assertEquals(GameConfig.BOARD_ROWS, TetrisEngine.sanitizeSwappedBoardForSpawn(emptyList()).size)

        val badGrid = listOf(listOf<BoardCell?>(BoardCell.I))
        assertEquals(badGrid, TetrisEngine.applyMeteorClutter(badGrid, emptyMap(), 3, random).grid)
        assertEquals(badGrid, TetrisEngine.applySwissCheese(badGrid, emptyMap(), 3, random).grid)
        assertEquals(badGrid, TetrisEngine.applyQuakeShift(badGrid, emptyMap(), random).grid)
        assertEquals(badGrid, TetrisEngine.applyLineLaser(badGrid, emptyMap()).grid)
        assertEquals(badGrid, TetrisEngine.applyBlockZap(badGrid, emptyMap(), 3, random).grid)
        assertEquals(badGrid, TetrisEngine.applyGarbagePurge(badGrid, emptyMap(), 2).grid)
    }

    @Test
    fun scoringAndSpeedModifiers_handleCancellationAndClamping() {
        assertEquals(100, GameConfig.scoreForClearedLines(1, 1))
        assertEquals(100, GameConfig.scoreForClearedLines(1, -5))
        assertEquals(1600, GameConfig.scoreForClearedLines(4, 2))
        assertEquals(0, GameConfig.scoreForClearedLines(0, 5))
        assertEquals(1, GameConfig.levelForScore(-100))
        assertEquals(1, GameConfig.levelForScore(0))
        assertEquals(2, GameConfig.levelForScore(1000))

        val normal = GameConfig.dropDelayForLevel(1)
        val turbo = GameConfig.dropDelayForLevel(1, turboActive = true)
        val slow = GameConfig.dropDelayForLevel(1, slowMoActive = true)
        val both = GameConfig.dropDelayForLevel(1, turboActive = true, slowMoActive = true)
        assertTrue(turbo < normal)
        assertTrue(slow > normal)
        assertEquals(normal, both)
        assertTrue(GameConfig.dropDelayForLevel(99, turboActive = true) >= 70L)
    }

    @Test
    fun primaryOpponentSelection_prefersAliveSelectedThenHighestScoreAlive() {
        val opp1 = OpponentState(uid = "u1", slot = 2, score = 500, alive = true, connected = true)
        val opp2 = OpponentState(uid = "u2", slot = 3, score = 1500, alive = true, connected = true)
        val oppDead = OpponentState(uid = "u3", slot = 4, score = 9000, alive = false, connected = true)

        val targetingOpp1 = GameState(opponents = listOf(opp1, opp2, oppDead), selectedTargetUid = "u1")
        assertEquals("u1", targetingOpp1.primaryOpponent?.uid)

        val targetingDead = GameState(opponents = listOf(opp1, opp2, oppDead), selectedTargetUid = "u3")
        assertEquals("u2", targetingDead.primaryOpponent?.uid)

        val allDead = GameState(opponents = listOf(oppDead), selectedTargetUid = null)
        assertEquals("u3", allDead.primaryOpponent?.uid)
    }

    @Test
    fun evaluateAchievements_unlocksOnceAndNeverDuplicatesNotifications() {
        val initial = GameState(
            score = 1000,
            level = 2,
            linesCleared = 4,
            hardDropsCount = 10,
            piecesPlaced = 50,
            rotationsCount = 100,
            achievements = Locales.getAchievements(AppLanguage.EN, emptySet())
        )
        val firstEval = TetrisEngine.evaluateAchievements(initial, clearedThisTurn = 4, isPerfectClear = true)

        assertTrue(1 in firstEval.newlyUnlockedIds)
        assertTrue(5 in firstEval.newlyUnlockedIds)
        assertTrue(9 in firstEval.newlyUnlockedIds)
        assertTrue(15 in firstEval.newlyUnlockedIds)
        assertTrue(16 in firstEval.newlyUnlockedIds)
        assertTrue(17 in firstEval.newlyUnlockedIds)
        assertTrue(19 in firstEval.newlyUnlockedIds)
        assertTrue(20 in firstEval.newlyUnlockedIds)
        assertNotNull(firstEval.firstNotification)

        val secondEval = TetrisEngine.evaluateAchievements(
            initial.copy(achievements = firstEval.achievements),
            clearedThisTurn = 4,
            isPerfectClear = true
        )
        assertTrue(secondEval.newlyUnlockedIds.isEmpty())
        assertNull(secondEval.firstNotification)
    }

    @Test
    fun roomCodeValidation_rejectsPathTraversalAndInvalidFormats() {
        assertTrue(MultiplayerRepository.isValidRoomCode("AB23CD"))
        assertTrue(MultiplayerRepository.isValidRoomCode(MultiplayerRepository.normalizeRoomCode("  ab23cd  ")))
        assertFalse(MultiplayerRepository.isValidRoomCode(""))
        assertFalse(MultiplayerRepository.isValidRoomCode("1234"))
        assertFalse(MultiplayerRepository.isValidRoomCode("../adm"))
        assertFalse(MultiplayerRepository.isValidRoomCode("A#B\$C."))
        assertFalse(MultiplayerRepository.isValidRoomCode("A0O1IL"))
    }

    @Test
    fun chatAndNicknameSanitization_stripsControlCharsCapsLengthAndRejectsBlank() {
        assertNull(MultiplayerRepository.sanitizeChatMessage("   \n\t  "))
        assertEquals("Hello world!", MultiplayerRepository.sanitizeChatMessage("  Hello\n\tworld!  "))
        val longInput = "A".repeat(200)
        assertEquals(MultiplayerRepository.MAX_CHAT_MESSAGE_LENGTH, MultiplayerRepository.sanitizeChatMessage(longInput)?.length)
        assertEquals("Clean", MultiplayerRepository.sanitizeChatMessage("Cle\u0000an"))

        assertNull(MultiplayerRepository.sanitizeNicknameOrNull("   \n\t "))
        assertEquals("Alex", MultiplayerRepository.sanitizeNicknameOrNull("  Alex\t "))
        assertEquals("P2", MultiplayerRepository.sanitizeNickname("   \n ", fallbackSlot = 2))
        assertEquals("P4", MultiplayerRepository.sanitizeNickname("", fallbackSlot = 99))
        assertEquals(
            MultiplayerRepository.MAX_NICKNAME_LENGTH,
            MultiplayerRepository.sanitizeNickname("VeryLongPlayerNickname12345", fallbackSlot = 1).length
        )
    }

    @Test
    fun gameHistoryCodec_roundTripsAndRejectsMalformedOpponentScore() {
        val solo = GameHistoryEntry(
            id = 1L,
            timestampMillis = 1_700_000_000_000L,
            mode = GameMode.SOLO,
            outcome = MatchOutcome.COMPLETED,
            score = 4200,
            opponentScore = null,
            level = 5,
            linesCleared = 22,
            achievementsUnlockedInGame = 3
        )
        val pvp = GameHistoryEntry(
            id = 2L,
            timestampMillis = 1_700_000_050_000L,
            mode = GameMode.PVP,
            outcome = MatchOutcome.VICTORY,
            score = 2600,
            opponentScore = 1800,
            level = 3,
            linesCleared = 12,
            achievementsUnlockedInGame = 1
        )

        val encoded = GameHistoryCodec.encode(listOf(pvp, solo))
        assertEquals(listOf(pvp, solo), GameHistoryCodec.decode(encoded))

        val withCorrupt = listOf(
            encoded,
            "corrupt|line",
            "v2|9|100|SOLO|COMPLETED|10||1|1|0",
            "v1|3|100|BAD|VICTORY|10||1|1|0",
            "v1|4|100|PVP|VICTORY|10|NOT_A_NUM|1|1|0"
        ).joinToString("\n")
        assertEquals(listOf(pvp, solo), GameHistoryCodec.decode(withCorrupt))

        val oversized = (1..70).map { i -> solo.copy(id = i.toLong(), score = i * 100) }
        val capped = GameHistoryCodec.decode(GameHistoryCodec.encode(oversized))
        assertEquals(GameHistoryCodec.MAX_HISTORY_ENTRIES, capped.size)
        assertEquals(1L, capped.first().id)
    }

    @Test
    fun locales_haveAllThemesPowerUpsAndAchievementsLocalized() {
        for (theme in AppTheme.entries) {
            val key = "theme_${theme.name.lowercase()}"
            assertTrue(Locales.t(key, AppLanguage.EN) != key)
            assertTrue(Locales.t(key, AppLanguage.RU) != key)
        }
        for (pu in PowerUpType.entries) {
            assertTrue(Locales.t(pu.titleKey, AppLanguage.EN) != pu.titleKey)
            assertTrue(Locales.t(pu.titleKey, AppLanguage.RU) != pu.titleKey)
            assertTrue(Locales.t(pu.descKey, AppLanguage.EN) != pu.descKey)
            assertTrue(Locales.t(pu.descKey, AppLanguage.RU) != pu.descKey)
        }
        assertEquals(20, Locales.getAchievements(AppLanguage.EN, emptySet()).size)
        assertEquals(20, Locales.getAchievements(AppLanguage.RU, emptySet()).size)
    }
}
