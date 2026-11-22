package codes.afk.velvet.feature.library.ui

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import codes.afk.velvet.core.designsystem.component.StillProgress
import codes.afk.velvet.core.designsystem.component.WatchedTick
import codes.afk.velvet.core.ui.PosterTag
import codes.afk.velvet.feature.library.LibraryContent
import codes.afk.velvet.feature.library.LibraryFilter
import codes.afk.velvet.feature.library.LibraryList
import codes.afk.velvet.feature.library.LibrarySort
import codes.afk.velvet.feature.library.PosterTags
import codes.afk.velvet.feature.library.R

@Composable
internal fun LibraryList.label(): String =
    stringResource(
        when (this) {
            LibraryList.Watchlist -> R.string.library_watchlist
            LibraryList.Continue -> R.string.library_continue
            LibraryList.Watched -> R.string.library_watched
        }
    )

@Composable
internal fun LibraryFilter.label(): String =
    stringResource(
        when (this) {
            LibraryFilter.All -> R.string.library_filter_all
            LibraryFilter.Movies -> R.string.library_filter_movies
            LibraryFilter.Series -> R.string.library_filter_series
        }
    )

/** "Recently added" on the watchlist, "Recently watched" on the others; by title is the same everywhere. */
@Composable
internal fun LibrarySort.label(list: LibraryList): String =
    stringResource(
        when {
            this == LibrarySort.Title -> R.string.library_sort_title
            list == LibraryList.Watchlist -> R.string.library_sort_added
            else -> R.string.library_sort_watched
        }
    )

/** What a poster says besides its picture: the tag, how far the viewer got, the watched tick. */
@Composable
internal fun BoxScope.PosterTagsOverlay(tags: PosterTags) {
    if (tags.newEpisode) PosterTag(stringResource(R.string.library_new_episode))
    tags.progress?.let { StillProgress(it) }
    if (tags.watched) WatchedTick()
}

@Composable
internal fun LibraryContent.Empty.title(): String =
    stringResource(
        when {
            filtered -> R.string.library_empty_filtered_title
            list == LibraryList.Watchlist -> R.string.library_empty_watchlist_title
            list == LibraryList.Continue -> R.string.library_empty_continue_title
            else -> R.string.library_empty_watched_title
        }
    )

@Composable
internal fun LibraryContent.Empty.body(): String =
    stringResource(
        when {
            filtered -> R.string.library_empty_filtered_body
            list == LibraryList.Watchlist -> R.string.library_empty_watchlist_body
            list == LibraryList.Continue -> R.string.library_empty_continue_body
            else -> R.string.library_empty_watched_body
        }
    )
