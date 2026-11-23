package codes.afk.velvet.feature.library

import androidx.compose.runtime.Immutable
import codes.afk.velvet.core.model.CardMenu
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.ui.ContinueCardModel
import java.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** The three lists of the Library, as the pills name them. */
internal enum class LibraryList {
    Watchlist,
    Continue,
    Watched,
}

/** Which titles a list shows: all of them, or only movies or only series. */
internal enum class LibraryFilter(val type: ContentType?) {
    All(null),
    Movies(ContentType.Movie),
    Series(ContentType.Series),
}

/** How a list is ordered: by when a title was added, by title (A to Z), or by when it was last watched. */
internal enum class LibrarySort {
    Added,
    Title,
    Watched,
}

/**
 * The orders [list] can be in. A title is on the Continue and Watched lists because it was watched, so "recently added"
 * would be the same order there as "recently watched" and is not offered.
 */
internal fun LibraryList.sorts(): List<LibrarySort> =
    when (this) {
        LibraryList.Watchlist -> listOf(LibrarySort.Added, LibrarySort.Title, LibrarySort.Watched)
        LibraryList.Continue,
        LibraryList.Watched -> listOf(LibrarySort.Watched, LibrarySort.Title)
    }

/**
 * What a poster says besides its picture. [progress] is how far the viewer got (0 to 1), set only on the Continue list;
 * [watched] puts the tick on the Watched list; [newEpisode] is set only when an episode that is out comes after the
 * last one watched.
 */
@Immutable
internal data class PosterTags(
    val newEpisode: Boolean = false,
    val progress: Float? = null,
    val watched: Boolean = false,
)

/**
 * One poster of the grid. [key] is stable (type and id, plus the list), so focus and scroll survive changes. [videoId]
 * is the movie or episode to resume; it is set on the Continue list.
 */
@Immutable
internal data class LibraryPoster(
    val key: String,
    val type: ContentType,
    val id: String,
    val name: String,
    val poster: String?,
    val tags: PosterTags,
    val videoId: String? = null,
    /** When the viewer last watched any of the title; null when they never have. */
    val watchedAt: Instant? = null,
    /** The backdrop and the logo its card shows, from the title's detail; null until known (the poster stands in). */
    val background: String? = null,
    val logo: String? = null,
)

/** How many titles each list holds, whatever the filter. */
@Immutable
internal data class LibraryCounts(val watchlist: Int = 0, val continueWatching: Int = 0, val watched: Int = 0)

@Immutable
internal sealed interface LibraryContent {
    /** The lists have not been read yet. */
    data object Loading : LibraryContent

    /** [list] has nothing to show; [filtered] is true when the filter hides titles that the list does hold. */
    data class Empty(val list: LibraryList, val filtered: Boolean) : LibraryContent

    data class Loaded(val posters: ImmutableList<LibraryPoster>) : LibraryContent
}

@Immutable
internal data class LibraryUiState(
    val list: LibraryList = LibraryList.Watchlist,
    val filter: LibraryFilter = LibraryFilter.All,
    val sort: LibrarySort = LibrarySort.Added,
    val counts: LibraryCounts = LibraryCounts(),
    val content: LibraryContent = LibraryContent.Loading,
    /**
     * What the viewer is in the middle of, newest first and kept to the [filter], as the phone's Continue Watching row
     * shows it above My List: each card's still once the title's detail has arrived, its poster before.
     */
    val continueWatching: ImmutableList<ContinueCardModel> = persistentListOf(),
    /** The long-press menu of a card (a long OK on TV), or null while none is open. */
    val menu: CardMenu? = null,
)

/** How many titles [list] holds. */
internal fun LibraryCounts.of(list: LibraryList): Int =
    when (list) {
        LibraryList.Watchlist -> watchlist
        LibraryList.Continue -> continueWatching
        LibraryList.Watched -> watched
    }
