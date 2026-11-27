package codes.afk.velvet.core.model

import java.time.Instant
import kotlin.time.Duration

/** The title a [WatchProgress] belongs to, kept so "continue watching" can show a card without asking an add-on. */
public data class WatchedTitle(val id: String, val type: ContentType, val name: String, val poster: String?)

/**
 * Where the user stopped in one video: a movie, or one episode ([videoId] is what the stream request used, such as
 * `tt0903747:1:1`). [duration] is zero when the player did not know it.
 */
public data class WatchProgress(
    val videoId: String,
    val title: WatchedTitle,
    val position: Duration,
    val duration: Duration,
    val updatedAt: Instant,
)

/** A video counts as watched from this share of its duration, everywhere: the store, the player and the screens. */
private const val WATCHED_PERCENT = 90
private const val PERCENT = 100

/** Watched to the end: from 90 % of a known duration. A video whose duration is unknown is never watched. */
public val WatchProgress.isWatched: Boolean
    get() =
        duration.isPositive() &&
            position.inWholeMilliseconds * PERCENT >= duration.inWholeMilliseconds * WATCHED_PERCENT

/** Started and not yet watched to the end. */
public val WatchProgress.isInProgress: Boolean
    get() = position.isPositive() && !isWatched

/** Less than this far in is nothing worth resuming: the video starts from the beginning. */
private const val MIN_RESUME_MS = 10_000L

/**
 * Where a player resumes this video: where the viewer stopped, unless that is too little to be worth resuming or the
 * video is watched; null then, and it starts from the beginning. The player and the title page's warm-up start from it
 * alike.
 */
public val WatchProgress.resumeAtMs: Long?
    get() = position.inWholeMilliseconds.takeIf { it >= MIN_RESUME_MS && !isWatched }
