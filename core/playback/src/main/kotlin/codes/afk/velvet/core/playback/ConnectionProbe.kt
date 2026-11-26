package codes.afk.velvet.core.playback

/**
 * Finds how many connections at once fetch a host's media fastest (parallel downloading): it tries each of [TRIALS] in
 * turn for [trialMs] of downloading, measuring the bytes that arrive over all of them, and then [chooses][choose] the
 * fewest within a tenth of the fastest. A trial counts only the time its connections are all busy: time with fewer
 * pieces in flight (the window's end, a piece just done or given up, the player buffering) says nothing of what more
 * connections carry.
 *
 * It is told of every change ([update]): the bytes received in all, and the pieces in flight. Not thread-safe.
 */
internal class ConnectionProbe(private val trialMs: Long = TRIAL_MS) {
    // Bytes a second each trial so far measured, in the order of TRIALS.
    private val rates = mutableListOf<Long>()
    private var lastMs: Long? = null
    private var lastBytes = 0L
    private var lastBusy = 0
    private var trialSpentMs = 0L
    private var trialBytes = 0L

    /** The connections chosen once every trial has run; null until then. */
    var chosen: Int? = null
        private set

    /** The connections to run now: the trial's while the trials run, then the ones chosen. */
    val connections: Int
        get() = chosen ?: TRIALS[rates.size]

    /**
     * Notes that at [nowMs] (a monotonic clock) [bytes] had arrived in all (a count that only grows) and [busy] pieces
     * are in flight from now on. The time since the last update counts toward the trial when as many pieces as it runs
     * were in flight through it.
     */
    fun update(nowMs: Long, bytes: Long, busy: Int) {
        if (chosen != null) return
        val sinceMs = lastMs
        if (sinceMs != null && lastBusy == connections) {
            trialSpentMs += nowMs - sinceMs
            trialBytes += bytes - lastBytes
        }
        lastMs = nowMs
        lastBytes = bytes
        lastBusy = busy
        if (trialSpentMs >= trialMs) endTrial()
    }

    private fun endTrial() {
        rates += trialBytes * MS_PER_SECOND / trialSpentMs
        trialSpentMs = 0
        trialBytes = 0
        if (rates.size == TRIALS.size) chosen = choose(TRIALS.zip(rates).toMap())
    }

    companion object {
        /** The connections tried, in turn: more only once fewer have been measured. */
        val TRIALS: List<Int> = listOf(1, 2, 4)

        /** How long each trial downloads: the three fit in the first minute of reading ahead. */
        const val TRIAL_MS: Long = 15_000L

        private const val MS_PER_SECOND = 1_000L

        // Within a tenth of the fastest is as fast: more connections only where they truly help.
        private const val NEAR_TENTHS = 9L
        private const val TENTHS = 10L

        /**
         * The fewest connections whose speed is within a tenth of the fastest, from what each measured ([rates]: bytes
         * a second by connections); ties go to fewer.
         */
        fun choose(rates: Map<Int, Long>): Int {
            val fastest = rates.values.max()
            return rates.filterValues { it * TENTHS >= fastest * NEAR_TENTHS }.keys.min()
        }
    }
}
