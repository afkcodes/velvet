package codes.afk.velvet.feature.home

import androidx.compose.runtime.Immutable
import codes.afk.velvet.core.designsystem.theme.TitleTint
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.ui.ContinueCardModel
import codes.afk.velvet.core.ui.TopDestination
import kotlinx.collections.immutable.ImmutableList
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

/** What the screen has to show, apart from the hero. */
@Immutable
internal sealed interface HomeContent {
    /** Nothing has arrived yet: the screen draws placeholders where rows will be. */
    data object Loading : HomeContent

    /** No add-on is installed, so there is nothing to show until one is added. */
    data object NoAddons : HomeContent

    /** Add-ons are installed but gave nothing to show; [notices] say which did not answer. */
    data class Empty(val notices: ImmutableList<String>) : HomeContent

    /**
     * Rows to show. Some may have failed to refresh: [notices] ("No answer from Cinemeta") say so without hiding the
     * rows that did arrive. [isRefreshing] is true while add-ons are still being asked.
     */
    data class Loaded(
        val continueWatching: ImmutableList<ContinueCardModel>,
        val rows: ImmutableList<RowUi>,
        val notices: ImmutableList<String>,
        val isRefreshing: Boolean,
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
 * The title the hero is about: the one with focus on TV, the first one on the phone. [backdrop] and [logo] are null
 * until the add-on's detail arrives; the hero then shows the title's name and its poster.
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
    val logoIsDark: Boolean,
    /** "#1 in Popular movies": where the title is, for the phone's hero. */
    val eyebrow: String?,
    /** "S6 · E4 Lost & Found" for an episode being resumed. */
    val episode: String?,
    val rating: String?,
    val year: String?,
    val runtime: String?,
    val genres: String?,
    val overview: String?,
    /** How far into the video the user is (0 to 1) and what is left, when they are resuming it. */
    val progress: Float?,
    val timeLeft: String?,
    /** What OK does and what holding OK does, said as the TV hero's key hints. */
    val okHint: String,
    val holdHint: String,
) {
    /** The facts of the TV's meta line: year, runtime, genres. */
    val tvFacts: ImmutableList<String> = listOfNotNull(year, runtime, genres).toImmutableList()

    /** The facts of the phone's meta line: the runtime is on the Play button instead. */
    val phoneFacts: ImmutableList<String> = listOfNotNull(year, genres).toImmutableList()
}

@Immutable
internal data class HomeUiState(
    val tab: HomeTab = HomeTab.All,
    val content: HomeContent = HomeContent.Loading,
    val hero: HeroUi? = null,
    val tint: TitleTint = TitleTint.Default,
)
