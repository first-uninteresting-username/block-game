package io.github.first_uninteresting_username.blockgame.game

import kotlinx.serialization.Serializable

/**
 * One game at one moment. Immutable and serializable: the undo stack is a list of these.
 *
 * [cells] holds, per board cell, 0 for empty or the [Family] ordinal + 1 of the piece
 * that filled it. [tray] holds the ids of the dealt pieces still to place.
 */
@Serializable
data class GameState(
    val seed: Long,
    val dealIndex: Int,
    val cells: List<Int>,
    val tray: List<String?>,
    val score: Int = 0,
    /** Multiplier for the next clear minus one; grows with each clearing move. */
    val streak: Int = 0,
    /**
     * Moves since the last clear that could have cleared; at [Scoring.STREAK_GRACE] the
     * streak resets. Moves where no clear was possible with the set's remaining pieces don't count.
     */
    val dry: Int = 0,
    val linesCleared: Int = 0,
    val bestStreak: Int = 0,
    val mostLinesAtOnce: Int = 0,
) {
    val board: Long
        get() = cells.foldIndexed(0L) { i, m, v -> if (v != 0) m or (1L shl i) else m }

    val trayPieces: List<Piece?> get() = tray.map { it?.let(Piece::byId) }

    /** No remaining piece fits anywhere. */
    val isOver: Boolean
        get() {
            val b = board
            return trayPieces.filterNotNull().none { Board.fitsAnywhere(b, it) }
        }
}

/** What a move did, for scoring display, animation and sound. */
data class MoveResult(
    val state: GameState,
    /** Cells that were filled by the move. */
    val placed: Long,
    val lines: Lines,
    /** Colors of the cleared cells, by cell index, before clearing. */
    val clearedColors: Map<Int, Int>,
    val points: Int,
    /** Streak multiplier the clear was scored with; 0 when nothing cleared. */
    val multiplier: Int,
    val perfectClear: Boolean,
    /** The tray emptied and a new set was dealt. */
    val dealt: Boolean,
)

object Scoring {
    const val LINE_BASE = 10
    const val PERFECT_CLEAR = 300
    const val STREAK_GRACE = 3

    /** Points for clearing [lines] lines in one move at streak [multiplier]. */
    fun lines(lines: Int, multiplier: Int): Int = LINE_BASE * lines * lines * multiplier
}

object Game {
    fun new(seed: Long): GameState {
        val empty = List(Board.CELLS) { 0 }
        return GameState(
            seed = seed,
            dealIndex = 0,
            cells = empty,
            tray = Dealer.deal(0L, seed, 0).map { it.id },
        )
    }

    /** Place tray piece [slot] with its top-left at ([row], [col]); null if it does not fit. */
    fun place(state: GameState, slot: Int, row: Int, col: Int): MoveResult? {
        val piece = state.tray.getOrNull(slot)?.let(Piece::byId) ?: return null
        val mask = Board.pieceMask(piece, row, col) ?: return null
        val before = state.board
        if (before and mask != 0L) return null

        val color = piece.family.ordinal + 1
        val cells = state.cells.toMutableList()
        for ((r, c) in piece.cells) cells[(row + r) * Board.SIZE + col + c] = color
        val filled = before or mask
        val lines = Board.fullLines(filled)
        val clearMask = lines.mask()
        val clearedColors = buildMap {
            for (i in 0 until Board.CELLS) if (clearMask and (1L shl i) != 0L) put(i, cells[i])
        }
        for (i in clearedColors.keys) cells[i] = 0

        var points = piece.size
        val multiplier: Int
        val streak: Int
        val dry: Int
        if (lines.count > 0) {
            multiplier = state.streak + 1
            streak = multiplier
            dry = 0
            points += Scoring.lines(lines.count, multiplier)
        } else {
            multiplier = 0
            // A move only counts against the streak if the pieces left in the set
            // could have cleared something; forced dry moves are free.
            dry = if (Solver.canClear(before, state.trayPieces)) state.dry + 1 else state.dry
            streak = if (dry >= Scoring.STREAK_GRACE) 0 else state.streak
        }
        val after = Board.clear(filled, lines)
        val perfect = lines.count > 0 && after == 0L
        if (perfect) points += Scoring.PERFECT_CLEAR

        val tray = state.tray.toMutableList().also { it[slot] = null }
        val dealt = tray.all { it == null }
        val dealIndex = if (dealt) state.dealIndex + 1 else state.dealIndex
        val nextTray = if (dealt) Dealer.deal(after, state.seed, dealIndex).map { it.id } else tray

        return MoveResult(
            state = state.copy(
                dealIndex = dealIndex,
                cells = cells,
                tray = nextTray,
                score = state.score + points,
                streak = streak,
                dry = dry,
                linesCleared = state.linesCleared + lines.count,
                bestStreak = maxOf(state.bestStreak, streak),
                mostLinesAtOnce = maxOf(state.mostLinesAtOnce, lines.count),
            ),
            placed = mask,
            lines = lines,
            clearedColors = clearedColors,
            points = points,
            multiplier = multiplier,
            perfectClear = perfect,
            dealt = dealt,
        )
    }
}

/**
 * A game with its undo history. Undo only reaches back to the start of the current
 * set, so a dealt set can never be rerolled.
 */
@Serializable
data class Session(
    val current: GameState,
    val undo: List<GameState> = emptyList(),
) {
    val canUndo: Boolean get() = undo.isNotEmpty()

    fun play(slot: Int, row: Int, col: Int): Pair<Session, MoveResult>? {
        val result = Game.place(current, slot, row, col) ?: return null
        val history = if (result.dealt) emptyList() else undo + current
        return Session(result.state, history) to result
    }

    fun undo(): Session = if (undo.isEmpty()) this else Session(undo.last(), undo.dropLast(1))

    companion object {
        fun new(seed: Long) = Session(Game.new(seed))
    }
}
