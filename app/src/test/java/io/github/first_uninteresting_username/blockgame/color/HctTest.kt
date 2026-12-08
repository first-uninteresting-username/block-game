package io.github.first_uninteresting_username.blockgame.color

import io.github.first_uninteresting_username.blockgame.game.Family
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HctTest {
    private fun assertHct(argb: Int, hue: Double, chroma: Double, tone: Double) {
        val hct = Hct.fromArgb(argb)
        assertEquals(hue, hct.hue, 0.1, "hue of ${argb.toUInt().toString(16)}")
        assertEquals(chroma, hct.chroma, 0.1, "chroma of ${argb.toUInt().toString(16)}")
        assertEquals(tone, hct.tone, 0.1, "tone of ${argb.toUInt().toString(16)}")
    }

    /** Reference values from Material Color Utilities. */
    @Test
    fun primariesMatchMaterialReference() {
        assertHct(0xFFFF0000.toInt(), 27.408, 113.357, 53.233)
        assertHct(0xFF00FF00.toInt(), 142.139, 108.410, 87.737)
        assertHct(0xFF0000FF.toInt(), 282.788, 87.230, 32.302)
    }

    @Test
    fun roundTripsInGamutColors() {
        val colors = PiecePalette.seeds.values + listOf(0xFF8492A6.toInt(), 0xFF6750A4.toInt(), 0xFF1D1B20.toInt())
        for (argb in colors) {
            val h = Hct.fromArgb(argb)
            val back = h.toArgb()
            for (shift in listOf(16, 8, 0)) {
                val a = (argb shr shift) and 0xFF
                val b = (back shr shift) and 0xFF
                assertTrue(abs(a - b) <= 1, "${argb.toUInt().toString(16)} came back as ${back.toUInt().toString(16)}")
            }
        }
    }

    @Test
    fun outOfGamutKeepsHueAndTone() {
        val argb = Hct.solve(200.0, 200.0, 50.0)
        val h = Hct.fromArgb(argb)
        assertEquals(50.0, h.tone, 0.5)
        assertEquals(200.0, h.hue, 2.0)
        assertTrue(h.chroma < 200)
    }

    @Test
    fun harmonizeMovesAtMostFifteenDegreesTowardSource() {
        val design = Hct(10.0, 50.0, 50.0)
        assertEquals(25.0, harmonize(design, Hct(100.0, 50.0, 50.0)).hue, 1e-9)
        assertEquals(355.0, harmonize(design, Hct(300.0, 50.0, 50.0)).hue, 1e-9, "wraps the short way")
        assertEquals(15.0, harmonize(design, Hct(20.0, 50.0, 50.0)).hue, 1e-9, "half of a small gap")
    }

    @Test
    fun paletteHasDistinctHuesAndRequestedTones() {
        for (dark in listOf(false, true)) {
            val palette = PiecePalette.build(0xFF6750A4.toInt(), dark)
            assertEquals(Family.entries.toSet(), palette.keys)
            val hues = palette.values.map { Hct.fromArgb(it.fill).hue }
            for (i in hues.indices) for (j in i + 1 until hues.size) {
                assertTrue(differenceDegrees(hues[i], hues[j]) > 8, "hues $hues too close")
            }
            val tone = if (dark) 70.0 else 62.0
            palette.values.forEach { assertEquals(tone, Hct.fromArgb(it.fill).tone, 1.0) }
        }
    }
}
