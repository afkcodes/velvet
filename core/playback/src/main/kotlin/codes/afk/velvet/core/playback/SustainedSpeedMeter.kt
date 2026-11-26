package codes.afk.velvet.core.playback

/**
 * Measures the download speed the connection sustains, from what the player downloads while it loads: the bytes over
 * the time spent loading, one sample for every [windowMs] of loading. Time the player is not loading (its buffer is
 * full) is never counted: the connection is idle then, not slow. Each video's first [settleMs] are left out: the
 * connection's opening and its first burst say little about what it sustains.
 *
 * It is told what the player says at every change of loading and on a regular tick ([update]); not thread-safe.
 */
internal class SustainedSpeedMeter(private val windowMs: Long = WINDOW_MS, private val settleMs: Long = SETTLE_MS) {
    private var session: Long? = null
    private var lastMs = 0L
    private var lastBytes = 0L
    private var wasLoading = false
    private var loadingMs = 0L
    private var loadedBytes = 0L

    /**
     * Notes that at [nowMs] the player had downloaded [bytes] in all and is [loading] or not, playing the video
     * prepared at [sessionStartMs] (both on the player's clock). The time since the last update counts when the player
     * was loading through it and it began after the video's first [settleMs]. Returns a sample, in bits per second,
     * each time a window fills; null otherwise.
     */
    fun update(sessionStartMs: Long, nowMs: Long, bytes: Long, loading: Boolean): Long? {
        // Another video, or counts that went back (a new player), start the measurement again from here.
        if (sessionStartMs != session || bytes < lastBytes || nowMs < lastMs) {
            session = sessionStartMs
            loadingMs = 0
            loadedBytes = 0
        } else if (wasLoading && lastMs >= sessionStartMs + settleMs) {
            loadingMs += nowMs - lastMs
            loadedBytes += bytes - lastBytes
        }
        lastMs = nowMs
        lastBytes = bytes
        wasLoading = loading
        if (loadingMs < windowMs) return null
        val sample = loadedBytes * BITS_PER_BYTE * MS_PER_SECOND / loadingMs
        loadingMs = 0
        loadedBytes = 0
        return sample
    }

    private companion object {
        const val WINDOW_MS = 10_000L
        const val SETTLE_MS = 3_000L
        const val BITS_PER_BYTE = 8L
        const val MS_PER_SECOND = 1_000L
    }
}
