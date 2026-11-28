package codes.afk.velvet.core.playback

import codes.afk.velvet.core.model.StartLead

/**
 * How a start went, from the viewer's tap (or the next episode's turn) to the first frame, in its steps, each the time
 * since the step before: what the start took before the player was asked to prepare ([lead]: the release chosen, the
 * player opened, prepare called), then the first byte of the media ([answeredMs], and how it came, [answer]), the
 * tracks known ([tracksMs]) and the first frame ([frameMs]). [totalMs] is all of it. A step nobody saw is null.
 */
public data class StartTimeline(
    val totalMs: Long,
    val lead: StartLead?,
    val answeredMs: Long?,
    val answer: LinkAnswer?,
    val tracksMs: Long?,
    val frameMs: Long,
)

/** Where a start's first byte came from. */
public sealed interface LinkAnswer {
    /** From the storage buffer: the start was got ready ahead, or played before. */
    public data object FromStorage : LinkAnswer

    /** From the link, whose response's headers came [headersMs] after it was asked, by [route]. */
    public data class FromLink(val headersMs: Long, val route: LinkRoute) : LinkAnswer
}

/** How an open of a link reached what it serves. */
public enum class LinkRoute {
    /** The link answered itself. */
    Direct,

    /**
     * The link redirected (an add-on's resolver asking the debrid service for a download link), and it was followed.
     */
    Redirected,

    /** Straight to where the link last led: its redirect was remembered. */
    Remembered,
}
