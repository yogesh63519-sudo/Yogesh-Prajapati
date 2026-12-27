package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.SoundEngine
import com.example.data.PlayerPrefsRepository
import com.example.data.SavedPlayerData
import com.example.game.GamePhase
import com.example.game.HoverboardStyle
import com.example.game.HudSnapshot
import com.example.game.RunnerOutfit
import com.example.game.ShopCatalog
import com.example.game.TrackDashEngine
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ShopTab {
    OUTFITS,
    BOARDS
}

data class GameUiState(
    val saved: SavedPlayerData = SavedPlayerData(),
    val hud: HudSnapshot = HudSnapshot(),
    val isShopOpen: Boolean = false,
    val shopTab: ShopTab = ShopTab.OUTFITS,
    val feedbackMessage: String? = null
)

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = PlayerPrefsRepository(application.applicationContext)
    val soundEngine = SoundEngine()

    val engine = TrackDashEngine(
        soundEngine = soundEngine,
        onGameOver = { score, distance, coins ->
            handleRunFinished(score, distance, coins)
        }
    )

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            prefs.playerData.collect { data ->
                soundEngine.isEnabled = data.soundEnabled
                engine.currentOutfit = ShopCatalog.outfitById(data.selectedOutfitId)
                engine.currentBoard = ShopCatalog.boardById(data.selectedBoardId)
                _uiState.update { it.copy(saved = data) }
            }
        }
    }

    fun syncHudFromEngine() {
        val snap = engine.snapshot()
        val prev = _uiState.value.hud
        if (snap != prev) {
            _uiState.update { it.copy(hud = snap) }
        }
    }

    fun startGame() {
        _uiState.update { it.copy(isShopOpen = false) }
        engine.startNewRun(_uiState.value.saved.highScore)
        syncHudFromEngine()
    }

    fun pauseGame() {
        if (engine.phase == GamePhase.PLAYING) {
            soundEngine.playButton()
            engine.pause()
            syncHudFromEngine()
        }
    }

    fun resumeGame() {
        if (engine.phase == GamePhase.PAUSED) {
            soundEngine.playButton()
            engine.resume()
            syncHudFromEngine()
        }
    }

    fun togglePause() {
        when (engine.phase) {
            GamePhase.PLAYING -> pauseGame()
            GamePhase.PAUSED -> resumeGame()
            else -> {}
        }
    }

    fun restartGame() {
        _uiState.update { it.copy(isShopOpen = false) }
        engine.startNewRun(_uiState.value.saved.highScore)
        syncHudFromEngine()
    }

    fun goHome() {
        soundEngine.playButton()
        _uiState.update { it.copy(isShopOpen = false) }
        engine.returnToStart()
        syncHudFromEngine()
    }

    fun toggleSound() {
        val next = !_uiState.value.saved.soundEnabled
        soundEngine.isEnabled = next
        if (next) soundEngine.playButton()
        viewModelScope.launch {
            prefs.setSoundEnabled(next)
        }
    }

    fun openShop(tab: ShopTab = ShopTab.OUTFITS) {
        soundEngine.playButton()
        _uiState.update { it.copy(isShopOpen = true, shopTab = tab) }
    }

    fun closeShop() {
        soundEngine.playButton()
        _uiState.update { it.copy(isShopOpen = false) }
    }

    fun selectShopTab(tab: ShopTab) {
        soundEngine.playButton()
        _uiState.update { it.copy(shopTab = tab) }
    }

    fun onOutfitClicked(outfit: RunnerOutfit) {
        val saved = _uiState.value.saved
        if (outfit.id in saved.unlockedOutfits) {
            soundEngine.playButton()
            engine.currentOutfit = outfit
            viewModelScope.launch { prefs.selectOutfit(outfit.id) }
        } else {
            viewModelScope.launch {
                val bought = prefs.unlockAndSelectOutfit(outfit.id, outfit.price)
                if (bought) {
                    engine.currentOutfit = outfit
                    soundEngine.playPurchase()
                    showFeedback("Unlocked ${outfit.name}!")
                } else {
                    val need = (outfit.price - saved.totalCoins).coerceAtLeast(1)
                    showFeedback("Need $need more coins")
                }
            }
        }
    }

    fun onBoardClicked(board: HoverboardStyle) {
        val saved = _uiState.value.saved
        if (board.id in saved.unlockedBoards) {
            soundEngine.playButton()
            engine.currentBoard = board
            viewModelScope.launch { prefs.selectBoard(board.id) }
        } else {
            viewModelScope.launch {
                val bought = prefs.unlockAndSelectBoard(board.id, board.price)
                if (bought) {
                    engine.currentBoard = board
                    soundEngine.playPurchase()
                    showFeedback("Unlocked ${board.name}!")
                } else {
                    val need = (board.price - saved.totalCoins).coerceAtLeast(1)
                    showFeedback("Need $need more coins")
                }
            }
        }
    }

    private fun handleRunFinished(score: Int, distance: Int, coins: Int) {
        syncHudFromEngine()
        viewModelScope.launch {
            prefs.saveRunResult(score = score, distance = distance, coinsEarned = coins)
        }
    }

    private fun showFeedback(msg: String) {
        _uiState.update { it.copy(feedbackMessage = msg) }
        viewModelScope.launch {
            delay(1800)
            _uiState.update { state ->
                if (state.feedbackMessage == msg) state.copy(feedbackMessage = null) else state
            }
        }
    }

    override fun onCleared() {
        soundEngine.release()
        super.onCleared()
    }
}
