package io.github.first_uninteresting_username.blockgame.color

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * HCT: CAM16 hue and chroma with CIE L* as tone, the color space Material color
 * schemes are built in. Viewing conditions are the Material defaults: sRGB D65 white,
 * mid-grey background (L* 50), average surround.
 *
 * Only what the game needs: ARGB → HCT, and HCT → the closest in-gamut ARGB, which
 * keeps hue and tone and lowers chroma until the color fits sRGB.
 */
data class Hct(val hue: Double, val chroma: Double, val tone: Double) {
    fun toArgb(): Int = solve(hue, chroma, tone)

    companion object {
        fun fromArgb(argb: Int): Hct {
            val (x, y, z) = xyzFromArgb(argb)
            val cam = Cam.fromXyz(x, y, z)
            return Hct(cam.hue, cam.chroma, lstarFromY(y))
        }

        fun from(hue: Double, chroma: Double, tone: Double): Hct = fromArgb(solve(hue, chroma, tone))

        /** Closest sRGB color to the requested hue, chroma and tone. */
        fun solve(hue: Double, chroma: Double, tone: Double): Int {
            if (tone <= 0.0001) return 0xFF000000.toInt()
            if (tone >= 99.9999) return 0xFFFFFFFF.toInt()
            val h = sanitizeDegrees(hue)
            atChroma(h, chroma, tone)?.let { return it }
            // Out of gamut: the highest chroma that still fits.
            var lo = 0.0
            var hi = chroma
            var best = atChroma(h, 0.0, tone)!!
            repeat(24) {
                val mid = (lo + hi) / 2
                val argb = atChroma(h, mid, tone)
                if (argb != null) { best = argb; lo = mid } else hi = mid
            }
            return best
        }

        /** The color with this hue, chroma and tone, or null if it lies outside sRGB. */
        private fun atChroma(hue: Double, chroma: Double, tone: Double): Int? {
            val targetY = yFromLstar(tone)
            // Find the CAM16 lightness J whose color has the target luminance.
            var lo = 0.0
            var hi = 100.0
            var rgb = DoubleArray(3)
            repeat(40) {
                val j = (lo + hi) / 2
                val xyz = Cam.toXyz(j, chroma, hue)
                rgb = linearRgbFromXyz(xyz)
                if (xyz[1] < targetY) lo = j else hi = j
            }
            val eps = 1e-4
            if (rgb.any { it < -eps || it > 1 + eps }) return null
            return argbFromLinear(rgb)
        }
    }
}

/** Shift [design]'s hue toward [source]'s by half their difference, at most 15°. Material's harmonize rule. */
fun harmonize(design: Hct, source: Hct): Hct {
    val diff = differenceDegrees(design.hue, source.hue)
    val rotation = min(diff * 0.5, 15.0)
    val direction = if (sanitizeDegrees(source.hue - design.hue) <= 180.0) 1.0 else -1.0
    return design.copy(hue = sanitizeDegrees(design.hue + rotation * direction))
}

fun sanitizeDegrees(degrees: Double): Double = ((degrees % 360.0) + 360.0) % 360.0

fun differenceDegrees(a: Double, b: Double): Double = 180.0 - abs(abs(a - b) - 180.0)

// --- CIE helpers -----------------------------------------------------------------------

private const val WHITE_X = 95.047
private const val WHITE_Y = 100.0
private const val WHITE_Z = 108.883

private fun linearize(channel: Int): Double {
    val n = channel / 255.0
    return if (n <= 0.040449936) n / 12.92 else ((n + 0.055) / 1.055).pow(2.4)
}

private fun delinearize(linear: Double): Int {
    val n = linear.coerceIn(0.0, 1.0)
    val d = if (n <= 0.0031308) n * 12.92 else 1.055 * n.pow(1.0 / 2.4) - 0.055
    return (d * 255.0).roundToInt().coerceIn(0, 255)
}

private fun xyzFromArgb(argb: Int): DoubleArray {
    val r = linearize((argb shr 16) and 0xFF) * 100
    val g = linearize((argb shr 8) and 0xFF) * 100
    val b = linearize(argb and 0xFF) * 100
    return doubleArrayOf(
        0.41233895 * r + 0.35762064 * g + 0.18051042 * b,
        0.2126 * r + 0.7152 * g + 0.0722 * b,
        0.01932141 * r + 0.11916382 * g + 0.95034478 * b,
    )
}

/** Linear sRGB in 0..1 (possibly out of range) from XYZ in 0..100. */
private fun linearRgbFromXyz(xyz: DoubleArray): DoubleArray {
    val (x, y, z) = xyz.map { it / 100 }
    return doubleArrayOf(
        3.2413774792388685 * x - 1.5376652402851851 * y - 0.49885366846268053 * z,
        -0.9691452513005321 * x + 1.8758853451067872 * y + 0.04156585616912061 * z,
        0.05562093689691305 * x - 0.20395524564742123 * y + 1.0571799111220335 * z,
    )
}

private fun argbFromLinear(rgb: DoubleArray): Int =
    (0xFF shl 24) or (delinearize(rgb[0]) shl 16) or (delinearize(rgb[1]) shl 8) or delinearize(rgb[2])

fun lstarFromY(y: Double): Double {
    val t = y / 100.0
    val e = 216.0 / 24389.0
    val f = if (t > e) cbrt(t) else (24389.0 / 27.0 * t + 16) / 116
    return 116 * f - 16
}

