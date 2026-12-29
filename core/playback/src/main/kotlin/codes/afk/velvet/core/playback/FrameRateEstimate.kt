package codes.afk.velvet.core.playback

import kotlin.math.abs

/**
 * A video's frame rate told from its first samples' presentation times, given in decode order: one of the nominal rates
 * [DisplayModeChooser] knows, or none. A wrong rate would match the display wrongly, which is worse than not matching
 * it, so it is told only when the times leave no doubt.
 *
 * The times are sorted, and the [REORDER_FRAMES] latest left out: a B-frame shown before them may not have come yet. A
 * rate fits when every gap between the times left and their whole span are within [TOLERANCE_US] of that rate's, which
 * allows for Matroska's times being kept to the millisecond. The rate is told once exactly one rate fits at least
 * [MIN_SPAN_US] of frames: at two seconds 23.976 and 24 differ by 2 ms, so a few frames more tell them apart (the same
 * holds for 29.97 and 30, and 59.94 and 60). When [MAX_SPAN_US] of frames or [MAX_FRAMES] of them fit no one rate (a
 * variable rate, a missing frame, a rate such as 48 or 120, times coarser than a millisecond), it is decided that none
 * can be told.
 */
internal class FrameRateEstimate {
    private val times = LongArray(MAX_FRAMES)
    private var count = 0

    /** The rate told, once there is one. */
    var rate: Float? = null
        private set

    /** Whether it is finished: with a [rate], or with none to be told. */
    var decided: Boolean = false
        private set

    /** Takes the next sample's presentation time, in decode order. */
    fun add(timeUs: Long) {
        if (decided) return
        insert(timeUs)
        val last = count - 1 - REORDER_FRAMES
        if (last < 1) return
        val span = times[last] - times[0]
        if (span >= MIN_SPAN_US) rate = DisplayModeChooser.nominalRates.singleOrNull { fits(it, last) }
        decided = rate != null || span > MAX_SPAN_US || count == MAX_FRAMES
    }

    /** Decides there is no rate to be told, as at the end of the file. */
    fun giveUp() {
        decided = true
    }

    /** Forgets the times taken, as a seek makes them another part of the film; a decision stays. */
    fun restart() {
        count = 0
    }

    private fun insert(timeUs: Long) {
        var at = count
        while (at > 0 && times[at - 1] > timeUs) {
            times[at] = times[at - 1]
            at--
        }
        times[at] = timeUs
        count++
    }

    /** Whether the times up to [last] are frames at [rate]. */
    private fun fits(rate: Float, last: Int): Boolean {
        val period = US_PER_SECOND / rate
        if (abs(times[last] - times[0] - last * period) > TOLERANCE_US) return false
        return (1..last).all { abs(times[it] - times[it - 1] - period) <= TOLERANCE_US }
    }

    companion object {
        /** The latest times left out, for the B-frames that may still come before them; more than encoders reorder. */
        const val REORDER_FRAMES = 8

        /** At most this many frames are taken: more than three seconds at 120 fps. */
        const val MAX_FRAMES = 400

        private const val MIN_SPAN_US = 2_000_000L
        private const val MAX_SPAN_US = 3_000_000L

        // The most two times kept to the millisecond can be off by between them, and a microsecond for Media3's.
        private const val TOLERANCE_US = 1_001.0
        private const val US_PER_SECOND = 1_000_000.0
    }
}
