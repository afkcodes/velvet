package codes.afk.velvet.feature.detail

import codes.afk.velvet.core.model.MetaDetail
import codes.afk.velvet.core.model.WatchProgress
import codes.afk.velvet.core.ui.sources.SourcesContent
import codes.afk.velvet.core.ui.sources.SourcesUi
import java.time.Instant
import kotlinx.collections.immutable.persistentListOf

/**
 * The title as loaded, the viewer's progress in it, and what Play plays: what the page is drawn from. [noBadges]: what
 * Play plays is already known to carry no quality badges, so the hero keeps no row for them.
 */
internal data class TitleState(
    val load: TitleLoad,
    val progress: List<WatchProgress>,
    val target: PlayTarget?,
    val noBadges: Boolean = false,
) {
    val detail: MetaDetail?
        get() = (load as? TitleLoad.Loaded)?.detail
}

/** [load] and [progress] with the [PlayTarget] they make at [now]. */
internal fun titleStateOf(load: TitleLoad, progress: List<WatchProgress>, now: Instant): TitleState =
    TitleState(load, progress, (load as? TitleLoad.Loaded)?.detail?.let { playTargetOf(it, progress, now) })

/** What the page was opened with besides the title: a video whose sources to show (the player's "Choose another"). */
internal data class Opening(val sourcesFor: String? = null)

/**
 * The page for [title], with the season [chosenSeason] the viewer picked (if any) and the sources of [sourcesFor] (a
 * video "Choose another" asked for) or else of what Play plays. What arrives on its own (the sources, their badges,
 * "More", My List, a start) is left empty here and set by [withLive].
 */
internal fun pageOf(title: TitleState, chosenSeason: Int?, opening: Opening, now: Instant): DetailUiState {
    val load = title.load
    if (load !is TitleLoad.Loaded) {
        return if (load is TitleLoad.Failed) DetailUiState.Failed else DetailUiState.Loading
    }
    val detail = load.detail
    val target = title.target
    val episodes = episodesOf(detail, title.progress, chosenSeason, target?.episode?.season, now)
    val shown = opening.sourcesFor ?: target?.videoId
    return DetailUiState.Loaded(
        title = titleUiOf(detail, load.logoIsDark),
        badges = persistentListOf(),
        badgeRow = !title.noBadges,
        play = target?.let(::playUiOf),
        onMyList = false,
        about = aboutOf(detail),
        episodes = episodes,
        cast = null,
        more = null,
        sources = SourcesUi(subjectOf(detail, shown), SourcesContent.Searching, shown),
        starting = null,
        menu = menuOf(detail, title.progress, target, episodes?.season, now),
    )
}

/** The parts of the page that arrive on their own, as they stand. */
internal data class LiveParts(
    /** The releases of what Play plays: its badges, and whether there is anything to play. */
    val play: VideoSources?,
    /** The releases the sources list shows, filtered. */
    val shown: SourcesPart,
    val cast: CastUi?,
    val more: MoreUi?,
    val onMyList: Boolean,
    val starting: Starting?,
)

/** The sources of [videoId] as the list shows them. */
internal data class SourcesPart(val videoId: String?, val content: SourcesContent)

/**
 * [page] with its [live] parts. Releases of another video than the page's (it just changed) are still being looked for.
 */
internal fun withLive(page: DetailUiState, live: LiveParts): DetailUiState {
    if (page !is DetailUiState.Loaded) return page
    val play = page.play
    val playReleases = live.play?.takeIf { play != null && it.videoId == play.videoId }
    val shown = live.shown.takeIf { it.videoId != null && it.videoId == page.sources.videoId }
    return page.copy(
        badges = badgesOf(playReleases),
        play = play?.copy(status = statusOf(play.videoId, playReleases, live.starting)),
        onMyList = live.onMyList,
        about = page.about.beside(live.cast),
        cast = live.cast,
        more = live.more,
        sources = page.sources.copy(content = shown?.content ?: SourcesContent.Searching),
        starting = live.starting,
    )
}

/** Whether Play for [videoId] can start: looking after a press, nothing to play once everyone answered, else ready. */
private fun statusOf(videoId: String, releases: VideoSources?, starting: Starting?): PlayStatus =
    when {
        starting is Starting.Finding && starting.videoId == videoId -> PlayStatus.Finding(starting.slow)
        releases != null && releases.isComplete && releases.releases.isEmpty() -> PlayStatus.NothingToPlay
        else -> PlayStatus.Ready
    }
