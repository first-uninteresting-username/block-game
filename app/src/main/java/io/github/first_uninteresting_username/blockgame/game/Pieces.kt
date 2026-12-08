package io.github.first_uninteresting_username.blockgame.game

/** Piece families. Each one gets its own hue; the order is the palette order. */
enum class Family { Dot, Line, Block, Corner, Ell, Tee, Zig }

/**
 * A fixed piece shape. Pieces never rotate, so every orientation is its own shape.
 * [cells] are (row, col) offsets from the top-left of the bounding box.
 */
class Piece(
    val id: String,
    val family: Family,
    val weight: Int,
    pattern: String,
) {
    val cells: List<Pair<Int, Int>>
    val rows: Int
    val cols: Int

    init {
        val lines = pattern.trim().split('/')
        cells = lines.flatMapIndexed { r, line ->
            line.mapIndexedNotNull { c, ch -> if (ch == '#') r to c else null }
        }
        rows = lines.size
        cols = lines.maxOf { it.length }
    }

    val size: Int get() = cells.size

    override fun toString() = id

    companion object {
        /**
         * The piece set. Patterns are rows separated by '/', '#' is a filled cell.
         * Weights make bigger pieces rarer.
         */
        val all: List<Piece> = listOf(
            Piece("dot", Family.Dot, 3, "#"),

            Piece("h2", Family.Line, 6, "##"),
            Piece("v2", Family.Line, 6, "#/#"),
            Piece("h3", Family.Line, 6, "###"),
            Piece("v3", Family.Line, 6, "#/#/#"),
            Piece("h4", Family.Line, 5, "####"),
            Piece("v4", Family.Line, 5, "#/#/#/#"),
            Piece("h5", Family.Line, 3, "#####"),
            Piece("v5", Family.Line, 3, "#/#/#/#/#"),

            Piece("sq2", Family.Block, 7, "##/##"),
            Piece("sq3", Family.Block, 2, "###/###/###"),
            Piece("r23", Family.Block, 3, "###/###"),
            Piece("r32", Family.Block, 3, "##/##/##"),

            Piece("c3a", Family.Corner, 5, "##/#."),
            Piece("c3b", Family.Corner, 5, "##/.#"),
            Piece("c3c", Family.Corner, 5, "#./##"),
            Piece("c3d", Family.Corner, 5, ".#/##"),
            Piece("c5a", Family.Corner, 2, "###/#../#.."),
            Piece("c5b", Family.Corner, 2, "###/..#/..#"),
            Piece("c5c", Family.Corner, 2, "#../#../###"),
            Piece("c5d", Family.Corner, 2, "..#/..#/###"),

            Piece("l1", Family.Ell, 3, "#./#./##"),
            Piece("l2", Family.Ell, 3, "###/#.."),
            Piece("l3", Family.Ell, 3, "##/.#/.#"),
            Piece("l4", Family.Ell, 3, "..#/###"),
            Piece("j1", Family.Ell, 3, ".#/.#/##"),
            Piece("j2", Family.Ell, 3, "#../###"),
            Piece("j3", Family.Ell, 3, "##/#./#."),
            Piece("j4", Family.Ell, 3, "###/..#"),

            Piece("t1", Family.Tee, 3, "###/.#."),
            Piece("t2", Family.Tee, 3, ".#./###"),
            Piece("t3", Family.Tee, 3, "#./##/#."),
            Piece("t4", Family.Tee, 3, ".#/##/.#"),

            Piece("s1", Family.Zig, 3, ".##/##."),
            Piece("s2", Family.Zig, 3, "#./##/.#"),
            Piece("z1", Family.Zig, 3, "##./.##"),
            Piece("z2", Family.Zig, 3, ".#/##/#."),
        )

        private val byId = all.associateBy { it.id }

        fun byId(id: String): Piece = byId.getValue(id)
    }
}
