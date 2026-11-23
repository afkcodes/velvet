package codes.afk.velvet.feature.detail

import codes.afk.velvet.core.model.MetaDetail
import codes.afk.velvet.core.model.WatchProgress
import java.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** The title as loaded, the viewer's progress in it, and what Play plays: what the page is drawn from. */
internal data class TitleState(val load: TitleLoad, val progress: List<WatchProgress>, val target: PlayTarget?) {
    val detail: MetaDetail?
        get() = (load as? TitleLoad.Loaded)?.detail
}

/** [load] and [progress] with the [PlayTarget] they make at [now]. */
internal fun titleStateOf(load: TitleLoad, progress: List<WatchProgress>, now: Instant): TitleState =
    TitleState(load, progress, (load as? TitleLoad.Loaded)?.detail?.let { playTargetOf(it, progress, now) })

/**
 * The page for [title], with the season [chosenSeason] the viewer picked (if any). What arrives on its own (the
 * sources, their badges, "More", My List, a start) is left empty here and set by [withLive].
 */
internal fun pageOf(title: TitleState, chosenSeason: Int?, now: Instant): DetailUiState {
    val load = title.load
    if (load !is TitleLoad.Loaded) return if (load is TitleLoad.Failed) DetailUiState.Failed else DetailUiState.Loading
    val detail = load.detail
    val target = title.target
    return DetailUiState.Loaded(
        title = titleUiOf(detail, load.logoIsDark),
        badges = persistentListOf(),
        play = target?.let(::playUiOf),
        onMyList = false,
        about = aboutOf(detail),
        episodes = episodesOf(detail, title.progress, chosenSeason, target?.episode?.season, now),
        more = null,
        sources = SourcesUi(subjectOf(detail.name, target), SourcesContent.Searching),
        starting = null,
    )
}

/** The parts of the page that arrive on their own, as they stand. */
internal data class LiveParts(
    val sources: SourcesPart,
    val more: MoreUi?,
    val onMyList: Boolean,
    val starting: Starting?,
)

/** The sources of what Play starts ([videoId]), shown as [content], and the badges they make. */
internal data class SourcesPart(val videoId: String?, val badges: ImmutableList<String>, val content: SourcesContent)

/** [page] with its [live] parts. Sources of another video than Play's (it just changed) are still being looked for. */
internal fun withLive(page: DetailUiState, live: LiveParts): DetailUiState {
    if (page !is DetailUiState.Loaded) return page
    val current = live.sources.takeIf { it.videoId != null && it.videoId == page.play?.videoId }
    return page.copy(
        badges = current?.badges ?: page.badges,
        onMyList = live.onMyList,
        more = live.more,
        sources = page.sources.copy(content = current?.content ?: SourcesContent.Searching),
        starting = live.starting,
    )
}
