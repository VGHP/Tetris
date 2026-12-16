package com.example.tetris.model

enum class GameMode { SOLO, PVP }

enum class MatchOutcome { COMPLETED, VICTORY, DEFEAT, OPPONENT_LEFT, ABANDONED }

data class GameHistoryEntry(
    val id: Long,
    val timestampMillis: Long,
    val mode: GameMode,
    val outcome: MatchOutcome,
    val score: Int,
    val opponentScore: Int? = null,
    val level: Int,
    val linesCleared: Int,
    val achievementsUnlockedInGame: Int
)

object GameHistoryCodec {
    private const val VERSION_PREFIX = "v1"
    private const val FIELD_SEPARATOR = "|"
    private const val LINE_SEPARATOR = "\n"
    const val MAX_HISTORY_ENTRIES = 50

    fun encode(entries: List<GameHistoryEntry>): String {
        return entries
            .take(MAX_HISTORY_ENTRIES)
            .joinToString(LINE_SEPARATOR) { entry ->
                listOf(
                    VERSION_PREFIX,
                    entry.id.toString(),
                    entry.timestampMillis.toString(),
                    entry.mode.name,
                    entry.outcome.name,
                    entry.score.coerceAtLeast(0).toString(),
                    entry.opponentScore?.coerceAtLeast(0)?.toString().orEmpty(),
                    entry.level.coerceAtLeast(1).toString(),
                    entry.linesCleared.coerceAtLeast(0).toString(),
                    entry.achievementsUnlockedInGame.coerceAtLeast(0).toString()
                ).joinToString(FIELD_SEPARATOR)
            }
    }

    fun decode(raw: String): List<GameHistoryEntry> {
        if (raw.isBlank()) return emptyList()
        return raw.lineSequence()
            .mapNotNull(::parseLine)
            .take(MAX_HISTORY_ENTRIES)
            .toList()
    }

    private fun parseLine(line: String): GameHistoryEntry? {
        if (line.isBlank()) return null
        val parts = line.split(FIELD_SEPARATOR)
        if (parts.size != 10 || parts[0] != VERSION_PREFIX) return null

        val id = parts[1].toLongOrNull() ?: return null
        val timestamp = parts[2].toLongOrNull() ?: return null
        val mode = runCatching { GameMode.valueOf(parts[3]) }.getOrNull() ?: return null
        val outcome = runCatching { MatchOutcome.valueOf(parts[4]) }.getOrNull() ?: return null
        val score = parts[5].toIntOrNull()?.coerceAtLeast(0) ?: return null
        val opponentScore = if (parts[6].isEmpty()) {
            null
        } else {
            parts[6].toIntOrNull()?.coerceAtLeast(0) ?: return null
        }
        val level = parts[7].toIntOrNull()?.coerceAtLeast(1) ?: return null
        val lines = parts[8].toIntOrNull()?.coerceAtLeast(0) ?: return null
        val achievements = parts[9].toIntOrNull()?.coerceAtLeast(0) ?: return null

        return GameHistoryEntry(
            id = id,
            timestampMillis = timestamp,
            mode = mode,
            outcome = outcome,
            score = score,
            opponentScore = opponentScore,
            level = level,
            linesCleared = lines,
            achievementsUnlockedInGame = achievements
        )
    }
}
