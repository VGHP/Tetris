package com.example.tetris.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.tetris.model.AppLanguage
import com.example.tetris.model.AppTheme
import com.example.tetris.model.GameHistoryCodec
import com.example.tetris.model.GameHistoryEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import java.io.IOException

private val Context.dataStore by preferencesDataStore(name = "tetris_settings")

data class AppPreferences(
    val highScore: Int,
    val unlockedAchievementIds: Set<String>,
    val volume: Float,
    val theme: AppTheme,
    val language: AppLanguage,
    val hasSavedGame: Boolean,
    val gameHistory: List<GameHistoryEntry>,
    val playerNickname: String
)

data class SavedGameData(
    val gridSerialized: String,
    val score: Int,
    val level: Int,
    val linesCleared: Int,
    val currentPieceName: String,
    val nextPieceName: String,
    val hardDropsCount: Int,
    val piecesPlaced: Int,
    val rotationsCount: Int,
    val sessionAchievementsUnlocked: Int = 0
)

class SettingsStore(context: Context) {
    private val dataStore = context.applicationContext.dataStore

    private val safeData: Flow<Preferences> = dataStore.data.catch { exception ->
        if (exception is IOException) {
            emit(emptyPreferences())
        } else {
            throw exception
        }
    }

    suspend fun loadAppPreferences(): AppPreferences {
        val prefs = safeData.first()
        val theme = prefs[THEME_KEY]
            ?.let { name ->
                when (name) {
                    "CLASSIC" -> AppTheme.MARIO
                    "MINIMAL" -> AppTheme.ANIME
                    else -> runCatching { AppTheme.valueOf(name) }.getOrNull()
                }
            }
            ?: AppTheme.NEON
        val language = prefs[LANGUAGE_KEY]
            ?.let { name -> runCatching { AppLanguage.valueOf(name) }.getOrNull() }
            ?: AppLanguage.EN

        return AppPreferences(
            highScore = (prefs[HIGH_SCORE_KEY] ?: 0).coerceAtLeast(0),
            unlockedAchievementIds = prefs[UNLOCKED_ACHIEVEMENTS_KEY] ?: emptySet(),
            volume = (prefs[VOLUME_KEY] ?: 1.0f).coerceIn(0f, 1f),
            theme = theme,
            language = language,
            hasSavedGame = prefs[HAS_SAVED_GAME_KEY] ?: false,
            gameHistory = GameHistoryCodec.decode(prefs[GAME_HISTORY_KEY].orEmpty()),
            playerNickname = prefs[PLAYER_NICKNAME_KEY].orEmpty()
        )
    }

    suspend fun loadUnlockedAchievementIds(): Set<String> {
        return safeData.first()[UNLOCKED_ACHIEVEMENTS_KEY] ?: emptySet()
    }

    suspend fun loadSavedGame(): SavedGameData? {
        val prefs = safeData.first()
        if (prefs[HAS_SAVED_GAME_KEY] != true) return null
        val grid = prefs[SAVED_GRID_KEY].orEmpty()
        if (grid.isBlank()) return null

        return SavedGameData(
            gridSerialized = grid,
            score = (prefs[SAVED_SCORE_KEY] ?: 0).coerceAtLeast(0),
            level = (prefs[SAVED_LEVEL_KEY] ?: 1).coerceAtLeast(1),
            linesCleared = (prefs[SAVED_LINES_KEY] ?: 0).coerceAtLeast(0),
            currentPieceName = prefs[SAVED_CURRENT_PIECE_KEY] ?: "T",
            nextPieceName = prefs[SAVED_NEXT_PIECE_KEY] ?: "I",
            hardDropsCount = (prefs[SAVED_HARD_DROPS_KEY] ?: 0).coerceAtLeast(0),
            piecesPlaced = (prefs[SAVED_PIECES_PLACED_KEY] ?: 0).coerceAtLeast(0),
            rotationsCount = (prefs[SAVED_ROTATIONS_KEY] ?: 0).coerceAtLeast(0),
            sessionAchievementsUnlocked = (prefs[SAVED_SESSION_ACHIEVEMENTS_KEY] ?: 0).coerceAtLeast(0)
        )
    }

    suspend fun saveHighScore(score: Int) {
        val safeScore = score.coerceAtLeast(0)
        dataStore.edit { prefs ->
            val current = prefs[HIGH_SCORE_KEY] ?: 0
            if (safeScore > current) {
                prefs[HIGH_SCORE_KEY] = safeScore
            }
        }
    }

    suspend fun saveUnlockedAchievements(ids: Collection<Int>) {
        if (ids.isEmpty()) return
        dataStore.edit { prefs ->
            val currentSet = prefs[UNLOCKED_ACHIEVEMENTS_KEY] ?: emptySet()
            prefs[UNLOCKED_ACHIEVEMENTS_KEY] = currentSet + ids.map { it.toString() }
        }
    }

