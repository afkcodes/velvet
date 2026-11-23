package codes.afk.velvet.core.designsystem.component

import codes.afk.velvet.core.designsystem.frost.RoomBake
import kotlin.math.max
import kotlin.math.roundToInt

private const val PASSES = 3
private const val BYTE = 0xFF
private const val CHANNEL_BITS = 8
private const val THIRD_SHIFT = 16
private const val FOURTH_SHIFT = 24

/** Fixed point for a window's reciprocal: an average is a multiply and a shift. */
private const val FIXED_BITS = 16
private const val FIXED_HALF = 1 shl (FIXED_BITS - 1)

/**
 * These pixels blurred, in place, by a Gaussian of [sigma] pixels, as the platform's `RenderEffect` blurs a layer with
 * its edges clamped: past an edge is the edge, so the picture does not darken there. Three box blurs on premultiplied
 * colour, as the room's bake makes its Gaussian ([RoomBake.boxesFor]), each channel a byte of the same int, so a pass
 * is one sweep of adds. Its cost is its size: blur a picture made small for the blur, as the platform does.
 */
internal fun Pixels.blur(sigma: Float) {
    val line = IntArray(max(width, height))
    RoomBake.boxesFor(sigma, PASSES).forEach { radius ->
        if (radius > 0) {
            for (y in 0 until height) slide(data, line, y * width, 1, width, radius)
            for (x in 0 until width) slide(data, line, x, width, height, radius)
        }
    }
}

/**
 * One line of [count] pixels [step] apart from [start] in [data], averaged over a window of [radius] either side, in
 * place, through [line]. Four sums run side by side, one a channel.
 */
private fun slide(data: IntArray, line: IntArray, start: Int, step: Int, count: Int, radius: Int) {
    for (i in 0 until count) line[i] = data[start + i * step]
    val last = count - 1
    val share = ((1 shl FIXED_BITS) / (2 * radius + 1).toFloat()).roundToInt()
    val sums = Sums()
    for (i in -radius..radius) sums.add(line[i.coerceIn(0, last)])
    for (i in 0 until count) {
        data[start + i * step] = sums.average(share)
        sums.add(line[if (i + radius + 1 < count) i + radius + 1 else last])
        sums.take(line[if (i - radius > 0) i - radius else 0])
    }
}

/** A window's four channel sums. */
private class Sums {
    private var a = 0
    private var b = 0
    private var c = 0
    private var d = 0

    fun add(pixel: Int) {
        a += pixel and BYTE
        b += (pixel ushr CHANNEL_BITS) and BYTE
        c += (pixel ushr THIRD_SHIFT) and BYTE
        d += (pixel ushr FOURTH_SHIFT) and BYTE
    }

    fun take(pixel: Int) {
        a -= pixel and BYTE
        b -= (pixel ushr CHANNEL_BITS) and BYTE
        c -= (pixel ushr THIRD_SHIFT) and BYTE
        d -= (pixel ushr FOURTH_SHIFT) and BYTE
    }

    /** The window's average, with [share] the reciprocal of its width in fixed point. */
    fun average(share: Int): Int =
        mean(a, share) or
            (mean(b, share) shl CHANNEL_BITS) or
            (mean(c, share) shl THIRD_SHIFT) or
            (mean(d, share) shl FOURTH_SHIFT)

    private fun mean(sum: Int, share: Int): Int = ((sum * share + FIXED_HALF) ushr FIXED_BITS).coerceAtMost(BYTE)
}
