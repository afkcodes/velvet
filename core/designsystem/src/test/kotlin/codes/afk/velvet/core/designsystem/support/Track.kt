package codes.afk.velvet.core.designsystem.support

import kotlin.math.abs
import kotlin.math.sign

/**
 * What one thing did on screen, frame by frame: [xs] are its positions, one every [frameMillis] after the key press.
 */
class Track(private val xs: List<Float>, private val frameMillis: Int = FRAME_MILLIS) {
    val start: Float = xs.first()
    val end: Float = xs.last()

    /**
     * How many times it changed direction. Moves smaller than [tolerance] pixels are rounding, not motion: layout
     * positions are whole pixels.
     */
    fun reversals(tolerance: Float = ROUNDING_PX): Int {
        var last = 0f
        var count = 0
        for (i in 1 until xs.size) {
            val step = xs[i] - xs[i - 1]
            if (abs(step) <= tolerance) continue
            if (last != 0f && sign(step) != last) count++
            last = sign(step)
        }
        return count
    }

    /** How far past where it ended up it went, in the direction it was travelling (0 when it never went past). */
    fun overshoot(): Float {
        val direction = sign(end - start)
        return xs.maxOf { (it - end) * direction }.coerceAtLeast(0f)
    }

    /** When it stopped: the time of the last frame where it was still more than [tolerance] pixels from its end. */
    fun settledAtMillis(tolerance: Float = ROUNDING_PX): Int =
        (xs.indexOfLast { abs(it - end) > tolerance } + 1) * frameMillis

    /** The largest single-frame move after [afterMillis]: late movement is the jump this must never show. */
    fun largestStepAfter(afterMillis: Int): Float =
        (1 until xs.size).filter { it * frameMillis > afterMillis }.maxOfOrNull { abs(xs[it] - xs[it - 1]) } ?: 0f

    companion object {
        const val FRAME_MILLIS = 16
        const val ROUNDING_PX = 1.5f
    }
}
