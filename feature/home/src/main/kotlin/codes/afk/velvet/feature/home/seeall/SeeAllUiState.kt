package codes.afk.velvet.feature.home.seeall

import androidx.compose.runtime.Immutable
import codes.afk.velvet.core.model.CardMenu
import codes.afk.velvet.core.model.MetaPreview
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** What the grid of a catalog shows. */
@Immutable
internal sealed interface SeeAllContent {
    /** The first page is on its way: the screen draws placeholders. */
    data object Loading : SeeAllContent

    /** The add-on is gone (removed or switched off), or no longer has this catalog. */
    data object Gone : SeeAllContent

    /** The first page did not come: the add-on did not answer. The screen offers Retry. */
    data object Failed : SeeAllContent

    /** The catalog (with this genre) has no titles. */
    data object Empty : SeeAllContent

    /**
     * Titles so far, in the add-on's order. [canLoadMore] is true while the add-on may have more; [isLoadingMore] while
     * the next page is on its way; [moreFailed] when it did not come (the screen keeps what it has and offers Retry).
     */
    data class Loaded(
        val titles: ImmutableList<MetaPreview>,
        val canLoadMore: Boolean,
        val isLoadingMore: Boolean = false,
        val moreFailed: Boolean = false,
    ) : SeeAllContent
}

/**
 * The see-all screen. [heading] and [source] ("Popular Movies", "Cinemeta") are known once the catalog is. [genres] are
 * the add-on's genres for this catalog, empty when it has none; [genre] is the one chosen, or null for all of it ([All]
 * is not offered when [genreRequired]: the add-on will not list the catalog without a genre).
 */
@Immutable
internal data class SeeAllUiState(
    val heading: String = "",
    val source: String = "",
    val genres: ImmutableList<String> = persistentListOf(),
    val genre: String? = null,
    val genreRequired: Boolean = false,
    val content: SeeAllContent = SeeAllContent.Loading,
    /** The long-press menu of a card (a long OK on TV), or null while none is open. */
    val menu: CardMenu? = null,
)