    suspend fun appendGameHistory(entry: GameHistoryEntry): List<GameHistoryEntry> {
        var updatedList: List<GameHistoryEntry> = emptyList()
        dataStore.edit { prefs ->
            val existing = GameHistoryCodec.decode(prefs[GAME_HISTORY_KEY].orEmpty())
            updatedList = (listOf(entry) + existing).take(GameHistoryCodec.MAX_HISTORY_ENTRIES)
            prefs[GAME_HISTORY_KEY] = GameHistoryCodec.encode(updatedList)
        }
        return updatedList
    }

    suspend fun clearGameHistory() {
        dataStore.edit { prefs ->
            prefs.remove(GAME_HISTORY_KEY)
        }
    }

    suspend fun saveVolume(volume: Float) {
        dataStore.edit { it[VOLUME_KEY] = volume.coerceIn(0f, 1f) }
    }

    suspend fun saveTheme(theme: AppTheme) {
        dataStore.edit { it[THEME_KEY] = theme.name }
    }

    suspend fun saveLanguage(language: AppLanguage) {
        dataStore.edit { it[LANGUAGE_KEY] = language.name }
    }

    suspend fun savePlayerNickname(nickname: String) {
        dataStore.edit { it[PLAYER_NICKNAME_KEY] = nickname }
    }

    suspend fun saveGameState(data: SavedGameData) {
        dataStore.edit { prefs ->
            prefs[SAVED_GRID_KEY] = data.gridSerialized
            prefs[SAVED_SCORE_KEY] = data.score.coerceAtLeast(0)
            prefs[SAVED_LEVEL_KEY] = data.level.coerceAtLeast(1)
            prefs[SAVED_LINES_KEY] = data.linesCleared.coerceAtLeast(0)
            prefs[SAVED_CURRENT_PIECE_KEY] = data.currentPieceName
            prefs[SAVED_NEXT_PIECE_KEY] = data.nextPieceName
            prefs[SAVED_HARD_DROPS_KEY] = data.hardDropsCount.coerceAtLeast(0)
            prefs[SAVED_PIECES_PLACED_KEY] = data.piecesPlaced.coerceAtLeast(0)
            prefs[SAVED_ROTATIONS_KEY] = data.rotationsCount.coerceAtLeast(0)
            prefs[SAVED_SESSION_ACHIEVEMENTS_KEY] = data.sessionAchievementsUnlocked.coerceAtLeast(0)
            prefs[HAS_SAVED_GAME_KEY] = true
        }
    }

    suspend fun clearSavedGame() {
        dataStore.edit { prefs ->
            prefs[HAS_SAVED_GAME_KEY] = false
            prefs.remove(SAVED_GRID_KEY)
            prefs.remove(SAVED_SCORE_KEY)
            prefs.remove(SAVED_LEVEL_KEY)
            prefs.remove(SAVED_LINES_KEY)
            prefs.remove(SAVED_CURRENT_PIECE_KEY)
            prefs.remove(SAVED_NEXT_PIECE_KEY)
            prefs.remove(SAVED_HARD_DROPS_KEY)
            prefs.remove(SAVED_PIECES_PLACED_KEY)
            prefs.remove(SAVED_ROTATIONS_KEY)
            prefs.remove(SAVED_SESSION_ACHIEVEMENTS_KEY)
        }
    }

    private companion object {
        val HIGH_SCORE_KEY = intPreferencesKey("high_score")
        val UNLOCKED_ACHIEVEMENTS_KEY = stringSetPreferencesKey("unlocked_achievements")
        val VOLUME_KEY = floatPreferencesKey("volume")
        val THEME_KEY = stringPreferencesKey("theme")
        val LANGUAGE_KEY = stringPreferencesKey("language")
        val GAME_HISTORY_KEY = stringPreferencesKey("game_history")
        val PLAYER_NICKNAME_KEY = stringPreferencesKey("player_nickname")

        val SAVED_GRID_KEY = stringPreferencesKey("saved_grid")
        val SAVED_SCORE_KEY = intPreferencesKey("saved_score")
        val SAVED_LEVEL_KEY = intPreferencesKey("saved_level")
        val SAVED_LINES_KEY = intPreferencesKey("saved_lines")
        val SAVED_CURRENT_PIECE_KEY = stringPreferencesKey("saved_current_piece")
        val SAVED_NEXT_PIECE_KEY = stringPreferencesKey("saved_next_piece")
        val SAVED_HARD_DROPS_KEY = intPreferencesKey("saved_hard_drops")
        val SAVED_PIECES_PLACED_KEY = intPreferencesKey("saved_pieces_placed")
        val SAVED_ROTATIONS_KEY = intPreferencesKey("saved_rotations")
        val SAVED_SESSION_ACHIEVEMENTS_KEY = intPreferencesKey("saved_session_achievements")
        val HAS_SAVED_GAME_KEY = booleanPreferencesKey("has_saved_game")
    }
}
