package codes.afk.velvet.feature.library

import androidx.compose.runtime.Stable
import codes.afk.velvet.core.data.CardMenuControls
import codes.afk.velvet.core.ui.ContinueCardModel

/**
 * Everything the user can do in the Library, as the screens call it. The route implements it with the ViewModel and the
 * app's navigation; a test implements it by recording.
 */
@Stable
internal interface LibraryActions : CardMenuControls {
    fun onSelectList(list: LibraryList)

    /** Goes to the next filter (all, movies, series). */
    fun onNextFilter()

    /** Shows only [filter]'s titles (the phone's All, Movies and Series). */
    fun onSelectFilter(filter: LibraryFilter)

    /** Resumes what a continue-watching card is about. */
    fun onResume(card: ContinueCardModel)

    /** Goes to the next order (added, A to Z, watched). */
    fun onNextSort()

    /** Opens a poster: the video the viewer was in for Continue, the title's page for the others. */
    fun onOpen(poster: LibraryPoster)

    /** Takes a watchlist poster off the list. */
    fun onRemoveFromWatchlist(poster: LibraryPoster)
}
