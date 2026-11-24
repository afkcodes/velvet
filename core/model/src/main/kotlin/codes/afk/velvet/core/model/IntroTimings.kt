package codes.afk.velvet.core.model

/** A part of an episode, from [startMs]; [endMs] is null when it runs to the end of the video. */
public data class SkipSpan(val startMs: Long, val endMs: Long?)

/**
 * The parts of an episode a timing database says can be skipped (ADR 0018). A part is null when nobody has timed it; an
 * episode nobody has timed is [None].
 */
public data class IntroTimings(val intro: SkipSpan? = null, val recap: SkipSpan? = null) {
    val isEmpty: Boolean
        get() = intro == null && recap == null

    public companion object {
        public val None: IntroTimings = IntroTimings()
    }
}
