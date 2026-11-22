package codes.afk.velvet.core.data

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.WatchedTitle
import codes.afk.velvet.core.model.WatchlistItem
import kotlinx.coroutines.flow.Flow

/**
 * The titles the user wants to watch later. It is the hook Home's hero and Detail call to add or remove a title, and
 * the Library screen's first list. It keeps a card's worth of data (name, poster), never a link.
 */
public interface WatchlistRepository {
    /** The watchlist, most recently added first. */
    public val items: Flow<List<WatchlistItem>>

    /** Whether title [id] is on the watchlist, following changes. */
    public fun isOnWatchlist(type: ContentType, id: String): Flow<Boolean>

    /** Adds [title], stamped with the current time; adding one that is on the list moves it to the front. */
    public suspend fun add(title: WatchedTitle): Outcome<Unit>

    /** Removes title [id]; removing one that isn't on the list succeeds. */
    public suspend fun remove(type: ContentType, id: String): Outcome<Unit>
}
