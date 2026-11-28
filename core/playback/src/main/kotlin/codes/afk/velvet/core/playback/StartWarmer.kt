package codes.afk.velvet.core.playback

import codes.afk.velvet.core.model.PlaybackRequest

/**
 * Gets a release's start ready before the player opens it, so the player reads it from the storage buffer instead of
 * waiting on the network: its link is opened (and where it led remembered), and what the player's start reads of the
 * file is stored under the release's key, the header, the index wherever the container keeps it, and the first seconds
 * of media from where the start begins. One for the process, like the storage buffer, and one warm-up at a time: a new
 * one replaces the one under way.
 *
 * Whether a release may be warmed at all is the caller's to know: opening a link a debrid service must download first
 * makes it start fetching, so only a release known ready, or from an add-on that plays without such a service, is ever
 * handed here.
 */
public interface StartWarmer {
    /**
     * Whether the storage buffer keeps [request]'s media (a file; never HLS, DASH or ClearKey), so it can be warmed.
     */
    public fun keeps(request: PlaybackRequest): Boolean

    /**
     * Fetches into the storage buffer what the player's start of [request] reads, from its start position, as deep as
     * [depth] says, off the main thread and within the buffer's budget, never writing over what a player or its
     * read-ahead holds. Without [besidePlayer] it waits while a player is open and stops when one opens (the title
     * page's warm-up); with it, it runs beside the one playing (the next episode's). Suspends until done; cancelling
     * the caller stops it, and what it stored stays. Main-safe.
     */
    public suspend fun warm(request: PlaybackRequest, depth: WarmDepth, besidePlayer: Boolean = false): Warmed
}

/** How much of a start a warm-up fetches. */
public enum class WarmDepth {
    /** The link, the file's header and its index: on a network that costs by the byte. */
    Index,

    /** Those and about the first [StartDryRun.MEDIA_US] of media from where the start begins. */
    Start,
}

/** How a warm-up ended. */
public enum class Warmed {
    /** What the start reads is in the storage buffer. */
    Ready,

    /** The link was refused: an HTTP 4xx that won't come back (not 408 or 429). The release is dead. */
    Refused,

    /** The link answered nothing within [StorageWarmer.SILENT_MS]. The release is dead for now. */
    Silent,

    /** Nothing was fetched: the buffer doesn't keep this media, or couldn't be opened. */
    Skipped,

    /** It stopped before it was done: another warm-up took its place, or a player opened. What came stays. */
    Stopped,

    /** The network or the storage failed otherwise; that says nothing of the release. */
    Failed,
}
