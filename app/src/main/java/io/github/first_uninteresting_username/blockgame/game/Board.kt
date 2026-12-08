package io.github.first_uninteresting_username.blockgame.game

/**
 * Bit-level board geometry. An 8×8 board fits a [Long]: bit `row * 8 + col` is set
 * when that cell is filled. The solver works only on these masks.
 */
object Board {
    const val SIZE = 8
    const val CELLS = SIZE * SIZE

    fun bit(row: Int, col: Int): Long = 1L shl (row * SIZE + col)

    val rowMasks: LongArray = LongArray(SIZE) { r -> (0 until SIZE).fold(0L) { m, c -> m or bit(r, c) } }
    val colMasks: LongArray = LongArray(SIZE) { c -> (0 until SIZE).fold(0L) { m, r -> m or bit(r, c) } }

    /** Mask of [piece] with its top-left at ([row], [col]), or null if it would leave the board. */
    fun pieceMask(piece: Piece, row: Int, col: Int): Long? {
        if (row < 0 || col < 0 || row + piece.rows > SIZE || col + piece.cols > SIZE) return null
        return piece.cells.fold(0L) { m, (r, c) -> m or bit(row + r, col + c) }
    }

    /** Every in-bounds placement of each piece, as (row, col, mask). Cached per piece. */
    private val placements: Map<String, List<Placement>> = Piece.all.associate { piece ->
        piece.id to buildList {
            for (r in 0..SIZE - piece.rows) for (c in 0..SIZE - piece.cols) {
                add(Placement(r, c, pieceMask(piece, r, c)!!))
            }
        }
    }

    fun placements(piece: Piece): List<Placement> = placements.getValue(piece.id)

    fun fits(board: Long, piece: Piece, row: Int, col: Int): Boolean {
        val mask = pieceMask(piece, row, col) ?: return false
        return board and mask == 0L
    }

    fun fitsAnywhere(board: Long, piece: Piece): Boolean =
        placements(piece).any { board and it.mask == 0L }

    /** Rows and columns that are full in [board]. */
    fun fullLines(board: Long): Lines {
        var rows = 0
        var cols = 0
        for (i in 0 until SIZE) {
            if (board and rowMasks[i] == rowMasks[i]) rows = rows or (1 shl i)
            if (board and colMasks[i] == colMasks[i]) cols = cols or (1 shl i)
        }
        return Lines(rows, cols)
    }

    /** [board] with [lines] emptied. */
    fun clear(board: Long, lines: Lines): Long = board and lines.mask().inv()

    /** Place without checking, then clear full lines. Used by the solver. */
    fun placeAndClear(board: Long, mask: Long): Long {
        val placed = board or mask
        return clear(placed, fullLines(placed))
    }
}

class Placement(val row: Int, val col: Int, val mask: Long)

/** Full rows and columns, as bit sets of their indices. */
data class Lines(val rows: Int, val cols: Int) {
    val count: Int get() = Integer.bitCount(rows) + Integer.bitCount(cols)

    fun mask(): Long {
        var m = 0L
        for (i in 0 until Board.SIZE) {
            if (rows and (1 shl i) != 0) m = m or Board.rowMasks[i]
            if (cols and (1 shl i) != 0) m = m or Board.colMasks[i]
        }
        return m
    }
}
