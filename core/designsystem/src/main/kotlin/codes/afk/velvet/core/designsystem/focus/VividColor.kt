package codes.afk.velvet.core.designsystem.focus

import codes.afk.velvet.core.designsystem.theme.ColorMath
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
    private const val HALF_OPAQUE = 128
    private const val HALF = 0.5f
    private const val DEGREES = 360f
    private const val WHITE = 0xFFFFFF

    /** The tint of [pixels] (ARGB, any order), as `0xRRGGBB`; null when nothing in it is vivid. */
    fun of(pixels: IntArray): Int? {
        val weight = FloatArray(BUCKETS)
        val sums = FloatArray(BUCKETS * 3)
        for (argb in pixels) {
            if (argb ushr 24 < HALF_OPAQUE) continue
            val hsl = Hsl.of(argb)
            if (hsl.lightness !in MIN_LIGHTNESS..MAX_LIGHTNESS || hsl.saturation <= MIN_SATURATION) continue
            val bucket = (hsl.hue / DEGREES * BUCKETS).toInt().coerceIn(0, BUCKETS - 1)
            weight[bucket] += hsl.saturation
            sums[bucket * 3] += ColorMath.red(argb) * hsl.saturation
            sums[bucket * 3 + 1] += ColorMath.green(argb) * hsl.saturation
            sums[bucket * 3 + 2] += ColorMath.blue(argb) * hsl.saturation
        }
        val best = weight.indices.maxBy { weight[it] }
        if (weight[best] <= 0f) return null
        fun mean(channel: Int) = (sums[best * 3 + channel] / weight[best] + HALF).toInt().coerceIn(0, 255)
        return readableUnderWhite(Hsl.of(ColorMath.rgb(mean(0), mean(1), mean(2))))
    }

    private fun readableUnderWhite(mean: Hsl): Int {
        val saturation = mean.saturation.coerceAtMost(MAX_SATURATION)
        var lightness = min(mean.lightness, START_LIGHTNESS)
        var color = Hsl.rgb(mean.hue, saturation, lightness)
        while (ColorMath.contrast(WHITE, color) < ColorMath.AA && lightness > 0f) {
            lightness -= LIGHTNESS_STEP
            color = Hsl.rgb(mean.hue, saturation, max(lightness, 0f))
        }
        return color
    }
}

/** A colour as hue (degrees), saturation and lightness (0 to 1), CSS's HSL. */
internal class Hsl(val hue: Float, val saturation: Float, val lightness: Float) {
    companion object {
        private const val CHANNEL = 255f
        private const val SEXTANT = 60f
        private const val SEXTANTS = 6f

        fun of(rgb: Int): Hsl {
            val r = ColorMath.red(rgb) / CHANNEL
            val g = ColorMath.green(rgb) / CHANNEL
            val b = ColorMath.blue(rgb) / CHANNEL
            val high = max(r, max(g, b))
            val low = min(r, min(g, b))
            val lightness = (high + low) / 2f
            val chroma = high - low
            if (chroma == 0f) return Hsl(0f, 0f, lightness)
            val saturation = chroma / (1f - abs(2f * lightness - 1f))
            val sextant =
                when (high) {
                    r -> ((g - b) / chroma).mod(SEXTANTS)
                    g -> (b - r) / chroma + 2f
                    else -> (r - g) / chroma + 4f
                }
            return Hsl(sextant * SEXTANT, saturation.coerceIn(0f, 1f), lightness)
        }

        fun rgb(hue: Float, saturation: Float, lightness: Float): Int {
            val chroma = (1f - abs(2f * lightness - 1f)) * saturation
            val sextant = (hue / SEXTANT).mod(SEXTANTS)
            val second = chroma * (1f - abs(sextant.mod(2f) - 1f))
            val (r, g, b) =
                when (sextant.toInt()) {
                    0 -> Triple(chroma, second, 0f)
                    1 -> Triple(second, chroma, 0f)
                    2 -> Triple(0f, chroma, second)
                    3 -> Triple(0f, second, chroma)
                    4 -> Triple(second, 0f, chroma)
                    else -> Triple(chroma, 0f, second)
                }
            val m = lightness - chroma / 2f
            fun channel(v: Float) = ((v + m) * CHANNEL + 0.5f).toInt().coerceIn(0, 255)
            return ColorMath.rgb(channel(r), channel(g), channel(b))
        }
    }
}
