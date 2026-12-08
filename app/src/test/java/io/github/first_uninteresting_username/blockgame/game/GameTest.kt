package io.github.first_uninteresting_username.blockgame.game

import kotlinx.serialization.json.Json
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BoardTest {
    @Test
    fun piecePatternsParse() {
        val l = Piece.byId("l1")
        assertEquals(3, l.rows)
        assertEquals(2, l.cols)
        assertEquals(listOf(0 to 0, 1 to 0, 2 to 0, 2 to 1), l.cells)
        assertEquals(Piece.all.size, Piece.all.map { it.id }.toSet().size, "ids are unique")
    }

    @Test
    fun outOfBoundsHasNoMask() {
        assertNull(Board.pieceMask(Piece.byId("h5"), 0, 4))
        assertNotNull(Board.pieceMask(Piece.byId("h5"), 0, 3))
    }

    @Test
    fun fullRowAndColumnAreFound() {
        val board = Board.rowMasks[2] or Board.colMasks[5]
        val lines = Board.fullLines(board)
        assertEquals(1 shl 2, lines.rows)
        assertEquals(1 shl 5, lines.cols)
        assertEquals(0L, Board.clear(board, lines))
    }
}

class ScoringTest {
    /** State with row 0 filled except its last [gap] cells, tray of the given pieces. */
    private fun rowGap(gap: Int, vararg tray: String): GameState {
        val cells = MutableList(Board.CELLS) { 0 }
        for (c in 0 until Board.SIZE - gap) cells[c] = 1
        cells[63] = 1 // keep the board from being cleared entirely
        return GameState(seed = 1, dealIndex = 0, cells = cells, tray = tray.toList())
    }

    @Test
    fun placingWithoutClearScoresCells() {
        val r = Game.place(rowGap(2, "sq2", "dot", "dot"), 0, 3, 3)!!
        assertEquals(4, r.points)
        assertEquals(0, r.lines.count)
        assertEquals(1, r.state.dry)
    }

    @Test
    fun singleClearUsesMultiplierOne() {
        val r = Game.place(rowGap(2, "h2", "dot", "dot"), 0, 0, 6)!!
        assertEquals(1, r.lines.count)
        assertEquals(1, r.multiplier)
        assertEquals(2 + 10, r.points)
        assertEquals(1, r.state.streak)
    }

    @Test
    fun doubleClearIsSquared() {
        val cells = MutableList(Board.CELLS) { 0 }
        for (c in 0 until 7) { cells[c] = 1; cells[8 + c] = 1 }
        cells[63] = 1
        val s = GameState(1, 0, cells, listOf("v2", "dot", "dot"))
        val r = Game.place(s, 0, 0, 7)!!
        assertEquals(2, r.lines.count)
        assertEquals(2 + 10 * 4, r.points)
    }

    @Test
    fun streakGrowsAndResetsAfterThreeDryMoves() {
        val s = rowGap(1, "dot", "dot", "dot").copy(streak = 2)
        val clear = Game.place(s, 0, 0, 7)!!
        assertEquals(3, clear.multiplier)
        assertEquals(1 + 10 * 3, clear.points)
        assertEquals(3, clear.state.streak)

        // Row 7 is one cell short (col 6), so every dot could clear it; placing elsewhere counts.
        val cells = clear.state.cells.toMutableList()
        for (c in 0 until 6) cells[7 * 8 + c] = 1
        var st = clear.state.copy(cells = cells, tray = listOf("dot", "dot", "dot"))
        st = Game.place(st, 0, 4, 0)!!.state
        st = Game.place(st, 1, 4, 2)!!.state
        assertEquals(3, st.streak, "two dry moves keep the streak")
        st = Game.place(st, 2, 4, 4)!!.state
        assertEquals(0, st.streak, "third dry move resets it")
    }

    @Test
    fun forcedDryMovesKeepTheStreak() {
        // Nearly empty board: three dots can't complete any line, so no move counts.
        val cells = MutableList(Board.CELLS) { 0 }
        cells[63] = 1
        var st = GameState(1, 0, cells, listOf("dot", "dot", "dot"), streak = 4, dry = 2)
        st = Game.place(st, 0, 0, 0)!!.state
        st = Game.place(st, 1, 2, 2)!!.state
        assertEquals(2, st.dry)
        assertEquals(4, st.streak)
    }

    @Test
    fun canClearSeesMultiPieceClears() {
        // Row 0 needs 4 cells: only h2 + h2 together complete it.
        var board = 0L
        for (c in 0 until 4) board = board or Board.bit(0, c)
        val h2 = Piece.byId("h2")
        assertTrue(Solver.canClear(board, listOf(h2, h2, null)))
        assertFalse(Solver.canClear(board, listOf(h2, null, null)))
        assertFalse(Solver.canClear(0L, listOf(Piece.byId("sq3"), Piece.byId("sq3"), Piece.byId("dot"))))
        assertTrue(Solver.canClear(0L, listOf(Piece.byId("h5"), Piece.byId("h3"), null)))
    }

    @Test
    fun perfectClearBonus() {
        val cells = MutableList(Board.CELLS) { 0 }
        for (c in 0 until 7) cells[c] = 1
        val s = GameState(1, 0, cells, listOf("dot", "dot", "dot"))
        val r = Game.place(s, 0, 0, 7)!!
        assertTrue(r.perfectClear)
        assertEquals(1 + 10 + Scoring.PERFECT_CLEAR, r.points)
    }

