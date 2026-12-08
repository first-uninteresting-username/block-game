package io.github.first_uninteresting_username.blockgame.color

import io.github.first_uninteresting_username.blockgame.game.Family

/** Colors of one piece family: the cell body, its lit top edge and its shaded bottom edge. */
data class CellColors(val fill: Int, val light: Int, val shade: Int)

/**
 * Piece colors. Hues come from the Hack Club brand palette (design.hackclub.com/tokens),
 * harmonized toward the wallpaper's primary color the way Material harmonizes custom
 * colors. Tones are chosen per light/dark mode, so the hex values only lend their hue
 * and chroma.
 */
object PiecePalette {
    /** Hack Club brand colors that lend each family its hue. */
    val seeds: Map<Family, Int> = mapOf(
        Family.Dot to 0xFFF1C40F.toInt(), // yellow
        Family.Line to 0xFF5BC0DE.toInt(), // cyan
        Family.Block to 0xFFEC3750.toInt(), // red
        Family.Corner to 0xFF33D6A6.toInt(), // green
        Family.Ell to 0xFFFF8C37.toInt(), // orange
        Family.Tee to 0xFFA633D6.toInt(), // purple
        Family.Zig to 0xFF338EDA.toInt(), // blue
    )

    /** Hack Club gray: ghost previews and hints. */
    const val GRAY = 0xFF8492A6.toInt()

    private const val MIN_CHROMA = 48.0

    fun build(primary: Int, dark: Boolean): Map<Family, CellColors> {
        val source = Hct.fromArgb(primary)
        val (fill, light, shade) = if (dark) Triple(70.0, 84.0, 52.0) else Triple(62.0, 78.0, 44.0)
        return seeds.mapValues { (_, seed) ->
            val h = harmonize(Hct.fromArgb(seed), source)
            val chroma = maxOf(h.chroma, MIN_CHROMA)
            CellColors(
                fill = Hct.solve(h.hue, chroma, fill),
                light = Hct.solve(h.hue, chroma * 0.8, light),
                shade = Hct.solve(h.hue, chroma, shade),
            )
        }
    }

    /** The gray at a tone that reads on the board in each mode. */
    fun ghost(primary: Int, dark: Boolean): Int {
        val g = harmonize(Hct.fromArgb(GRAY), Hct.fromArgb(primary))
        return Hct.solve(g.hue, g.chroma, if (dark) 70.0 else 55.0)
    }
}
