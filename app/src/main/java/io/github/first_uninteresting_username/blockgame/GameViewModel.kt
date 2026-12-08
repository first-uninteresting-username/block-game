package io.github.first_uninteresting_username.blockgame

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.first_uninteresting_username.blockgame.game.Move
import io.github.first_uninteresting_username.blockgame.game.MoveResult
import io.github.first_uninteresting_username.blockgame.game.Session
import io.github.first_uninteresting_username.blockgame.game.Solver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random

/** Holds the running game. Every change is saved, so the game resumes after the app closes. */
class GameViewModel(app: Application) : AndroidViewModel(app) {
    private val store = GameStore.get(app)
    private val sessionState = MutableStateFlow(store.loadSession() ?: Session.new(Random.nextLong()))
    private val moves = MutableSharedFlow<MoveResult>(extraBufferCapacity = 8)
    private val hintState = MutableStateFlow<Move?>(null)
    private var hintJob: Job? = null

    val session: StateFlow<Session> = sessionState
    val stats = store.stats

    /** Results of moves as they happen, for animation, sound and haptics. */
    val results: SharedFlow<MoveResult> = moves

    /** The suggested move, while one is shown. */
    val hint: StateFlow<Move?> = hintState

    init {
        viewModelScope.launch(Dispatchers.IO) {
            sessionState.collect { store.saveSession(it) }
        }
    }

    /** Try to place tray piece [slot] at ([row], [col]). Returns false if it does not fit. */
    fun place(slot: Int, row: Int, col: Int): Boolean {
        val (next, result) = sessionState.value.play(slot, row, col) ?: return false
        clearHint()
        sessionState.value = next
        moves.tryEmit(result)
        return true
    }

    fun undo() {
        clearHint()
        sessionState.value = sessionState.value.undo()
    }

    fun showHint() {
        hintJob?.cancel()
        val state = sessionState.value.current
        hintJob = viewModelScope.launch {
            hintState.value = withContext(Dispatchers.Default) { Solver.hint(state.board, state.trayPieces) }
        }
    }

    fun clearHint() {
        hintJob?.cancel()
        hintState.value = null
    }

    /** End the current game, counting it in the stats if anything was played, and deal a new one. */
    fun newGame() {
        clearHint()
        val current = sessionState.value.current
        if (current.score > 0) {
            viewModelScope.launch(Dispatchers.IO) { store.recordGame(current) }
        }
        sessionState.value = Session.new(Random.nextLong())
    }
}
