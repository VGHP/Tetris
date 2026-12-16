package com.example.tetris.domain

import com.example.tetris.model.Achievement
import com.example.tetris.model.BoardCell
import com.example.tetris.model.GameConfig
import com.example.tetris.model.GameState
import com.example.tetris.model.PiecePowerUp
import com.example.tetris.model.PowerUpType
import com.example.tetris.model.Tetromino
import kotlin.random.Random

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

data class BoardMutationResult(
    val grid: List<List<BoardCell?>>,
    val boardPowerUps: Map<Pair<Int, Int>, PowerUpType>,
    val affectedRow: Int? = null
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

    private fun isValidGridShape(grid: List<List<BoardCell?>>): Boolean {
        return grid.size == GameConfig.BOARD_ROWS && grid.all { it.size == GameConfig.BOARD_COLS }
    }

    fun rotatePiecePowerUp(powerUp: PiecePowerUp?, oldRowCount: Int): PiecePowerUp? {
        if (powerUp == null || oldRowCount <= 0) return null
        return powerUp.copy(
            localRow = powerUp.localCol.coerceAtLeast(0),
            localCol = (oldRowCount - 1 - powerUp.localRow).coerceAtLeast(0)
        )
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

    fun pickPiecePowerUp(
        shape: List<List<Int>>,
        random: Random
    ): PiecePowerUp? {
        val occupied = mutableListOf<Pair<Int, Int>>()
        shape.forEachIndexed { r, row ->
            row.forEachIndexed { c, value ->
                if (value == 1) occupied.add(r to c)
            }
        }
        if (occupied.isEmpty()) return null
        val (row, col) = occupied[random.nextInt(occupied.size)]
        val type = PowerUpType.entries[random.nextInt(PowerUpType.entries.size)]
        return PiecePowerUp(localRow = row, localCol = col, type = type)
    }

    fun lockPiecePowerUp(
        boardPowerUps: Map<Pair<Int, Int>, PowerUpType>,
        piecePowerUp: PiecePowerUp?,
        posX: Int,
        posY: Int
    ): Map<Pair<Int, Int>, PowerUpType> {
        if (piecePowerUp == null) return boardPowerUps
        val targetRow = posY + piecePowerUp.localRow
        val targetCol = posX + piecePowerUp.localCol
        if (targetRow !in 0 until GameConfig.BOARD_ROWS || targetCol !in 0 until GameConfig.BOARD_COLS) {
            return boardPowerUps
        }
        return boardPowerUps + ((targetRow to targetCol) to piecePowerUp.type)
    }

    fun extractPowerUpsOnLines(
        boardPowerUps: Map<Pair<Int, Int>, PowerUpType>,
        clearedLines: Set<Int>
    ): List<PowerUpType> {
        if (clearedLines.isEmpty() || boardPowerUps.isEmpty()) return emptyList()
        return boardPowerUps
            .filterKeys { (row, _) -> row in clearedLines }
            .values
            .toList()
    }

    fun shiftPowerUpsAfterLineClear(
        boardPowerUps: Map<Pair<Int, Int>, PowerUpType>,
        clearedLines: Set<Int>
    ): Map<Pair<Int, Int>, PowerUpType> {
        if (clearedLines.isEmpty() || boardPowerUps.isEmpty()) return boardPowerUps
        val sortedCleared = clearedLines.sorted()
        val shifted = mutableMapOf<Pair<Int, Int>, PowerUpType>()
        for ((pos, type) in boardPowerUps) {
            val (row, col) = pos
            if (row in clearedLines) continue
            val dropOffset = sortedCleared.count { it > row }
            val newRow = row + dropOffset
            if (newRow in 0 until GameConfig.BOARD_ROWS) {
                shifted[newRow to col] = type
            }
        }
        return shifted
    }

    fun shiftPowerUpsAfterGarbage(
        boardPowerUps: Map<Pair<Int, Int>, PowerUpType>,
        lineCount: Int
    ): Map<Pair<Int, Int>, PowerUpType> {
        if (lineCount <= 0 || boardPowerUps.isEmpty()) return boardPowerUps
        val shifted = mutableMapOf<Pair<Int, Int>, PowerUpType>()
        for ((pos, type) in boardPowerUps) {
            val newRow = pos.first - lineCount
            if (newRow in 0 until GameConfig.BOARD_ROWS) {
                shifted[newRow to pos.second] = type
            }
        }
        return shifted
    }

    fun findCompletedLines(grid: List<List<BoardCell?>>): List<Int> {
        return grid.indices.filter { rowIndex ->
            grid[rowIndex].size == GameConfig.BOARD_COLS && grid[rowIndex].all { it != null }
        }
    }

    fun removeLines(grid: List<List<BoardCell?>>, linesToRemove: Set<Int>): List<List<BoardCell?>> {
        val validLines = linesToRemove.filter { it in grid.indices }.toSet()
        if (validLines.isEmpty()) return grid
        val remaining = grid.filterIndexed { index, _ -> index !in validLines }
        val emptyRows = List(validLines.size) { List<BoardCell?>(GameConfig.BOARD_COLS) { null } }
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

    fun applyMeteorClutter(
        grid: List<List<BoardCell?>>,
        boardPowerUps: Map<Pair<Int, Int>, PowerUpType>,
        count: Int,
        random: Random
    ): BoardMutationResult {
        if (count <= 0 || !isValidGridShape(grid)) {
            return BoardMutationResult(grid = grid, boardPowerUps = boardPowerUps)
        }
        val updated = grid.map { it.toMutableList() }
        val candidateCols = (0 until GameConfig.BOARD_COLS).shuffled(random)
        var placed = 0
        for (col in candidateCols) {
            if (placed >= count) break
            var landingRow = -1
            for (row in 3 until GameConfig.BOARD_ROWS) {
                if (updated[row][col] != null) break
                landingRow = row
            }
            if (landingRow >= 3) {
                val dropRow = (landingRow - random.nextInt(0, 3)).coerceAtLeast(3)
                if (updated[dropRow][col] == null) {
                    updated[dropRow][col] = BoardCell.GARBAGE
                    placed++
                }
            }
        }
        return BoardMutationResult(grid = updated.map { it.toList() }, boardPowerUps = boardPowerUps)
    }

    fun applySwissCheese(
        grid: List<List<BoardCell?>>,
        boardPowerUps: Map<Pair<Int, Int>, PowerUpType>,
        holesCount: Int,
        random: Random
    ): BoardMutationResult {
        if (holesCount <= 0 || !isValidGridShape(grid)) {
            return BoardMutationResult(grid = grid, boardPowerUps = boardPowerUps)
        }
        val updated = grid.map { it.toMutableList() }
        val updatedPowerUps = boardPowerUps.toMutableMap()
        val lowerOccupied = mutableListOf<Pair<Int, Int>>()
        for (row in (GameConfig.BOARD_ROWS / 2) until GameConfig.BOARD_ROWS) {
            for (col in 0 until GameConfig.BOARD_COLS) {
                if (updated[row][col] != null) {
                    lowerOccupied.add(row to col)
                }
            }
        }
        val targets = lowerOccupied.shuffled(random).take(holesCount)
        for ((row, col) in targets) {
            updated[row][col] = null
            updatedPowerUps.remove(row to col)
        }
        return BoardMutationResult(grid = updated.map { it.toList() }, boardPowerUps = updatedPowerUps)
    }

    fun applyQuakeShift(
        grid: List<List<BoardCell?>>,
        boardPowerUps: Map<Pair<Int, Int>, PowerUpType>,
        random: Random
    ): BoardMutationResult {
        if (!isValidGridShape(grid)) {
            return BoardMutationResult(grid = grid, boardPowerUps = boardPowerUps)
        }
        val updated = mutableListOf<List<BoardCell?>>()
        val updatedPowerUps = mutableMapOf<Pair<Int, Int>, PowerUpType>()
        for (rowIdx in 0 until GameConfig.BOARD_ROWS) {
            val row = grid[rowIdx]
            if (row.all { it == null }) {
                updated.add(row)
                continue
            }
            val dir = if (random.nextBoolean()) 1 else -1
            val shiftedRow = List(GameConfig.BOARD_COLS) { col ->
                val srcCol = (col - dir).mod(GameConfig.BOARD_COLS)
                row[srcCol]
            }
            updated.add(shiftedRow)
            for (col in 0 until GameConfig.BOARD_COLS) {
                val pu = boardPowerUps[rowIdx to col]
                if (pu != null) {
                    val newCol = (col + dir).mod(GameConfig.BOARD_COLS)
                    updatedPowerUps[rowIdx to newCol] = pu
                }
            }
        }
        return BoardMutationResult(grid = updated, boardPowerUps = updatedPowerUps)
    }

    fun applyLineLaser(
        grid: List<List<BoardCell?>>,
        boardPowerUps: Map<Pair<Int, Int>, PowerUpType>
    ): BoardMutationResult {
        if (!isValidGridShape(grid)) {
            return BoardMutationResult(grid = grid, boardPowerUps = boardPowerUps, affectedRow = null)
        }
        val targetRow = (GameConfig.BOARD_ROWS - 1 downTo 0).firstOrNull { r ->
            grid[r].any { it != null }
        } ?: return BoardMutationResult(grid = grid, boardPowerUps = boardPowerUps, affectedRow = null)

        val clearedGrid = removeLines(grid, setOf(targetRow))
        val shiftedPowerUps = shiftPowerUpsAfterLineClear(boardPowerUps, setOf(targetRow))
        return BoardMutationResult(grid = clearedGrid, boardPowerUps = shiftedPowerUps, affectedRow = targetRow)
    }

    fun applyBlockZap(
        grid: List<List<BoardCell?>>,
        boardPowerUps: Map<Pair<Int, Int>, PowerUpType>,
        count: Int,
        random: Random
    ): BoardMutationResult {
        if (count <= 0 || !isValidGridShape(grid)) {
            return BoardMutationResult(grid = grid, boardPowerUps = boardPowerUps)
        }
        val updated = grid.map { it.toMutableList() }
        val updatedPowerUps = boardPowerUps.toMutableMap()
        val occupiedFromTop = mutableListOf<Pair<Int, Int>>()
        for (row in 0 until GameConfig.BOARD_ROWS) {
            for (col in 0 until GameConfig.BOARD_COLS) {
                if (updated[row][col] != null) {
                    occupiedFromTop.add(row to col)
                }
            }
            if (occupiedFromTop.size >= count * 3) break
        }
        val toRemove = occupiedFromTop.shuffled(random).take(count)
        for ((row, col) in toRemove) {
            updated[row][col] = null
            updatedPowerUps.remove(row to col)
        }
        return BoardMutationResult(grid = updated.map { it.toList() }, boardPowerUps = updatedPowerUps)
    }

    fun applyGarbagePurge(
        grid: List<List<BoardCell?>>,
        boardPowerUps: Map<Pair<Int, Int>, PowerUpType>,
        maxRows: Int = 2
    ): BoardMutationResult {
        if (maxRows <= 0 || !isValidGridShape(grid)) {
            return BoardMutationResult(grid = grid, boardPowerUps = boardPowerUps)
        }
        val garbageRows = (GameConfig.BOARD_ROWS - 1 downTo 0)
            .filter { row -> grid[row].any { it == BoardCell.GARBAGE } }
            .take(maxRows)
            .toSet()
        if (garbageRows.isEmpty()) {
            return BoardMutationResult(grid = grid, boardPowerUps = boardPowerUps)
        }
        val clearedGrid = removeLines(grid, garbageRows)
        val shiftedPowerUps = shiftPowerUpsAfterLineClear(boardPowerUps, garbageRows)
        return BoardMutationResult(
            grid = clearedGrid,
            boardPowerUps = shiftedPowerUps,
            affectedRow = garbageRows.maxOrNull()
        )
    }

    fun sanitizeSwappedBoardForSpawn(grid: List<List<BoardCell?>>): List<List<BoardCell?>> {
        if (grid.size != GameConfig.BOARD_ROWS) return GameState.emptyGrid()
        return grid.mapIndexed { rowIdx, row ->
            if (rowIdx < 2) List(GameConfig.BOARD_COLS) { null } else row
        }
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
        repeat(GameConfig.BOARD_ROWS) {
            val row = ArrayList<BoardCell?>(GameConfig.BOARD_COLS)
            repeat(GameConfig.BOARD_COLS) {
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
