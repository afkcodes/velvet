package codes.afk.velvet.core.designsystem.focus

import codes.afk.velvet.core.designsystem.theme.ColorMath
import codes.afk.velvet.core.designsystem.theme.Rgb
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * The main vivid colour of a picture, as the tint a title lends what has focus on its page (ADR 0020): Velvet's own
 * picker, no library. Of the pixels neither too dark nor too light (lightness .22 to .75) and colourful enough
 * (saturation over .30), each votes for its hue's bucket with its saturation; the biggest bucket's mean is the colour,
 * then its saturation is held to [MAX_SATURATION] and its lightness lowered until white words on it read at 4.5:1.
 *
 * Pure; it runs off the main thread on a small copy of the picture (a few hundred pixels).
 */
internal object VividColor {
    private const val BUCKETS = 12
    private const val MIN_LIGHTNESS = 0.22f
    private const val MAX_LIGHTNESS = 0.75f
    private const val MIN_SATURATION = 0.30f
    private const val MAX_SATURATION = 0.6f

    /** Where the search for a readable lightness starts: never a pale tint, whatever the picture's mean. */
    private const val START_LIGHTNESS = 0.5f
    private const val LIGHTNESS_STEP = 0.01f
    private const val ALPHA_SHIFT = 24
    private const val HALF_OPAQUE = 128
    private const val HALF = 0.5f
    private const val DEGREES = 360f
    private const val WHITE = 0xFFFFFF

    /** The tint of [pixels] (ARGB, any order), as `0xRRGGBB`; null when nothing in it is vivid. */
    fun of(pixels: IntArray): Int? {
        val votes = Votes()
        for (argb in pixels) {
            val hsl = Hsl.of(argb)
            val counts =
                argb ushr ALPHA_SHIFT >= HALF_OPAQUE &&
                    hsl.lightness in MIN_LIGHTNESS..MAX_LIGHTNESS &&
                    hsl.saturation > MIN_SATURATION
            if (counts) votes.add((hsl.hue / DEGREES * BUCKETS).toInt().coerceIn(0, BUCKETS - 1), argb, hsl.saturation)
        }
        return votes.winner()?.let { readableUnderWhite(Hsl.of(it)) }
    }

    private fun readableUnderWhite(mean: Hsl): Int {
        val saturation = mean.saturation.coerceAtMost(MAX_SATURATION)
        var lightness = min(mean.lightness, START_LIGHTNESS)
        var color = Hsl.rgb(mean.hue, saturation, lightness)
        while (ColorMath.contrast(WHITE, color) < ColorMath.AA && lightness > 0f) {
            lightness = max(lightness - LIGHTNESS_STEP, 0f)
            color = Hsl.rgb(mean.hue, saturation, lightness)
        }
        return color
    }

    /** Each bucket's weight and its weighted sums of red, green and blue. */
    private class Votes {
        private val weight = FloatArray(BUCKETS)
        private val red = FloatArray(BUCKETS)
        private val green = FloatArray(BUCKETS)
        private val blue = FloatArray(BUCKETS)

        fun add(bucket: Int, rgb: Int, saturation: Float) {
            weight[bucket] += saturation
            red[bucket] += Rgb.red(rgb) * saturation
            green[bucket] += Rgb.green(rgb) * saturation
            blue[bucket] += Rgb.blue(rgb) * saturation
        }

        /** The heaviest bucket's mean colour; null when no pixel voted. */
        fun winner(): Int? {
            val best = weight.indices.maxBy { weight[it] }
            val total = weight[best]
            if (total <= 0f) return null
            fun mean(sums: FloatArray) = (sums[best] / total + HALF).toInt().coerceIn(0, Rgb.MAX.toInt())
            return Rgb.of(mean(red), mean(green), mean(blue))
        }
    }
}

/** A colour as hue (degrees), saturation and lightness (0 to 1), CSS's HSL. */
internal class Hsl(val hue: Float, val saturation: Float, val lightness: Float) {
    companion object {
        private const val SEXTANT = 60f
        private const val SEXTANTS = 6f
        private const val GREEN_SEXTANT = 2f
        private const val BLUE_SEXTANT = 4f
        private const val HALF = 0.5f

        fun of(rgb: Int): Hsl {
            val r = Rgb.red(rgb) / Rgb.MAX.toFloat()
            val g = Rgb.green(rgb) / Rgb.MAX.toFloat()
            val b = Rgb.blue(rgb) / Rgb.MAX.toFloat()
            val high = max(r, max(g, b))
            val low = min(r, min(g, b))
            val lightness = (high + low) / 2f
            val chroma = high - low
            if (chroma == 0f) return Hsl(0f, 0f, lightness)
            val saturation = chroma / (1f - abs(2f * lightness - 1f))
            val sextant =
                when (high) {
                    r -> ((g - b) / chroma).mod(SEXTANTS)
                    g -> (b - r) / chroma + GREEN_SEXTANT
                    else -> (r - g) / chroma + BLUE_SEXTANT
                }
            return Hsl(sextant * SEXTANT, saturation.coerceIn(0f, 1f), lightness)
        }

        fun rgb(hue: Float, saturation: Float, lightness: Float): Int {
            val chroma = (1f - abs(2f * lightness - 1f)) * saturation
            val sextant = (hue / SEXTANT).mod(SEXTANTS)
            val second = chroma * (1f - abs(sextant.mod(2f) - 1f))
            val m = lightness - chroma / 2f
            fun channel(v: Float) = ((v + m) * Rgb.MAX.toFloat() + HALF).toInt().coerceIn(0, Rgb.MAX.toInt())
            val levels = intArrayOf(channel(chroma), channel(second), channel(0f))
            val order = Order[sextant.toInt().coerceIn(0, Order.size - 1)]
            return Rgb.of(levels[order[0]], levels[order[1]], levels[order[2]])
        }

        /**
         * Round the wheel, sextant by sextant: which level (0 the strongest, 1 the second, 2 the weakest) red, green
         * and blue each take.
         */
        private val Order =
            arrayOf(
                intArrayOf(0, 1, 2),
                intArrayOf(1, 0, 2),
                intArrayOf(2, 0, 1),
                intArrayOf(2, 1, 0),
                intArrayOf(1, 2, 0),
                intArrayOf(0, 2, 1),
            )
    }
}
