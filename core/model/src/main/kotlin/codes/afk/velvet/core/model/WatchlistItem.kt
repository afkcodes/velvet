package codes.afk.velvet.core.model

import java.time.Instant

/**
 * A title the user put on their watchlist: what a poster card needs, and when it was added. No link is kept, so nothing
 * here is secret.
 */
public data class WatchlistItem(
    val type: ContentType,
    val id: String,
    val name: String,
    val poster: String?,
    val addedAt: Instant,
)
