package codes.afk.velvet.feature.search

import androidx.compose.runtime.Immutable
import codes.afk.velvet.core.model.CardMenu
import codes.afk.velvet.core.model.CatalogKey
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaPreview
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** What an add-on said about the search, as one line under the results. */
internal enum class AddonLineStatus {
    /** Still working on it. */
    Searching,

    /** Answered, with [AddonLine.count] titles. */
    Found,

    /** Has no catalog that can be searched. */
    CannotSearch,
}

@Immutable internal data class AddonLine(val addonName: String, val status: AddonLineStatus, val count: Int = 0)

/** A search catalog that was asked and did not answer: "Movies from Cinemeta". */
@Immutable internal data class MissedCatalog(val addonName: String, val type: ContentType)

/**
 * The catalogs that did not answer, under the results with Try again; [retrying] while that asks them again. Empty when
 * everything answered.
 */
@Immutable
internal data class Missed(
    val catalogs: ImmutableList<MissedCatalog> = persistentListOf(),
    val retrying: Boolean = false,
)

/**
 * The best match, as the screens draw it: on TV its still with the logo over it, on the phone its poster beside its
 * name, rating, year and [runtime] ("2 h 47 min"), with Play and My List. [backdrop], [logo] and [runtime] come from
 * the title's detail and are null until it arrives (the poster stands in for the still meanwhile). [onList] is whether
 * the title is in My List.
 */
@Immutable
internal data class TopResult(
    val title: MetaPreview,
    val backdrop: String?,
    val logo: String?,
    val logoIsDark: Boolean,
    val runtime: String? = null,
    val onList: Boolean = false,
)

@Immutable
internal sealed interface SearchContent {
    /** Nothing is typed (or too little): the screen shows the recent searches. */
    data object Idle : SearchContent

    /** The query is out and nothing has come back yet. */
    data object Searching : SearchContent

    /**
     * Every add-on that could answer has, and nothing matched. [lines] say who was asked; [missed] what did not answer.
     * [suggestions] are up to three alternatives to try ("Did you mean"), best first; they arrive a moment after the
     * empty answer, and may stay empty.
     */
    data class Empty(
        val lines: ImmutableList<AddonLine>,
        val suggestions: ImmutableList<String> = persistentListOf(),
        val missed: Missed = Missed(),
    ) : SearchContent

    /**
     * Titles found so far. [top] is the best match and is also in its list; [isSearching] is true while an add-on has
     * yet to answer. [lines] say, per add-on, what it did, and [missed] which of its catalogs did not answer. Add-ons
     * return titles only, so there is no person result.
     */
    data class Found(
        val top: TopResult?,
        val movies: ImmutableList<MetaPreview>,
        val series: ImmutableList<MetaPreview>,
        val lines: ImmutableList<AddonLine>,
        val isSearching: Boolean,
        val missed: Missed = Missed(),
    ) : SearchContent {
        /** How many titles were found, movies and series together. */
        val count: Int
            get() = movies.size + series.size
    }
}

/** A genre to browse with nothing typed ("Action"), on its tile's picture: it opens [catalog] on that genre. */
@Immutable internal data class BrowseTile(val catalog: CatalogKey, val genre: String, val art: String?)

@Immutable
internal data class SearchUiState(
    val query: String = "",
    val recent: ImmutableList<String> = persistentListOf(),
    val content: SearchContent = SearchContent.Idle,
    /** The genres offered with nothing typed, under the recent searches; none when no catalog lists its genres. */
    val browse: ImmutableList<BrowseTile> = persistentListOf(),
    /** The long-press menu of a card (a long OK on TV), or null while none is open. */
    val menu: CardMenu? = null,
)
