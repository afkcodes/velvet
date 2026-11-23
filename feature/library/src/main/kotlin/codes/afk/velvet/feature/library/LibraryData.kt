package codes.afk.velvet.feature.library

import codes.afk.velvet.core.model.WatchProgress
import codes.afk.velvet.core.model.WatchlistItem
import java.time.Instant

/** What the three lists hold, as the data layer gave it. */
internal data class LibraryData(
    val watchlist: List<WatchlistItem>,
    val continueWatching: List<WatchProgress>,
    val watched: List<WatchProgress>,
    /** Titles (see [titleKey]) that have a released episode after the one last watched. */
    val withNewEpisode: Set<String>,
) {
    /** When each title (see [titleKey]) was last watched, from the Continue and Watched lists. */
    val lastWatched: Map<String, Instant> =
        (continueWatching + watched)
            .groupBy { titleKey(it.title.type, it.title.id) }
            .mapValues { (_, all) -> all.maxOf { it.updatedAt } }
}
