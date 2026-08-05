package com.example.tetris.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.dataStore by preferencesDataStore(name = "tetris_settings")

class SettingsStore(context: Context) {
    private val dataStore = context.dataStore

    companion object {
        val HIGH_SCORE_KEY = intPreferencesKey("high_score")
        val UNLOCKED_ACHIEVEMENTS_KEY = stringSetPreferencesKey("unlocked_achievements")
        val VOLUME_KEY = floatPreferencesKey("volume")
        val THEME_KEY = stringPreferencesKey("theme")
        val LANGUAGE_KEY = stringPreferencesKey("language")

        // ключи для сохранения игры
        val SAVED_GRID_KEY = stringPreferencesKey("saved_grid")
        val SAVED_SCORE_KEY = intPreferencesKey("saved_score")
        val SAVED_LEVEL_KEY = intPreferencesKey("saved_level")
        val SAVED_LINES_KEY = intPreferencesKey("saved_lines")
        val SAVED_CURRENT_PIECE_KEY = stringPreferencesKey("saved_current_piece")
        val SAVED_NEXT_PIECE_KEY = stringPreferencesKey("saved_next_piece")
        val HAS_SAVED_GAME_KEY = booleanPreferencesKey("has_saved_game")
    }

    val highScoreFlow: Flow<Int> = dataStore.data.map { it[HIGH_SCORE_KEY] ?: 0 }
    val unlockedAchievementsFlow: Flow<Set<String>> = dataStore.data.map { it[UNLOCKED_ACHIEVEMENTS_KEY] ?: emptySet() }
    val volumeFlow: Flow<Float> = dataStore.data.map { it[VOLUME_KEY] ?: 1.0f }
    val themeFlow: Flow<String> = dataStore.data.map { it[THEME_KEY] ?: "NEON" }
    val languageFlow: Flow<String> = dataStore.data.map { it[LANGUAGE_KEY] ?: "EN" }

    // потоки для загрузки сохраненной игры
    val hasSavedGameFlow: Flow<Boolean> = dataStore.data.map { it[HAS_SAVED_GAME_KEY] ?: false }
    val savedGridFlow: Flow<String> = dataStore.data.map { it[SAVED_GRID_KEY] ?: "" }
    val savedScoreFlow: Flow<Int> = dataStore.data.map { it[SAVED_SCORE_KEY] ?: 0 }
    val savedLevelFlow: Flow<Int> = dataStore.data.map { it[SAVED_LEVEL_KEY] ?: 1 }
    val savedLinesFlow: Flow<Int> = dataStore.data.map { it[SAVED_LINES_KEY] ?: 0 }
    val savedCurrentPieceFlow: Flow<String> = dataStore.data.map { it[SAVED_CURRENT_PIECE_KEY] ?: "T" }
    val savedNextPieceFlow: Flow<String> = dataStore.data.map { it[SAVED_NEXT_PIECE_KEY] ?: "I" }

    suspend fun saveHighScore(score: Int) {
        dataStore.edit { pref ->
            val current = pref[HIGH_SCORE_KEY] ?: 0
            if (score > current) pref[HIGH_SCORE_KEY] = score
        }
    }

    suspend fun saveUnlockedAchievement(id: Int) {
        dataStore.edit { pref ->
            val currentSet = pref[UNLOCKED_ACHIEVEMENTS_KEY] ?: emptySet()
            pref[UNLOCKED_ACHIEVEMENTS_KEY] = currentSet + id.toString()
        }
    }

    suspend fun saveVolume(volume: Float) {
        dataStore.edit { it[VOLUME_KEY] = volume }
    }

    suspend fun saveTheme(theme: String) {
        dataStore.edit { it[THEME_KEY] = theme }
    }

    suspend fun saveLanguage(language: String) {
        dataStore.edit { it[LANGUAGE_KEY] = language }
    }

    // сохранение текущего состояния игры
    suspend fun saveGameState(
        gridString: String, score: Int, level: Int, lines: Int,
        currentPiece: String, nextPiece: String
    ) {
        dataStore.edit { pref ->
            pref[SAVED_GRID_KEY] = gridString
            pref[SAVED_SCORE_KEY] = score
            pref[SAVED_LEVEL_KEY] = level
            pref[SAVED_LINES_KEY] = lines
            pref[SAVED_CURRENT_PIECE_KEY] = currentPiece
            pref[SAVED_NEXT_PIECE_KEY] = nextPiece
            pref[HAS_SAVED_GAME_KEY] = true
        }
    }

    // очистка сохранения
    suspend fun clearSavedGame() {
        dataStore.edit { pref ->
            pref[HAS_SAVED_GAME_KEY] = false
        }
    }
}