package com.example.tetris

import com.example.tetris.data.MultiplayerRepository
import com.example.tetris.domain.TetrisEngine
import com.example.tetris.model.AppLanguage
import com.example.tetris.model.BoardCell
import com.example.tetris.model.GameConfig
import com.example.tetris.model.GameHistoryCodec
import com.example.tetris.model.GameHistoryEntry
import com.example.tetris.model.GameMode
import com.example.tetris.model.GameState
import com.example.tetris.model.Locales
import com.example.tetris.model.MatchOutcome
import com.example.tetris.model.Tetromino
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TetrisEngineTest {

    @Test
    fun rotateClockwise_rotatesTShapeCorrectly() {
        val rotated = TetrisEngine.rotateClockwise(Tetromino.T.shape)
        val expected = listOf(
            listOf(1, 0),
            listOf(1, 1),
            listOf(1, 0)
        )
        assertEquals(expected, rotated)
    }

    @Test
    fun tryRotateWithWallKick_shiftsPieceAwayFromRightWall() {
        val grid = GameState.emptyGrid()
        val verticalI = TetrisEngine.rotateClockwise(Tetromino.I.shape)
        val result = TetrisEngine.tryRotateWithWallKick(
            grid = grid,
            shape = verticalI,
            currentX = GameConfig.BOARD_COLS - 1,
            currentY = 4
        )
        assertNotNull(result)
        assertTrue(result!!.x <= GameConfig.BOARD_COLS - 4)
        assertTrue(TetrisEngine.isValidMove(grid, result.shape, result.x, 4))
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
    fun lineClearAndRemoveLines_clearsFullRowsAndPreservesBoardDimensions() {
        val fullRow = List<BoardCell?>(GameConfig.BOARD_COLS) { BoardCell.I }
        val grid = List(GameConfig.BOARD_ROWS - 1) { List<BoardCell?>(GameConfig.BOARD_COLS) { null } } + listOf(fullRow)

        val completed = TetrisEngine.findCompletedLines(grid)
        assertEquals(listOf(GameConfig.BOARD_ROWS - 1), completed)

        val cleared = TetrisEngine.removeLines(grid, completed.toSet())
        assertEquals(GameConfig.BOARD_ROWS, cleared.size)
        assertTrue(cleared.all { it.size == GameConfig.BOARD_COLS })
        assertTrue(TetrisEngine.isBoardEmpty(cleared))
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
    fun garbageExchangeAndApplication_handlesCancellationAndOverflow() {
        val canceledAll = TetrisEngine.resolveGarbageExchange(pendingGarbage = 2, rawAttack = 4)
        assertEquals(0, canceledAll.remainingPending)
        assertEquals(2, canceledAll.attackToSend)

        val partiallyCanceled = TetrisEngine.resolveGarbageExchange(pendingGarbage = 5, rawAttack = 2)
        assertEquals(3, partiallyCanceled.remainingPending)
        assertEquals(0, partiallyCanceled.attackToSend)

        assertEquals(0, GameConfig.garbageForClearedLines(1, isPerfectClear = false))
        assertEquals(1, GameConfig.garbageForClearedLines(2, isPerfectClear = false))
        assertEquals(2, GameConfig.garbageForClearedLines(3, isPerfectClear = false))
        assertEquals(4, GameConfig.garbageForClearedLines(4, isPerfectClear = false))
        assertEquals(8, GameConfig.garbageForClearedLines(4, isPerfectClear = true))

        val empty = GameState.emptyGrid()
        val applied = TetrisEngine.applyGarbageLines(empty, lineCount = 3, holeColumn = 7)
        assertFalse(applied.overflowed)
        assertEquals(GameConfig.BOARD_ROWS, applied.grid.size)
        for (rowIdx in GameConfig.BOARD_ROWS - 3 until GameConfig.BOARD_ROWS) {
            assertNull(applied.grid[rowIdx][7])
            assertEquals(GameConfig.BOARD_COLS - 1, applied.grid[rowIdx].count { it == BoardCell.GARBAGE })
        }

        val topOccupied = TetrisEngine.placePiece(empty, Tetromino.O, Tetromino.O.shape, 6, 0)
        val overflowed = TetrisEngine.applyGarbageLines(topOccupied, lineCount = 1, holeColumn = 0)
        assertTrue(overflowed.overflowed)
    }

    @Test
    fun scoringAndLeveling_computesExpectedValues() {
        assertEquals(100, GameConfig.scoreForClearedLines(1, 1))
        assertEquals(1600, GameConfig.scoreForClearedLines(4, 2))
        assertEquals(0, GameConfig.scoreForClearedLines(0, 5))
        assertEquals(1, GameConfig.levelForScore(0))
        assertEquals(2, GameConfig.levelForScore(1000))
        assertEquals(GameConfig.MIN_DROP_DELAY_MS, GameConfig.dropDelayForLevel(50))
    }

    @Test
    fun evaluateAchievements_unlocksExpectedAchievementsSafely() {
        val state = GameState(
            score = 1000,
            level = 2,
            linesCleared = 4,
            achievements = Locales.getAchievements(AppLanguage.EN, emptySet())
        )
        val evaluation = TetrisEngine.evaluateAchievements(state, clearedThisTurn = 4, isPerfectClear = true)

        assertTrue(1 in evaluation.newlyUnlockedIds)
        assertTrue(5 in evaluation.newlyUnlockedIds)
        assertTrue(9 in evaluation.newlyUnlockedIds)
        assertTrue(15 in evaluation.newlyUnlockedIds)
        assertTrue(19 in evaluation.newlyUnlockedIds)
        assertNotNull(evaluation.firstNotification)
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
    fun gameHistoryCodec_roundTripsAndFiltersMalformedLines() {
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
        val decoded = GameHistoryCodec.decode(encoded)
        assertEquals(listOf(pvp, solo), decoded)

        val withCorrupt = "$encoded\ncorrupt|line\nv2|9|100|SOLO|COMPLETED|10||1|1|0\nv1|3|100|BAD|VICTORY|10||1|1|0"
        assertEquals(listOf(pvp, solo), GameHistoryCodec.decode(withCorrupt))

        val oversized = (1..70).map { i ->
            solo.copy(id = i.toLong(), score = i * 100)
        }
        val capped = GameHistoryCodec.decode(GameHistoryCodec.encode(oversized))
        assertEquals(GameHistoryCodec.MAX_HISTORY_ENTRIES, capped.size)
        assertEquals(1L, capped.first().id)
    }
}
