package com.example.tetris.domain

import com.example.tetris.model.Achievement
import com.example.tetris.model.BoardCell
import com.example.tetris.model.GameConfig
import com.example.tetris.model.GameState
import com.example.tetris.model.Tetromino

data class RotationResult(
    val shape: List<List<Int>>,
    val x: Int
)

data class GarbageApplyResult(
    val grid: List<List<BoardCell?>>,
    val overflowed: Boolean
)

data class GarbageResolution(
    val remainingPending: Int,
    val attackToSend: Int
)

data class AchievementEvaluation(
    val achievements: List<Achievement>,
    val newlyUnlockedIds: List<Int>,
    val firstNotification: Achievement?
)

object TetrisEngine {

    fun isValidMove(
        grid: List<List<BoardCell?>>,
        shape: List<List<Int>>,
        nextX: Int,
        nextY: Int
    ): Boolean {
        if (grid.size != GameConfig.BOARD_ROWS) return false
        shape.forEachIndexed { y, row ->
            row.forEachIndexed { x, cell ->
                if (cell == 1) {
                    val gridX = nextX + x
                    val gridY = nextY + y
                    if (gridX !in 0 until GameConfig.BOARD_COLS || gridY >= GameConfig.BOARD_ROWS) {
                        return false
                    }
                    if (gridY >= 0) {
                        val gridRow = grid[gridY]
                        if (gridX !in gridRow.indices || gridRow[gridX] != null) {
                            return false
                        }
                    }
                }
            }
        }
        return true
    }

    fun rotateClockwise(shape: List<List<Int>>): List<List<Int>> {
        if (shape.isEmpty() || shape[0].isEmpty()) return shape
        val rows = shape.size
        val cols = shape[0].size
        return List(cols) { col ->
            List(rows) { row -> shape[rows - 1 - row][col] }
        }
    }

    fun tryRotateWithWallKick(
        grid: List<List<BoardCell?>>,
        shape: List<List<Int>>,
        currentX: Int,
        currentY: Int
    ): RotationResult? {
        val rotated = rotateClockwise(shape)
        for (offset in GameConfig.WALL_KICK_OFFSETS) {
            val candidateX = currentX + offset
            if (isValidMove(grid, rotated, candidateX, currentY)) {
                return RotationResult(shape = rotated, x = candidateX)
            }
        }
        return null
    }

    fun calculateGhostY(
        grid: List<List<BoardCell?>>,
        shape: List<List<Int>>,
        currentX: Int,
        currentY: Int
    ): Int {
        var dropY = currentY
        while (isValidMove(grid, shape, currentX, dropY + 1)) {
            dropY++
        }
        return dropY
    }

    fun placePiece(
        grid: List<List<BoardCell?>>,
        tetromino: Tetromino,
        shape: List<List<Int>>,
        posX: Int,
        posY: Int
    ): List<List<BoardCell?>> {
        val cell = tetromino.toBoardCell()
        val updated = grid.map { it.toMutableList() }
        shape.forEachIndexed { y, row ->
            row.forEachIndexed { x, value ->
                val targetY = posY + y
                val targetX = posX + x
                if (value == 1 && targetY in 0 until GameConfig.BOARD_ROWS && targetX in 0 until GameConfig.BOARD_COLS) {
                    updated[targetY][targetX] = cell
                }
            }
        }
        return updated.map { it.toList() }
    }

    fun findCompletedLines(grid: List<List<BoardCell?>>): List<Int> {
        return grid.indices.filter { rowIndex ->
            grid[rowIndex].size == GameConfig.BOARD_COLS && grid[rowIndex].all { it != null }
        }
    }

    fun removeLines(grid: List<List<BoardCell?>>, linesToRemove: Set<Int>): List<List<BoardCell?>> {
        if (linesToRemove.isEmpty()) return grid
        val remaining = grid.filterIndexed { index, _ -> index !in linesToRemove }
        val emptyRows = List(linesToRemove.size) { List<BoardCell?>(GameConfig.BOARD_COLS) { null } }
        return emptyRows + remaining
    }

    fun resolveGarbageExchange(pendingGarbage: Int, rawAttack: Int): GarbageResolution {
        val safePending = pendingGarbage.coerceAtLeast(0)
        val safeAttack = rawAttack.coerceAtLeast(0)
        val canceled = minOf(safePending, safeAttack)
        return GarbageResolution(
            remainingPending = safePending - canceled,
            attackToSend = safeAttack - canceled
        )
    }

