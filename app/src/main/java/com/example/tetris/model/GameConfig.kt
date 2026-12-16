package com.example.tetris.model

object GameConfig {
    const val BOARD_COLS = 16
    const val BOARD_ROWS = 24
    const val BOARD_CELL_COUNT = BOARD_COLS * BOARD_ROWS

    const val BASE_DROP_DELAY_MS = 500L
    const val LEVEL_SPEED_STEP_MS = 40L
    const val MIN_DROP_DELAY_MS = 100L
    const val HARD_DROP_STEP_DELAY_MS = 25L
    const val LINE_CLEAR_ANIMATION_MS = 300L
    const val ACHIEVEMENT_TOAST_DURATION_MS = 3000L
    const val POWERUP_BANNER_DURATION_MS = 3000L
    const val EFFECT_PULSE_DURATION_MS = 1300L

    const val POINTS_PER_LEVEL = 1000
    const val SCORE_BOOST_PER_LEVEL = 250
    const val MAX_GARBAGE_PER_WAVE = 12
    const val MAX_PENDING_GARBAGE = 16
    const val MAX_SHIELDS = 2

    const val POWERUP_SPAWN_CHANCE_PERCENT = 24
    const val POWERUP_MIN_PIECE_COOLDOWN = 3
    const val MAX_ACTIVE_BOARD_POWERUPS = 3

    const val MIN_PVP_PLAYERS = 2
    const val MAX_PVP_PLAYERS = 4

    const val ROOM_CODE_LENGTH = 6
    const val ROOM_CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    val ROOM_CODE_REGEX = Regex("^[A-HJ-NP-Z2-9]{$ROOM_CODE_LENGTH}$")

    val WALL_KICK_OFFSETS = listOf(0, -1, 1, -2, 2, -3, 3)

    fun scoreForClearedLines(cleared: Int, level: Int): Int {
        val base = when (cleared) {
            1 -> 100
            2 -> 300
            3 -> 500
            4 -> 800
            else -> 0
        }
        return base * level.coerceAtLeast(1)
    }

    fun garbageForClearedLines(cleared: Int, isPerfectClear: Boolean): Int {
        val base = when (cleared) {
            2 -> 1
            3 -> 2
            4 -> 4
            else -> 0
        }
        val bonus = if (isPerfectClear && cleared > 0) 4 else 0
        return base + bonus
    }

    fun dropDelayForLevel(level: Int, turboActive: Boolean = false, slowMoActive: Boolean = false): Long {
        val safeLevel = level.coerceAtLeast(1)
        val base = maxOf(MIN_DROP_DELAY_MS, BASE_DROP_DELAY_MS - (safeLevel - 1) * LEVEL_SPEED_STEP_MS)
        val modified = when {
            turboActive && !slowMoActive -> (base * 0.58f).toLong()
            slowMoActive && !turboActive -> (base * 1.9f).toLong()
            else -> base
        }
        return modified.coerceIn(70L, 1200L)
    }

    fun levelForScore(score: Int): Int {
        return (score.coerceAtLeast(0) / POINTS_PER_LEVEL) + 1
    }

    fun spawnXFor(shape: List<List<Int>>): Int {
        val pieceWidth = shape.firstOrNull()?.size ?: 0
        return ((BOARD_COLS - pieceWidth) / 2).coerceIn(0, BOARD_COLS - 1)
    }
}
