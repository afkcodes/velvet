package codes.afk.velvet.core.designsystem.component

import android.graphics.Bitmap
import androidx.core.graphics.createBitmap
import java.nio.IntBuffer
import kotlin.math.roundToInt

private const val BYTE = 0xFF
private const val GREEN_SHIFT = 8
private const val BLUE_SHIFT = 16
private const val ALPHA_SHIFT = 24

/** Fixed point for a share of a channel: a multiply and a shift. */
private const val FIXED_BITS = 16
private const val FIXED_ONE = 1 shl FIXED_BITS
private const val FIXED_HALF = FIXED_ONE shr 1

// The luminance weights of the platform's saturation matrix (`ColorMatrix.setSaturation`), as the live blur uses.
private const val LR = .213f
private const val LG = .715f
private const val LB = .072f

/**
 * A picture's pixels as the bitmap holds them, [width] by [height]: premultiplied, four bytes each in memory order
 * (red, green, blue, alpha from the low byte up), so the bake works on them with nothing converted in or out.
 */
internal class Pixels(val width: Int, val height: Int, val data: IntArray) {
    /** A bitmap of these pixels. */
    fun toBitmap(): Bitmap = createBitmap(width, height).apply { copyPixelsFromBuffer(IntBuffer.wrap(data)) }

    /**
     * Rows [first] to [last] (not included), each faded to [share] of itself (0 to 1, clamped): a band's mask applied
     * where the band is small.
     */
    fun rows(first: Int, last: Int, share: (row: Int) -> Float): Pixels {
        val out = IntArray((last - first) * width)
        for (row in first until last) {
            val m = (share(row).coerceIn(0f, 1f) * FIXED_ONE).roundToInt()
            val from = row * width
            val to = (row - first) * width
            when {
                m >= FIXED_ONE -> data.copyInto(out, to, from, from + width)
                m > 0 -> for (x in 0 until width) out[to + x] = faded(data[from + x], m)
            }
        }
        return Pixels(width, last - first, out)
    }

    /** Saturated, in place, as CSS `saturate()` and the platform's matrix do it: 1 leaves the picture as it is. */
    fun saturate(saturation: Float) {
        if (saturation == 1f) return
        val keep = 1f - saturation
        for (i in data.indices) {
            val c = data[i]
            val alpha = (c ushr ALPHA_SHIFT) and BYTE
            val r = (c and BYTE).toFloat()
            val g = ((c ushr GREEN_SHIFT) and BYTE).toFloat()
            val b = ((c ushr BLUE_SHIFT) and BYTE).toFloat()
            // The luminance stays; each channel moves away from it by the saturation.
            val grey = keep * (LR * r + LG * g + LB * b)
            data[i] =
                (alpha shl ALPHA_SHIFT) or
                    (saturated(grey, saturation, b, alpha) shl BLUE_SHIFT) or
                    (saturated(grey, saturation, g, alpha) shl GREEN_SHIFT) or
                    saturated(grey, saturation, r, alpha)
        }
    }

    companion object {
        /** [bitmap]'s pixels, ARGB_8888. */
        fun of(bitmap: Bitmap): Pixels {
            val data = IntArray(bitmap.width * bitmap.height)
            bitmap.copyPixelsToBuffer(IntBuffer.wrap(data))
            return Pixels(bitmap.width, bitmap.height, data)
        }
    }
}

/** One premultiplied channel [v] moved away from [grey] by [saturation], within its pixel's [alpha]. */
private fun saturated(grey: Float, saturation: Float, v: Float, alpha: Int): Int =
    (grey + saturation * v).roundToInt().coerceIn(0, alpha)

/** [pixel] with every channel at [share] of itself, in fixed point: premultiplied colour fades as one. */
private fun faded(pixel: Int, share: Int): Int {
    var out = 0
    var shift = 0
    while (shift <= ALPHA_SHIFT) {
        val channel = (pixel ushr shift) and BYTE
        out = out or (((channel * share + FIXED_HALF) ushr FIXED_BITS) shl shift)
        shift += GREEN_SHIFT
    }
    return out
}