fun yFromLstar(lstar: Double): Double {
    val ft = (lstar + 16) / 116
    val ft3 = ft * ft * ft
    val e = 216.0 / 24389.0
    return 100.0 * if (ft3 > e) ft3 else (116 * ft - 16) / (24389.0 / 27.0)
}

// --- CAM16 -----------------------------------------------------------------------------

private class Cam(val hue: Double, val chroma: Double) {
    companion object {
        private val m16 = arrayOf(
            doubleArrayOf(0.401288, 0.650173, -0.051461),
            doubleArrayOf(-0.250268, 1.204414, 0.045854),
            doubleArrayOf(-0.002079, 0.048952, 0.953127),
        )
        private val m16Inv = arrayOf(
            doubleArrayOf(1.8620678, -1.0112547, 0.14918678),
            doubleArrayOf(0.38752654, 0.62144744, -0.00897398),
            doubleArrayOf(-0.01584150, -0.03412294, 1.0499644),
        )

        private fun mul(m: Array<DoubleArray>, v: DoubleArray) =
            DoubleArray(3) { i -> m[i][0] * v[0] + m[i][1] * v[1] + m[i][2] * v[2] }

        // Default viewing conditions.
        private val adaptingLuminance = 200.0 / Math.PI * yFromLstar(50.0) / 100.0
        private val backgroundY = yFromLstar(50.0)
        private const val F = 1.0
        private const val C = 0.69
        private const val NC = F
        private val n = backgroundY / WHITE_Y
        private val z = 1.48 + sqrt(n)
        private val nbb = 0.725 / n.pow(0.2)
        private val ncb = nbb
        private val fl: Double
        private val rgbD: DoubleArray
        private val aw: Double

        init {
            val la = adaptingLuminance
            val d = (F * (1 - 1 / 3.6 * exp((-la - 42) / 92))).coerceIn(0.0, 1.0)
            val rgbW = mul(m16, doubleArrayOf(WHITE_X, WHITE_Y, WHITE_Z))
            rgbD = DoubleArray(3) { d * (100 / rgbW[it]) + 1 - d }
            val k = 1 / (5 * la + 1)
            val k4 = k * k * k * k
            val k4f = 1 - k4
            fl = k4 * la + 0.1 * k4f * k4f * cbrt(5 * la)
            val rgbA = DoubleArray(3) {
                val af = (fl * rgbD[it] * rgbW[it] / 100).pow(0.42)
                400 * af / (af + 27.13)
            }
            aw = (2 * rgbA[0] + rgbA[1] + 0.05 * rgbA[2]) * nbb
        }

        private val alphaFactor = (1.64 - 0.29.pow(n)).pow(0.73)

        fun fromXyz(x: Double, y: Double, zz: Double): Cam {
            val rgbC = mul(m16, doubleArrayOf(x, y, zz))
            val ra = DoubleArray(3) {
                val adapted = rgbD[it] * rgbC[it]
                val af = (fl * abs(adapted) / 100).pow(0.42)
                sign(adapted) * 400 * af / (af + 27.13)
            }
            val a = (11 * ra[0] - 12 * ra[1] + ra[2]) / 11
            val b = (ra[0] + ra[1] - 2 * ra[2]) / 9
            val u = (20 * ra[0] + 20 * ra[1] + 21 * ra[2]) / 20
            val p2 = (40 * ra[0] + 20 * ra[1] + ra[2]) / 20
            val hue = sanitizeDegrees(Math.toDegrees(atan2(b, a)))
            val ac = p2 * nbb
            val j = 100 * (ac / aw).pow(C * z)
            val huePrime = if (hue < 20.14) hue + 360 else hue
            val eHue = 0.25 * (cos(Math.toRadians(huePrime) + 2) + 3.8)
            val p1 = 50000.0 / 13 * eHue * NC * ncb
            val t = p1 * hypot(a, b) / (u + 0.305)
            val alpha = t.pow(0.9) * alphaFactor
            return Cam(hue, alpha * sqrt(j / 100))
        }

        /** XYZ (0..100) of the CAM16 color with lightness [j], chroma [chroma] and hue [hue]. */
        fun toXyz(j: Double, chroma: Double, hue: Double): DoubleArray {
            val alpha = if (chroma == 0.0 || j == 0.0) 0.0 else chroma / sqrt(j / 100)
            val t = (alpha / alphaFactor).pow(1 / 0.9)
            val hRad = Math.toRadians(hue)
            val eHue = 0.25 * (cos(hRad + 2) + 3.8)
            val ac = aw * (j / 100).pow(1 / (C * z))
            val p1 = eHue * (50000.0 / 13) * NC * ncb
            val p2 = ac / nbb
            val hSin = sin(hRad)
            val hCos = cos(hRad)
            val gamma = 23 * (p2 + 0.305) * t / (23 * p1 + 11 * t * hCos + 108 * t * hSin)
            val a = gamma * hCos
            val b = gamma * hSin
            val ra = doubleArrayOf(
                (460 * p2 + 451 * a + 288 * b) / 1403,
                (460 * p2 - 891 * a - 261 * b) / 1403,
                (460 * p2 - 220 * a - 6300 * b) / 1403,
            )
            val rgbF = DoubleArray(3) {
                val base = max(0.0, 27.13 * abs(ra[it]) / (400 - abs(ra[it])))
                sign(ra[it]) * (100 / fl) * base.pow(1 / 0.42) / rgbD[it]
            }
            return mul(m16Inv, rgbF)
        }
    }
}