    fun applyGarbageLines(
        grid: List<List<BoardCell?>>,
        lineCount: Int,
        holeColumn: Int
    ): GarbageApplyResult {
        val count = lineCount.coerceIn(0, GameConfig.BOARD_ROWS)
        if (count == 0) return GarbageApplyResult(grid = grid, overflowed = false)

        val safeHole = holeColumn.coerceIn(0, GameConfig.BOARD_COLS - 1)
        val overflowed = grid.take(count).any { row -> row.any { it != null } }
        val garbageRow = List(GameConfig.BOARD_COLS) { col ->
            if (col == safeHole) null else BoardCell.GARBAGE
        }
        val shifted = grid.drop(count) + List(count) { garbageRow }
        return GarbageApplyResult(grid = shifted, overflowed = overflowed)
    }

    fun isBoardEmpty(grid: List<List<BoardCell?>>): Boolean {
        return grid.all { row -> row.all { it == null } }
    }

    fun serializeGrid(grid: List<List<BoardCell?>>): String {
        return grid.joinToString(";") { row ->
            row.joinToString(",") { it?.name.orEmpty() }
        }
    }

    fun deserializeGrid(serialized: String): List<List<BoardCell?>>? {
        if (serialized.isBlank()) return null
        val rows = serialized.split(";")
        if (rows.size != GameConfig.BOARD_ROWS) return null
        return rows.map { rowStr ->
            val cells = rowStr.split(",")
            if (cells.size != GameConfig.BOARD_COLS) return null
            cells.map { cell ->
                if (cell.isEmpty()) null else BoardCell.fromNameOrNull(cell) ?: return null
            }
        }
    }

    fun encodeCompactBoard(grid: List<List<BoardCell?>>): String {
        return buildString(GameConfig.BOARD_CELL_COUNT) {
            for (r in 0 until GameConfig.BOARD_ROWS) {
                val row = grid.getOrNull(r)
                for (c in 0 until GameConfig.BOARD_COLS) {
                    val cell = row?.getOrNull(c)
                    append(cell?.compactCode ?: '.')
                }
            }
        }
    }

    fun decodeCompactBoard(encoded: String): List<List<BoardCell?>>? {
        if (encoded.length != GameConfig.BOARD_CELL_COUNT) return null
        val result = ArrayList<List<BoardCell?>>(GameConfig.BOARD_ROWS)
        var cursor = 0
        for (r in 0 until GameConfig.BOARD_ROWS) {
            val row = ArrayList<BoardCell?>(GameConfig.BOARD_COLS)
            for (c in 0 until GameConfig.BOARD_COLS) {
                val ch = encoded[cursor++]
                if (ch == '.') {
                    row.add(null)
                } else {
                    val cell = BoardCell.fromCompactCode(ch) ?: return null
                    row.add(cell)
                }
            }
            result.add(row)
        }
        return result
    }

    fun evaluateAchievements(
        state: GameState,
        clearedThisTurn: Int,
        isPerfectClear: Boolean
    ): AchievementEvaluation {
        val updated = state.achievements.toMutableList()
        val newlyUnlocked = mutableListOf<Int>()
        var firstNotification: Achievement? = null

        fun unlock(index: Int) {
            if (index !in updated.indices) return
            val achievement = updated[index]
            if (!achievement.isUnlocked) {
                val unlocked = achievement.copy(isUnlocked = true)
                updated[index] = unlocked
                newlyUnlocked.add(unlocked.id)
                if (firstNotification == null) {
                    firstNotification = unlocked
                }
            }
        }

        if (state.linesCleared >= 1) unlock(0)
        if (state.linesCleared >= 10) unlock(1)
        if (state.linesCleared >= 50) unlock(2)
        if (state.linesCleared >= 100) unlock(3)
        if (state.level >= 2) unlock(4)
        if (state.level >= 5) unlock(5)
        if (state.level >= 10) unlock(6)
        if (state.level >= 15) unlock(7)
        if (state.score >= 1_000) unlock(8)
        if (state.score >= 10_000) unlock(9)
        if (state.score >= 50_000) unlock(10)
        if (state.score >= 100_000) unlock(11)
        if (clearedThisTurn == 2) unlock(12)
        if (clearedThisTurn == 3) unlock(13)
        if (clearedThisTurn == 4) unlock(14)
        if (state.hardDropsCount >= 10) unlock(15)
        if (state.piecesPlaced >= 50) unlock(16)
        if (state.piecesPlaced >= 200) unlock(17)
        if (isPerfectClear) unlock(18)
        if (state.rotationsCount >= 100) unlock(19)

        return AchievementEvaluation(
            achievements = updated.toList(),
            newlyUnlockedIds = newlyUnlocked,
            firstNotification = firstNotification
        )
    }
}
