package codes.afk.velvet.feature.detail

import androidx.compose.runtime.Immutable
import codes.afk.velvet.core.model.CastMember
import codes.afk.velvet.core.model.CatalogKey
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.ui.sources.SourcesUi
import kotlinx.collections.immutable.ImmutableList

// What a title's page shows. Only what the add-ons gave is here: a field they left out is null or empty, never made
// up. Nothing here can carry a link or anything of an add-on's address: the releases themselves stay in the ViewModel.

/** What a title's page shows. */
@Immutable
internal sealed interface DetailUiState {
    /** No add-on has answered yet and nothing is cached. */
    data object Loading : DetailUiState

    /** No add-on could give this title; the page offers to try again. */
    data object Failed : DetailUiState

    data class Loaded(
        val title: TitleUi,
        /**
         * The quality badges of what Play starts ("4K", "Dolby Vision", "Atmos", "CC"); they arrive with the sources.
         */
        val badges: ImmutableList<String>,
        /** What Play does; null when there is nothing to play (a series with no episode out). */
        val play: PlayUi?,
        val onMyList: Boolean,
        val about: AboutUi,
        /** A series' seasons and the episodes of the one shown; null for a movie. */
        val episodes: EpisodesUi?,
        /** Who is in it; null without a TMDB token, when nobody is listed, or when it could not be looked up. */
        val cast: CastUi?,
        /** "More Drama" under a movie; null for a series, while it loads, or when there is nothing more. */
        val more: MoreUi?,
        /** The releases of what Play starts, best first. */
        val sources: SourcesUi,
        /** A start under way or its outcome; null otherwise. */
        val starting: Starting?,
        /** What "⋯" offers, in its order: the trailer, Start over, the watched marks, Remove from Continue Watching. */
        val menu: ImmutableList<TitleAction>,
        /**
         * Whether the hero keeps a row for the [badges]: yes while their answer is unknown, so the words never move
         * when it comes; no when what Play plays is already known to carry none. Decided once for each video the page
         * plays.
         */
        val badgeRow: Boolean = true,
    ) : DetailUiState
}

/** The top of the page. */
@Immutable
internal data class TitleUi(
    val name: String,
    /** "Movie" or "Series", for the line over the logo (set uppercase by the screen). */
    val kicker: String,
    val logo: String?,
    /** Whether the logo needs drawing as a light silhouette; null while that is still being worked out. */
    val logoIsDark: Boolean?,
    /** The backdrop, or the poster when there is none. */
    val art: String?,
    val poster: String?,
    /** The IMDb rating as the page writes it ("8.4"). */
    val rating: String?,
    /** The year, a movie's runtime or a series' seasons, and the first genre: the parts that are known, in order. */
    val facts: ImmutableList<String>,
)

/**
 * What Play does. [label] is "Play" or "Resume", and [episode] the episode it plays when that needs saying ("S1 · E4",
 * the button's value); [line] says the rest under it ("Twice Born · 38 min left", "Up next · Twice Born", "31 min
 * left"), and [progress] is how far into it the viewer is (0 to 1) when it resumes.
 */
@Immutable
internal data class PlayUi(
    val videoId: String,
    val label: String,
    val line: String?,
    val progress: Float?,
    val status: PlayStatus = PlayStatus.Ready,
    val episode: String? = null,
)

/** Whether Play can start now. */
@Immutable
internal sealed interface PlayStatus {
    /** It starts at once with the best release found, or waits for the first if pressed before any arrived. */
    data object Ready : PlayStatus

    /** Pressed, and the first release is still being looked for; [slow] once that has taken 8 seconds. */
    data class Finding(val slow: Boolean) : PlayStatus

    /** Every add-on has answered and none has a release the player can open. Try again asks them again. */
    data object NothingToPlay : PlayStatus
}

/** The story and the people. */
@Immutable internal data class AboutUi(val overview: String?, val facts: ImmutableList<FactUi>)

/** One line of the facts: "Director" and "Denis Villeneuve". */
@Immutable internal data class FactUi(val label: String, val value: String)

/** The row of who is in the title. */
@Immutable
internal sealed interface CastUi {
    /** Being looked up: the row keeps its place. */
    data object Loading : CastUi

    data class People(val members: ImmutableList<CastMember>) : CastUi
}

/** A series' seasons, the one shown, and its episodes. */
@Immutable
internal data class EpisodesUi(
    val seasons: ImmutableList<SeasonUi>,
    val season: Int,
    val episodes: ImmutableList<EpisodeUi>,
)

/**
 * One season: "Season 2", or "Specials" for season 0, which comes last, and how many episodes it holds (the seasons'
 * picker says so).
 */
@Immutable internal data class SeasonUi(val number: Int, val label: String, val episodes: Int)

/** One episode. Tapping it plays it, from where the viewer stopped in it. */
@Immutable
internal data class EpisodeUi(
    val videoId: String,
    val number: Int,
    val title: String,
    val still: String?,
    /** "Jan 17 · 49 min": the date it came out and its length, as far as they are known. */
    val meta: String?,
    val overview: String?,
    val progress: EpisodeProgress,
    /** False for an episode that is not out yet: it cannot be played. */
    val isOut: Boolean,
    /** "18 Nov 2024": the day it came out, as a TV episode card says it under its title; null when unknown. */
    val aired: String? = null,
)

/** How far the viewer is into an episode. */
@Immutable
internal sealed interface EpisodeProgress {
    data object Unwatched : EpisodeProgress

    /** Started: [fraction] of the way in (0 to 1), with [timeLeft] ("31 min left") when the length is known. */
    data class InProgress(val fraction: Float, val timeLeft: String?) : EpisodeProgress

    /** Watched to the end. */
    data object Watched : EpisodeProgress
}

/** "More Drama": other titles of the first genre, without this one, and the catalog to see all of them in. */
@Immutable
internal data class MoreUi(
    val genre: String,
    val heading: String,
    val titles: ImmutableList<MetaPreview>,
    val seeAll: SeeAllTarget,
)

/** A catalog (by its add-on's key, never its address) and the genre to open it on. */
@Immutable internal data class SeeAllTarget(val catalog: CatalogKey, val genre: String)

/**
 * Play (or an episode, or a source) was chosen. While [Finding], the best release of [videoId] is being looked for,
 * [slow] once that has taken 8 seconds; [Open] is the moment to open the player, which the screen does once and then
 * reports, resuming at once when the viewer tapped Resume ([Open.resume]); [NothingToPlay] (an episode no add-on has)
 * stays until the viewer dismisses it.
 */
@Immutable
internal sealed interface Starting {
    val videoId: String

    data class Finding(override val videoId: String, val slow: Boolean = false) : Starting

    data class Open(override val videoId: String, val resume: Boolean = false) : Starting

    data class NothingToPlay(override val videoId: String) : Starting
}
