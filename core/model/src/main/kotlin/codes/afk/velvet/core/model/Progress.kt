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
