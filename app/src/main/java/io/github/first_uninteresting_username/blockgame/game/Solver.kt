package io.github.first_uninteresting_username.blockgame.game

/** One move: put tray piece [slot] with its top-left at ([row], [col]). */
data class Move(val slot: Int, val row: Int, val col: Int)

/**
 * Searches for an order and placement that fits every piece in a tray, clearing lines
 * between placements like the real game. Failed (board, remaining pieces) states are
 * memoized, so a full search over three pieces stays fast.
 */
object Solver {
    /**
     * A sequence of moves placing all non-null pieces of [tray] on [board],
     * or null if none exists.
     */
    fun solve(board: Long, tray: List<Piece?>): List<Move>? {
        val remaining = tray.indices.fold(0) { m, i -> if (tray[i] != null) m or (1 shl i) else m }
        val failed = Array(1 shl tray.size) { HashSet<Long>() }
        val path = ArrayList<Move>()
        return if (search(board, tray, remaining, failed, path)) path.toList() else null
    }

    fun solvable(board: Long, tray: List<Piece?>): Boolean = solve(board, tray) != null

    private fun search(
        board: Long,
        tray: List<Piece?>,
        remaining: Int,
        failed: Array<HashSet<Long>>,
        path: ArrayList<Move>,
    ): Boolean {
        if (remaining == 0) return true
        if (board in failed[remaining]) return false
        for (slot in tray.indices) {
            if (remaining and (1 shl slot) == 0) continue
            val piece = tray[slot]!!
            for (p in Board.placements(piece)) {
                if (board and p.mask != 0L) continue
                path.add(Move(slot, p.row, p.col))
                if (search(Board.placeAndClear(board, p.mask), tray, remaining and (1 shl slot).inv(), failed, path)) {
                    return true
                }
                path.removeAt(path.lastIndex)
            }
        }
        failed[remaining].add(board)
        return false
    }

    /**
     * Whether some order and placement of the non-null pieces of [tray] clears at least
     * one line on [board]. Used to decide whether a move without a clear was forced.
     */
    fun canClear(board: Long, tray: List<Piece?>): Boolean {
        val pieces = tray.filterNotNull()
        // A line can only complete if its empty cells fit in the cells we have left.
        val cells = pieces.sumOf { it.size }
        val reachable = (0 until Board.SIZE).any { i ->
            java.lang.Long.bitCount(Board.rowMasks[i] and board.inv()) <= cells ||
                java.lang.Long.bitCount(Board.colMasks[i] and board.inv()) <= cells
        }
        if (!reachable) return false
        val failed = Array(1 shl pieces.size) { HashSet<Long>() }
        return clearSearch(board, pieces, (1 shl pieces.size) - 1, failed)
    }

    private fun clearSearch(board: Long, pieces: List<Piece>, remaining: Int, failed: Array<HashSet<Long>>): Boolean {
        if (remaining == 0 || board in failed[remaining]) return false
        for (i in pieces.indices) {
            if (remaining and (1 shl i) == 0) continue
            for (p in Board.placements(pieces[i])) {
                if (board and p.mask != 0L) continue
                val placed = board or p.mask
                if (Board.fullLines(placed).count > 0) return true
                if (clearSearch(placed, pieces, remaining and (1 shl i).inv(), failed)) return true
            }
        }
        failed[remaining].add(board)
        return false
    }

    /**
     * Best next move for the hint: the first step of a full solution if one exists,
     * otherwise the first step of the longest sequence that does fit. Null when no
     * piece fits at all.
     */
    fun hint(board: Long, tray: List<Piece?>): Move? {
        solve(board, tray)?.let { return it.firstOrNull() }
        var best: List<Move> = emptyList()
        val live = tray.indices.filter { tray[it] != null }
        // Try smaller subsets: drop pieces until the rest fit.
        for (size in live.size - 1 downTo 1) {
            for (subset in subsets(live, size)) {
                val sub = tray.mapIndexed { i, p -> if (i in subset) p else null }
                val moves = solve(board, sub) ?: continue
                if (moves.size > best.size) best = moves
            }
            if (best.isNotEmpty()) return best.first()
        }
        return null
    }

    private fun subsets(items: List<Int>, size: Int): List<Set<Int>> =
        if (size == 0) listOf(emptySet())
        else if (items.size < size) emptyList()
        else subsets(items.drop(1), size - 1).map { it + items[0] } + subsets(items.drop(1), size)
}
