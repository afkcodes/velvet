package codes.afk.velvet.core.designsystem.frost

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * The room's picture, baked once per title off the main thread, as the mock's CSS draws it: the art cover-cropped to a
 * square, `blur(60px) saturate(1.25) brightness(.72)`. Pure, so it is tested without a device.
 *
 * The square is [SAMPLE] pixels for [Frost.RoomPicture] (about 9 dp a pixel: a blur this wide leaves nothing finer),
 * surrounded by [PAD] transparent pixels, because a CSS blur fades the picture's edges into what is outside it. The
 * blur is a Gaussian of the CSS standard deviation, made of three box blurs on premultiplied colour.
 */
internal object RoomBake {
    /** The picture's edge in pixels. */
    const val SAMPLE: Int = 96

    /** The blur in the sample's pixels: 60 dp of a 900 dp picture drawn from 96 pixels. */
    val SIGMA: Float = Frost.RoomBlur.value * SAMPLE / Frost.RoomPicture.value

    /** Room for the blur to spread past the picture's edge: three standard deviations, where it has all but ended. */
    val PAD: Int = ceil(SIGMA * 3f).toInt()

    /** The baked picture's edge: the sample and its margin on both sides. */
    val EDGE: Int = SAMPLE + 2 * PAD

    private const val PASSES = 3
    private const val CHANNEL = 255f

    /**
     * Bakes [square], `SAMPLE x SAMPLE` ARGB (not premultiplied, as `Bitmap.getPixels` gives them), into `EDGE x EDGE`
     * ARGB of the same kind, ready for `Bitmap.createBitmap`.
     */
    fun bake(square: IntArray): IntArray {
        require(square.size == SAMPLE * SAMPLE) { "a room is baked from $SAMPLE x $SAMPLE pixels, not ${square.size}" }
        val planes = Planes(EDGE)
        for (y in 0 until SAMPLE) {
            for (x in 0 until SAMPLE) planes.put((y + PAD) * EDGE + x + PAD, square[y * SAMPLE + x])
        }
        boxesFor(SIGMA, PASSES).forEach { radius -> planes.blur(radius) }
        return IntArray(EDGE * EDGE) { planes.toned(it) }
    }

    /**
     * The radii of [passes] box blurs whose sum is closest to a Gaussian of [sigma] (Wells, "Efficient synthesis of
     * Gaussian filters by cascaded uniform filters"). Pure.
     */
    fun boxesFor(sigma: Float, passes: Int): List<Int> {
        val ideal = sqrt(12f * sigma * sigma / passes + 1f)
        var lower = floor(ideal).toInt()
        if (lower % 2 == 0) lower--
        val upper = lower + 2
        val lowerCount =
            ((12f * sigma * sigma - passes * lower * lower - 4f * passes * lower - 3f * passes) / (-4f * lower - 4f))
                .roundToInt()
        return List(passes) { if (it < lowerCount) (lower - 1) / 2 else (upper - 1) / 2 }
    }

    /** CSS `saturate()` (the filter effects matrix) and `brightness()`, on one premultiplied pixel. */
    private fun Planes.toned(i: Int): Int {
        val alpha = a[i]
        if (alpha <= 0f) return 0
        // The matrix leaves the luminance where it is and moves each channel away from it by the saturation.
        val luminance = LR * r[i] + LG * g[i] + LB * b[i]
        fun toned(channel: Float): Int {
            val saturated = luminance + Frost.ROOM_SATURATION * (channel - luminance)
            return byteOf((saturated * Frost.ROOM_BRIGHTNESS / alpha).coerceIn(0f, 1f))
        }
        return (byteOf(alpha) shl ALPHA_SHIFT) or
            (toned(r[i]) shl RED_SHIFT) or
            (toned(g[i]) shl GREEN_SHIFT) or
            toned(b[i])
    }

    private fun byteOf(v: Float): Int = (v * CHANNEL).roundToInt().coerceIn(0, BYTE)

    private const val BYTE = 0xFF
    private const val ALPHA_SHIFT = 24
    private const val RED_SHIFT = 16
    private const val GREEN_SHIFT = 8

    // The luminance weights of CSS's saturate matrix.
    private const val LR = .2126f
    private const val LG = .7152f
    private const val LB = .0722f

    /** A picture's premultiplied channels as floats, 0 to 1, [edge] square. */
    private class Planes(private val edge: Int) {
        val a = FloatArray(edge * edge)
        val r = FloatArray(edge * edge)
        val g = FloatArray(edge * edge)
        val b = FloatArray(edge * edge)
        private val scratch = FloatArray(edge * edge)

        fun put(i: Int, argb: Int) {
            val alpha = ((argb ushr ALPHA_SHIFT) and BYTE) / CHANNEL
            a[i] = alpha
            r[i] = ((argb shr RED_SHIFT) and BYTE) / CHANNEL * alpha
            g[i] = ((argb shr GREEN_SHIFT) and BYTE) / CHANNEL * alpha
            b[i] = (argb and BYTE) / CHANNEL * alpha
        }

        fun blur(radius: Int) {
            if (radius <= 0) return
            for (channel in listOf(a, r, g, b)) {
                for (line in 0 until edge) slide(channel, scratch, line * edge, 1, radius)
                for (line in 0 until edge) slide(scratch, channel, line, edge, radius)
            }
        }

        /** One line of a box blur: a sliding window; past the ends is transparent, as outside the picture is. */
        private fun slide(src: FloatArray, dst: FloatArray, start: Int, step: Int, radius: Int) {
            val width = (2 * radius + 1).toFloat()
            fun at(i: Int): Float = if (i < 0 || i >= edge) 0f else src[start + i * step]
            var sum = 0f
            for (i in -radius..radius) sum += at(i)
            for (i in 0 until edge) {
                dst[start + i * step] = sum / width
                sum += at(i + radius + 1) - at(i - radius)
            }
        }
    }
}
