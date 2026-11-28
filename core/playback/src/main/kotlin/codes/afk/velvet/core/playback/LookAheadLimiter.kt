package codes.afk.velvet.core.playback

/**
 * A peak limiter that looks [lookahead] frames ahead, so it brings the gain down smoothly before a peak arrives and
 * never lets one through. It is told the gain each frame needs as the frame comes in ([next]); the caller holds the
 * frame back [lookahead] frames and applies the gain [next] returns to the frame leaving.
 *
 * How it can promise that: the gain held is the smallest any frame needs over the next [lookahead] frames (a running
 * minimum), recovering slowly after a peak ([releaseSeconds]); the gain given out is the average of the last
 * [lookahead] of those, so it falls in a straight line over the look-ahead. Each value in that average was held while
 * the frame leaving was within its look-ahead, so none is above what that frame needs, and neither is their average.
 */
internal class LookAheadLimiter(val lookahead: Int, sampleRate: Int, releaseSeconds: Double = RELEASE_S) {
    private val window = lookahead + 1
    private val release = smoothing(releaseSeconds, sampleRate).toDouble()

    // The running minimum: a queue of gains rising from its head, each with the frame it came with.
    private val queuedGains = FloatArray(window) { 1f }
    private val queuedFrames = LongArray(window)
    private var head = 0
    private var queued = 0
    private var frame = 0L

    // In double: near 1 each step of the release is smaller than a float can tell from 1 (under 3e-8 once it is within
    // 1e-4), so in float it would stall short of SETTLED and never let go.
    private var held = 1.0

    // The average: the last `lookahead` held gains, their sum, and how many are below 1.
    private val recent = FloatArray(lookahead) { 1f }
    private var position = 0
    private var sum = lookahead.toDouble()
    private var below = 0

    /** Nothing is being limited, nor about to be: every gain held and averaged is 1. */
    val isIdle: Boolean
        get() = below == 0 && held == 1.0 && queuedGains[head] == 1f

    /** Takes the gain the frame coming in needs ([required], at most 1) and gives the gain for the frame leaving. */
    fun next(required: Float): Float {
        val least = runningMinimum(required).toDouble()
        held = minOf(least, release * held + (1 - release) * least)
        // Recovered all but a hair (-80 dB) is recovered: the gain then is exactly 1, and the sound untouched.
        if (least == 1.0 && held > SETTLED) held = 1.0
        average(held.toFloat())
        return if (below == 0) 1f else (sum / lookahead).toFloat()
    }

    private fun runningMinimum(required: Float): Float {
        while (queued > 0 && queuedGains[(head + queued - 1) % window] >= required) queued--
        val tail = (head + queued) % window
        queuedGains[tail] = required
        queuedFrames[tail] = frame
        queued++
        while (queuedFrames[head] <= frame - window) {
            head = (head + 1) % window
            queued--
        }
        frame++
        return queuedGains[head]
    }

    private fun average(gain: Float) {
        val leaving = recent[position]
        if (leaving < 1f) below--
        if (gain < 1f) below++
        recent[position] = gain
        position = (position + 1) % lookahead
        // With nothing below 1 the sum is exact again, so rounding never adds up over a long film.
        sum = if (below == 0) lookahead.toDouble() else sum - leaving + gain
    }

    internal companion object {
        const val RELEASE_S = .08
        private const val SETTLED = .9999
    }
}