    @Test
    fun overlapIsRejected() {
        assertNull(Game.place(rowGap(2, "dot", "dot", "dot"), 0, 0, 0))
    }

    @Test
    fun clearedCellsKeepTheirColorsInTheResult() {
        val r = Game.place(rowGap(2, "h2", "dot", "dot"), 0, 0, 6)!!
        assertEquals(8, r.clearedColors.size)
        assertEquals(Family.Line.ordinal + 1, r.clearedColors[7])
    }
}

class SolverTest {
    @Test
    fun solvesEmptyBoard() {
        val tray = listOf("sq3", "h5", "v5").map(Piece::byId)
        val moves = Solver.solve(0L, tray)!!
        assertEquals(3, moves.size)
    }

    @Test
    fun needsClearBetweenPlacements() {
        // Full except column 7 and row 7's first three cells. The 3×3 only fits after
        // lines clear: v5 in column 7 completes rows 0..4.
        var board = -1L
        for (r in 0 until 8) board = board and Board.bit(r, 7).inv()
        for (c in 0 until 3) board = board and Board.bit(7, c).inv()
        assertFalse(Board.fitsAnywhere(board, Piece.byId("sq3")))
        val tray = listOf(Piece.byId("sq3"), Piece.byId("v5"), Piece.byId("v3"))
        val moves = Solver.solve(board, tray)!!
        assertTrue(moves.first().slot != 0, "the square cannot go first")
    }

    @Test
    fun reportsUnsolvable() {
        // Checkerboard: no two adjacent empty cells, nothing but a dot fits.
        var board = 0L
        for (r in 0 until 8) for (c in 0 until 8) if ((r + c) % 2 == 0) board = board or Board.bit(r, c)
        assertNull(Solver.solve(board, listOf(Piece.byId("h2"), Piece.byId("dot"), null)))
        assertNotNull(Solver.solve(board, listOf(Piece.byId("dot"), Piece.byId("dot"), null)))
    }

    @Test
    fun hintFallsBackToPartialSolution() {
        var board = 0L
        for (r in 0 until 8) for (c in 0 until 8) if ((r + c) % 2 == 0) board = board or Board.bit(r, c)
        val hint = Solver.hint(board, listOf(Piece.byId("h2"), Piece.byId("dot"), null))
        assertEquals(1, hint?.slot)
    }
}

class DealerTest {
    /**
     * The core promise: on any board the game can reach, every dealt set fits in full.
     * Plays thousands of random games with a careless player and checks every deal.
     */
    @Test
    fun everyDealFitsOnReachableBoards() {
        var deals = 0
        for (seed in 0L until 300L) {
            val random = Random(seed)
            var session = Session.new(seed)
            assertTrue(Solver.solvable(session.current.board, session.current.trayPieces))
            repeat(200) {
                val state = session.current
                if (state.isOver) return@repeat
                // Careless player: random piece, random legal spot.
                val options = state.trayPieces.withIndex().filter { it.value != null }.flatMap { (slot, piece) ->
                    Board.placements(piece!!).filter { state.board and it.mask == 0L }.map { Move(slot, it.row, it.col) }
                }
                val move = options[random.nextInt(options.size)]
                val (next, result) = session.play(move.slot, move.row, move.col)!!
                if (result.dealt) {
                    deals++
                    assertTrue(
                        Solver.solvable(next.current.board, next.current.trayPieces),
                        "seed $seed deal ${next.current.dealIndex} cannot be placed",
                    )
                }
                session = next
            }
        }
        assertTrue(deals > 1000, "exercised $deals deals")
    }

    @Test
    fun dealsAreReproducible() {
        assertEquals(Dealer.deal(0L, 42, 3), Dealer.deal(0L, 42, 3))
    }

    @Test
    fun crowdedBoardStillGetsAPlayableSet() {
        // Every row and column has exactly one gap on the diagonal: only dots fit.
        var board = -1L
        for (i in 0 until 8) board = board and Board.bit(i, i).inv()
        val set = Dealer.deal(board, 7, 1)
        assertTrue(Solver.solvable(board, set))
    }
}

class SessionTest {
    @Test
    fun undoStaysWithinTheSet() {
        var s = Session.new(5)
        val first = s.current
        val move = Solver.solve(first.board, first.trayPieces)!!
        s = s.play(move[0].slot, move[0].row, move[0].col)!!.first
        assertTrue(s.canUndo)
        assertEquals(first, s.undo().current)

        s = s.play(move[1].slot, move[1].row, move[1].col)!!.first
        val (afterDeal, result) = s.play(move[2].slot, move[2].row, move[2].col)!!
        assertTrue(result.dealt)
        assertFalse(afterDeal.canUndo, "a new deal cannot be undone")
    }

    @Test
    fun roundTripsThroughJson() {
        var s = Session.new(9)
        val m = Solver.solve(s.current.board, s.current.trayPieces)!![0]
        s = s.play(m.slot, m.row, m.col)!!.first
        val json = Json.encodeToString(s)
        assertEquals(s, Json.decodeFromString<Session>(json))
    }
}
