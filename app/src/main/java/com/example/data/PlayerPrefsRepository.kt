package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.trackDashDataStore by preferencesDataStore(name = "track_dash_prefs")

data class SavedPlayerData(
    val highScore: Int = 0,
    val bestDistance: Int = 0,
    val totalCoins: Int = 0,
    val soundEnabled: Boolean = true,
    val unlockedOutfits: Set<String> = setOf("blaze"),
    val unlockedBoards: Set<String> = setOf("sunset"),
    val selectedOutfitId: String = "blaze",
    val selectedBoardId: String = "sunset"
)

class PlayerPrefsRepository(private val context: Context) {

    private object Keys {
        val HIGH_SCORE = intPreferencesKey("high_score")
        val BEST_DISTANCE = intPreferencesKey("best_distance")
        val TOTAL_COINS = intPreferencesKey("total_coins")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val UNLOCKED_OUTFITS = stringSetPreferencesKey("unlocked_outfits")
        val UNLOCKED_BOARDS = stringSetPreferencesKey("unlocked_boards")
        val SELECTED_OUTFIT = stringPreferencesKey("selected_outfit")
        val SELECTED_BOARD = stringPreferencesKey("selected_board")
    }

    val playerData: Flow<SavedPlayerData> = context.trackDashDataStore.data.map { prefs ->
        SavedPlayerData(
            highScore = prefs[Keys.HIGH_SCORE] ?: 0,
            bestDistance = prefs[Keys.BEST_DISTANCE] ?: 0,
            totalCoins = prefs[Keys.TOTAL_COINS] ?: 0,
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            unlockedOutfits = prefs[Keys.UNLOCKED_OUTFITS] ?: setOf("blaze"),
            unlockedBoards = prefs[Keys.UNLOCKED_BOARDS] ?: setOf("sunset"),
            selectedOutfitId = prefs[Keys.SELECTED_OUTFIT] ?: "blaze",
            selectedBoardId = prefs[Keys.SELECTED_BOARD] ?: "sunset"
        )
    }

    suspend fun saveRunResult(score: Int, distance: Int, coinsEarned: Int) {
        context.trackDashDataStore.edit { prefs ->
            val currentBest = prefs[Keys.HIGH_SCORE] ?: 0
            if (score > currentBest) {
                prefs[Keys.HIGH_SCORE] = score
            }
            val currentBestDist = prefs[Keys.BEST_DISTANCE] ?: 0
            if (distance > currentBestDist) {
                prefs[Keys.BEST_DISTANCE] = distance
            }
            val currentCoins = prefs[Keys.TOTAL_COINS] ?: 0
            prefs[Keys.TOTAL_COINS] = currentCoins + coinsEarned
        }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.trackDashDataStore.edit { prefs ->
            prefs[Keys.SOUND_ENABLED] = enabled
        }
    }

    suspend fun selectOutfit(outfitId: String) {
        context.trackDashDataStore.edit { prefs ->
            prefs[Keys.SELECTED_OUTFIT] = outfitId
        }
    }

    suspend fun selectBoard(boardId: String) {
        context.trackDashDataStore.edit { prefs ->
            prefs[Keys.SELECTED_BOARD] = boardId
        }
    }

    suspend fun unlockAndSelectOutfit(outfitId: String, price: Int): Boolean {
        var success = false
        context.trackDashDataStore.edit { prefs ->
            val coins = prefs[Keys.TOTAL_COINS] ?: 0
            val unlocked = (prefs[Keys.UNLOCKED_OUTFITS] ?: setOf("blaze")).toMutableSet()
            if (outfitId in unlocked) {
                prefs[Keys.SELECTED_OUTFIT] = outfitId
                success = true
            } else if (coins >= price) {
                prefs[Keys.TOTAL_COINS] = coins - price
                unlocked.add(outfitId)
                prefs[Keys.UNLOCKED_OUTFITS] = unlocked
                prefs[Keys.SELECTED_OUTFIT] = outfitId
                success = true
            }
        }
        return success
    }

    suspend fun unlockAndSelectBoard(boardId: String, price: Int): Boolean {
        var success = false
        context.trackDashDataStore.edit { prefs ->
            val coins = prefs[Keys.TOTAL_COINS] ?: 0
            val unlocked = (prefs[Keys.UNLOCKED_BOARDS] ?: setOf("sunset")).toMutableSet()
            if (boardId in unlocked) {
                prefs[Keys.SELECTED_BOARD] = boardId
                success = true
            } else if (coins >= price) {
                prefs[Keys.TOTAL_COINS] = coins - price
                unlocked.add(boardId)
                prefs[Keys.UNLOCKED_BOARDS] = unlocked
                prefs[Keys.SELECTED_BOARD] = boardId
                success = true
            }
        }
        return success
    }
}
