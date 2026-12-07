package codes.afk.velvet.feature.home

import androidx.compose.runtime.Immutable
import codes.afk.velvet.core.model.CardMenu
import codes.afk.velvet.core.model.CatalogKey
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.ui.ContinueCardModel
import codes.afk.velvet.core.ui.TopDestination
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** Which titles Home shows: everything, or only movies or only series (the TV's Movies and Series pages). */
internal enum class HomeTab(val type: ContentType?, val destination: TopDestination) {
    All(null, TopDestination.Home),
    Movies(ContentType.Movie, TopDestination.Movies),
    Series(ContentType.Series, TopDestination.Series),
}

/**
 * A catalog row. [key] is stable across refreshes (so focus and scroll survive them) and names the row to load more of.
 */
@Immutable
internal data class RowUi(
    val key: String,
    val heading: String,
    val source: String,
    val titles: ImmutableList<MetaPreview>,
    val canLoadMore: Boolean,
    /** The catalog this row shows, which "See all" opens in full. */
    val catalog: CatalogKey,
    /** The row has no titles yet: it is loaded once it comes near what the viewer sees, and shows a skeleton until. */
    val isWaiting: Boolean = false,
)

/**
 * One row of the stack under the hero, in the order it is drawn. [key] is stable, so scroll and focus survive
 * refreshes.
 */
@Immutable
internal sealed interface RowItem {
    val key: String

    /** What the user is in the middle of watching. */
    data class Continue(val cards: ImmutableList<ContinueCardModel>) : RowItem {
        override val key: String = CONTINUE_KEY
    }

    /** One catalog of one add-on. */
    data class Catalog(val row: RowUi) : RowItem {
        override val key: String = row.key
    }

    companion object {
        const val CONTINUE_KEY = "continue"
    }
}

/**
 * How installing Cinemeta from the empty Home is going: not asked, in progress, or failed (the viewer may try again).
 */
internal enum class CinemetaAdd {
    Idle,
    Adding,
    Failed,
}

/** What the screen has to show, apart from the hero. */
@Immutable
internal sealed interface HomeContent {
    /** Nothing has arrived yet: the screen draws placeholders where rows will be. */
    data object Loading : HomeContent

    /** No add-on is installed, so there is nothing to show until one is added. */
    data object NoAddons : HomeContent

    /**
     * Add-ons are installed but none declares a catalog (a stream add-on alone), so Home has nothing to fill it from,
     * however often it asks. The screen says so and offers Cinemeta; [add] is how that offer is going.
     */
    data class NoCatalogs(val add: CinemetaAdd = CinemetaAdd.Idle) : HomeContent

    /** The device has no connection and Home remembers nothing to show: the screen says so, and offers Retry. */
    data object Offline : HomeContent

    /** Add-ons are installed but gave nothing to show; [notices] say which did not answer. */
    data class Empty(val notices: ImmutableList<String>) : HomeContent

    /**
     * Rows to show. Some may have failed to refresh: [notices] ("No answer from Cinemeta") say so without hiding the
     * rows that did arrive. [isRefreshing] is true while add-ons are still being asked. [isOffline] is true when the
     * device has no connection and these are the rows Home remembers: the screen says so, with Retry.
     */
    data class Loaded(
        val continueWatching: ImmutableList<ContinueCardModel>,
        val rows: ImmutableList<RowUi>,
        val notices: ImmutableList<String>,
        val isRefreshing: Boolean,
        val isOffline: Boolean = false,
    ) : HomeContent {
        /** The stack of rows: continue watching first, then the catalogs in the add-ons' order. */
        val items: ImmutableList<RowItem> = buildList {
            if (continueWatching.isNotEmpty()) add(RowItem.Continue(continueWatching))
            rows.forEach { add(RowItem.Catalog(it)) }
        }
            .toImmutableList()
    }
}

/**
 * The title a hero is about: the one with focus on TV, the first few on the phone. [backdrop] and [logo] are null until
 * the add-on's detail arrives; the hero then shows the title's name and its poster.
 */
@Immutable
internal data class HeroUi(
    val key: String,
    val type: ContentType,
    val titleId: String,
    /** The video to resume when this is something being watched; null for a title from a catalog. */
    val resumeVideoId: String?,
    val name: String,
    val backdrop: String?,
    val logo: String?,
    /** "#1 in Popular movies": where the title is. */
    val eyebrow: String?,
    /** "Resume" for something being watched; null for a title from a catalog. */
    val resumeLabel: String?,
    val rating: String?,
    val year: String?,
    val runtime: String?,
    val genres: String?,
    val overview: String?,
    /** What is left of what is being resumed ("14 min left"); the second line of the Play button. */
    val timeLeft: String?,
    /** The title's poster, kept when it is put on the watchlist. */
    val poster: String? = null,
    /** True when the title is on the watchlist: the "+" beside Details becomes a tick. */
    val onWatchlist: Boolean = false,
    /**
     * The phone's quality badges ("4K", "Dolby Vision", "Atmos", "CC"), in that order: the best the video Play starts
     * is offered in. Empty until they are known, and for what nobody can say.
     */
    val badges: ImmutableList<String> = persistentListOf(),
    /** The badges have been asked about and answered, even with none: until then their row is kept for them. */
    val badgesKnown: Boolean = false,
    /**
     * The title's detail has come, or nobody could say in time: the phone shows the page only now, so it is drawn once
     * as it will stay. False only while the pager's heroes are still being looked up.
     */
    val settled: Boolean = true,
    /** The episode Resume plays ("S1 · E4"), after the button's word; null for a film or a title not being watched. */
    val resumeCode: String? = null,
    /**
     * The facts line: a title's year, runtime, genres and IMDb rating ([factsOf]); an episode being watched says which,
     * its name and what is left ("S1 · E4", "Twice Born", "38 min left"). A copy that changes the title's facts passes
     * these again: a default is not made again by `copy`.
     */
    val facts: ImmutableList<String> = factsOf(year, runtime, genres, rating),
)

/** A title's facts line: its year, runtime, genres and IMDb rating, those that are known. */
internal fun factsOf(year: String?, runtime: String?, genres: String?, rating: String?): ImmutableList<String> =
    listOfNotNull(year, runtime, genres, rating?.let { "IMDb $it" }).toImmutableList()

@Immutable
internal data class HomeUiState(
    val tab: HomeTab = HomeTab.All,
    val content: HomeContent = HomeContent.Loading,
    /** The hero of the TV: the title with focus. */
    val hero: HeroUi? = null,
    /** The pager of the phone's hero: something to resume first, then the first titles of the first row. */
    val heroes: ImmutableList<HeroUi> = persistentListOf(),
    /** The long-press menu of a card (a long OK on TV), or null while none is open. */
    val menu: CardMenu? = null,
)
