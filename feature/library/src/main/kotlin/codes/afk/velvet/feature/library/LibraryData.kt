package codes.afk.velvet.feature.library

import codes.afk.velvet.core.model.WatchProgress
import codes.afk.velvet.core.model.WatchlistItem

/** What the three lists hold, as the data layer gave it. */
internal data class LibraryData(
    val watchlist: List<WatchlistItem>,
    val continueWatching: List<WatchProgress>,
    val watched: List<WatchProgress>,
    /** Titles (see [titleKey]) that have a released episode after the one last watched. */
    val withNewEpisode: Set<String>,
)
