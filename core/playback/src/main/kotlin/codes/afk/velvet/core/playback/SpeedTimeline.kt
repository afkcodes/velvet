package codes.afk.velvet.core.playback

/**
 * Where in the film the sound playing now is, when the sink underneath plays the sound at its own pace and Velvet
 * changes the speed before it ([ShapingSink]): the inner sink's clock (what has played, at one second a second) maps to
 * the film's in runs, one for each stretch of sound played at one speed and from one place in the film.
 *
 * A run starts where the film's next frame goes in and the inner sink's next frame comes out; the stage counts what
 * goes into the speed change ([entered], the film's frames) and what comes out of it ([left], the inner sink's). A run
 * ends when the speed change has been drained (a new speed, a jump in the film, a new format), so a closed run maps its
 * whole length exactly; within the run still open the speed change says how far it has got ([open]). At normal speed,
 * frames out are frames in, and the inner sink's clock is the film's from where the run starts.
 *
 * Pure: the stage keeps one and feeds it.
 */
internal class SpeedTimeline {
    private class Run(val innerStartUs: Long, val mediaStartUs: Long, val sampleRate: Int) {
        var framesIn = 0L
        var framesOut = 0L
        var closed = false

        val innerEndUs: Long
            get() = innerStartUs + durationUs(framesOut, sampleRate)

        val mediaEndUs: Long
            get() = mediaStartUs + durationUs(framesIn, sampleRate)
    }

    private val runs = ArrayDeque<Run>()

    /** Whether nothing has started since the last [reset]: the next run starts the inner sink's clock afresh. */
    val isEmpty: Boolean
        get() = runs.isEmpty()

    /** The inner sink's time for the next frame to leave the stage. */
    val nextInnerUs: Long
        get() = runs.last().innerEndUs

    /** The film's time for the next frame to go into the speed change. */
    val nextMediaUs: Long
        get() = runs.last().mediaEndUs

    /** A new run, from the film's [mediaUs] and the inner sink's [innerUs]; the one before ends there. */
    fun start(innerUs: Long, mediaUs: Long, sampleRate: Int) {
        runs.lastOrNull()?.closed = true
        runs.addLast(Run(innerUs, mediaUs, sampleRate))
    }

    /** A new run where the last one ends, in both clocks: a new speed. */
    fun startWhereEnded(sampleRate: Int) = start(nextInnerUs, nextMediaUs, sampleRate)

    /** The run open now has all its frames out: it maps by its own counts from here on. */
    fun close() {
        runs.lastOrNull()?.closed = true
    }

    /** [frames] of the film went into the speed change. */
    fun entered(frames: Int) {
        runs.last().framesIn += frames
    }

    /** [frames] came out of it, for the inner sink. */
    fun left(frames: Int) {
        runs.last().framesOut += frames
    }

    /** Everything is gone: a flush. */
    fun reset() = runs.clear()

    /**
     * The film's time for the inner sink's [innerUs]. [open] maps a duration of the inner sink's clock into the open
     * run to the film's (the speed change's own measure). Runs the inner sink has played past are forgotten, as its
     * clock only goes forward until the next [reset].
     */
    fun mediaUsAt(innerUs: Long, open: (Long) -> Long): Long {
        while (runs.size > 1 && innerUs >= runs[1].innerStartUs) runs.removeFirst()
        val run = runs.first()
        val elapsedUs = (innerUs - run.innerStartUs).coerceAtLeast(0)
        return when {
            !run.closed -> run.mediaStartUs + open(elapsedUs)
            run.framesOut == 0L -> run.mediaStartUs
            else -> run.mediaStartUs + scaled(elapsedUs, run.framesIn, run.framesOut)
        }
    }

    private companion object {
        const val US_PER_SECOND = 1_000_000L

        fun durationUs(frames: Long, sampleRate: Int): Long = frames * US_PER_SECOND / sampleRate

        fun scaled(value: Long, numerator: Long, denominator: Long): Long =
            (value.toDouble() * numerator / denominator).toLong()
    }
}
