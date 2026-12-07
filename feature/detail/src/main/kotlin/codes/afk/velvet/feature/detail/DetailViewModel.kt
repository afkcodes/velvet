package codes.afk.velvet.feature.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import codes.afk.velvet.core.common.traced
import codes.afk.velvet.core.common.tracedAsync
import codes.afk.velvet.core.common.tracedUntil
import codes.afk.velvet.core.data.ResumeMatch
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.PlayedRelease
import codes.afk.velvet.core.model.WatchedTitle
import codes.afk.velvet.core.ui.sources.SourceFilter
import codes.afk.velvet.core.ui.sources.key
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MILLIS = 5_000L

/** The title the page is for: [type] and [id] are the navigation key's, with what it was [opening] with. */
internal data class DetailRequest(val type: ContentType, val id: String, val opening: Opening = Opening())

/**
 * A title's page. The title's meta and the viewer's progress make the page and decide what Play plays; the releases of
 * that video are fetched while the page is shown, so Play starts at once with the first of them (the one the sources
 * list marks), and an episode starts with the first of its own.
 *
 * Once the viewer has stayed [WARM_AFTER_MILLIS] on the page, what Play starts is got ready ([PlayWarming]): a newer
 * target or release replaces it. A release the warm-up finds refused or silent is passed over by Play, which takes the
 * next that qualifies and gets that one ready; the sources list keeps its order, and marks what Play picks. When Play
 * says Resume, what it picks, gets ready and marks is the release the video last played on, when it still can
 * (`resumeMatchOf`), and Play's own pick otherwise. A release that opened only a placeholder clip is passed over too.
 */
@OptIn(ExperimentalCoroutinesApi::class) // flatMapLatest: a new attempt, video or genre replaces the one in flight
@HiltViewModel(assistedFactory = DetailViewModel.Factory::class)
internal class DetailViewModel
@AssistedInject
constructor(
    @Assisted private val request: DetailRequest,
    private val titles: TitleLoader,
    private val sources: TitleSources,
    private val marks: TitleMarks,
    private val clock: Clock,
    private val warming: PlayWarming,
) : ViewModel() {
    @AssistedFactory
    interface Factory {
        fun create(request: DetailRequest): DetailViewModel
    }

    private val titleAttempt = MutableStateFlow(0)
    private val sourcesAttempt = MutableStateFlow(0)
    private val chosenSeason = MutableStateFlow<Int?>(null)

    /** The resolution chosen on the sources list, and which video's list it was chosen on: it is no other's. */
    private val filter = MutableStateFlow(FilterChoice(null, SourceFilter.All))

    /** The video "Choose another" asked the sources of; null once the sheet is closed, and then they are Play's. */
    private val sourcesFor = MutableStateFlow(request.opening.sourcesFor)
    private val starts = Starts(viewModelScope, sources, request.type)

    /** The releases of what Play plays that its warm-up found dead: Play passes them over. */
    private val dead = MutableStateFlow(DeadReleases())

    /** The release each video last played on, by video id: what Resume plays again, when it still can. */
    private val remembered: StateFlow<Map<String, PlayedRelease>> =
        sources.playedReleases().stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    // The page's stages are traced (ENGINEERING_STANDARDS.md, "Tracing on a device"), each from when the page asks to
    // when it has its answer: `title.meta`, `title.resume` (the viewer's progress), `title.sources.first` and
    // `title.sources` (every add-on answered), `title.cast`, `title.more`; the states as `title.state`,
    // `title.sourcesPart` and `title.page`.
    private val title: Flow<TitleState> =
        combine(
                titleAttempt.flatMapLatest {
                    titles.title(request.type, request.id).tracedUntil("title.meta") { it !is TitleLoad.Loading }
                },
                marks.progressOf(request.type, request.id).tracedUntil("title.resume"),
            ) { load, watched ->
                traced("title.state") { titleStateOf(load, watched, clock.instant()) }
            }
            // Known before the page's first state, and once for each video: the hero's words never move for it.
            .mapLatest { state ->
                state.target?.let { state.copy(noBadges = sources.knownToHaveNoBadges(request.type, it.videoId)) }
                    ?: state
            }
            .shareIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), replay = 1)

    private val target: StateFlow<PlayTarget?> =
        title
            .map { it.target }
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    /** The releases of what Play plays, kept while the page is shown so Play never waits for them; again on a retry. */
    private val targetSources: StateFlow<VideoSources?> =
        releasesFlow(target.map { it?.videoId })
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    /**
     * The releases the sources list shows: those of the video "Choose another" asked for, else Play's own, which are
     * the same flow (one request to the add-ons, not two).
     */
    private val shownSources: StateFlow<VideoSources?> =
        combine(sourcesFor, target) { asked, played -> asked?.takeIf { it != played?.videoId } }
            .distinctUntilChanged()
            .flatMapLatest { asked -> if (asked == null) targetSources else releasesFlow(flowOf(asked)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    private val more: Flow<MoreUi?> =
        title
            .map { it.detail?.let(::moreGenreOf) }
            .distinctUntilChanged()
            .flatMapLatest { genre ->
                if (genre == null) {
                    flowOf(null)
                } else {
                    flow {
                        emit(null)
                        emit(
                            moreOf(genre, tracedAsync("title.more") { titles.inGenre(request.type, genre) }, request.id)
                        )
                    }
                }
            }

    /**
     * The work the page does while it is shown, which changes nothing it shows: once the viewer has stayed
     * [WARM_AFTER_MILLIS], what Play starts is got ready, again whenever that changes; a release that turns out dead is
     * passed over, and the next is got ready.
     */
    private val warmingPlay: Flow<Unit> = flow {
        emit(Unit)
        delay(WARM_AFTER_MILLIS)
        combine(target, targetSources, dead, remembered) { played, found, gone, memory ->
                playStartOf(played, found, gone, warming::qualifies, sources.resumeOf(found, played, memory))
            }
            .distinctUntilChanged()
            .collectLatest { start ->
                if (start != null && warming.warm(request.type, loadedName ?: request.id, start)) {
                    dead.update { it.with(start.videoId, start.release.key) }
                }
            }
    }

    private val live: Flow<LiveParts> =
        combine(
            combine(shownSources, filter, dead, target, remembered) { found, chosen, gone, played, memory ->
                traced("title.sourcesPart") {
                    val shown = chosen.filter.takeIf { chosen.videoId == found?.videoId } ?: SourceFilter.All
                    val pick = found?.let { warming.pick(it, gone, sources.resumeOf(it, played, memory)) }
                    SourcesPart(found?.videoId, sourcesContentOf(found, shown, pick?.key))
                }
            },
            combine(
                targetSources,
                titles.cast(request.type, request.id).tracedUntil("title.cast") { it !is CastUi.Loading },
                more,
                ::Triple,
            ),
            marks.onMyList(request.type, request.id),
            starts.state,
            warmingPlay,
        ) { shown, (play, cast, more), onMyList, starting, _ ->
            LiveParts(play, shown, cast, more, onMyList, starting)
        }

    val state: StateFlow<DetailUiState> =
        combine(title, chosenSeason, sourcesFor, live) { titled, season, asked, parts ->
                traced("title.page") {
                    withLive(pageOf(titled, season, request.opening.copy(sourcesFor = asked), clock.instant()), parts)
                }
            }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                DetailUiState.Loading,
            )

    /**
     * Play (or Resume): starts what [PlayUi] says, with its best release (the next when its warm-up found it dead). A
     * Resume plays from the saved place at once: the tap was the answer, so the player doesn't ask again.
     */
    fun onPlay() {
        val target = target.value ?: return
        val name = loadedName ?: return
        val memory = remembered.value
        starts.best(
            target.videoId,
            name,
            releasesOf(target.videoId),
            playsSaySo = true,
            resume = target.resumes,
            decided = { it.isDecided && sources.resumeOf(it, target, memory) != ResumeMatch.Waiting },
        ) {
            warming.pick(it, dead.value, sources.resumeOf(it, target, memory))
        }
    }

    /** An episode: starts it with its best release, from where the viewer stopped in it. */
    fun onPlayEpisode(videoId: String) {
        val name = loadedName ?: return
        starts.best(videoId, name, releasesOf(videoId), playsSaySo = videoId == target.value?.videoId)
    }

    /** A row of the sources: starts that release of the video the list is for. */
    fun onChooseSource(key: String) {
        val found = shownSources.value
        val release = found?.release(key)
        val name = loadedName
        if (found == null || release == null || name == null) return
        starts.chosen(found.videoId, name, release)
    }

    /** The screen opened the player for [Starting.Open], or the viewer dismissed [Starting.NothingToPlay]. */
    fun onStartHandled() = starts.handled()

    fun onSeason(number: Int) {
        chosenSeason.value = number
    }

    /** A resolution of the list on the sources sheet: for the video that list is of, and for it alone. */
    fun onSourceFilter(shown: SourceFilter) {
        filter.value = FilterChoice(shownSources.value?.videoId, shown)
    }

    /**
     * The sources list is for [videoId] (an episode's Sources button or a long press): its releases are shown, and
     * [onChooseSource] starts one of them. Null when the sheet was closed: from now on it lists Play's releases.
     */
    fun onSourcesOf(videoId: String?) {
        sourcesFor.value = videoId
    }

    /**
     * Does [action]: My List, or what "⋯" offers. Start over forgets where the viewer stopped and then plays. The
     * trailer leaves the app, which the screen does.
     */
    fun onAction(action: TitleAction) {
        val page = state.value as? DetailUiState.Loaded ?: return
        val title = WatchedTitle(request.id, request.type, page.title.name, page.title.poster)
        viewModelScope.launch {
            marks.apply(action, title, page.onMyList, marks.progressOf(request.type, request.id).first())
            if (action is TitleAction.StartOver) onPlayEpisode(action.videoId)
        }
    }

    /**
     * Asks the add-ons again: for the title when it could not be shown, else for the releases of what Play plays (the
     * page stays as it is while they are asked).
     */
    fun retry() {
        if (state.value is DetailUiState.Loaded) sourcesAttempt.value++ else titleAttempt.value++
    }

    /** The releases of the video [videoIds] names, again on a retry. */
    private fun releasesFlow(videoIds: Flow<String?>): Flow<VideoSources?> =
        combine(videoIds, sourcesAttempt) { videoId, tries -> videoId to tries }
            .distinctUntilChanged()
            .flatMapLatest { (videoId, _) ->
                if (videoId == null) {
                    flowOf(null)
                } else {
                    sources
                        .of(request.type, videoId)
                        .tracedUntil("title.sources.first") { it.releases.isNotEmpty() || it.isComplete }
                        .tracedUntil("title.sources") { it.isComplete }
                }
            }

    /**
     * [videoId]'s releases: those the page already holds (for what Play plays, the very rows of its sources list), else
     * asked for now.
     */
    private fun releasesOf(videoId: String): Flow<VideoSources> {
        val held =
            listOf(targetSources, shownSources).firstOrNull { it.value?.videoId == videoId }
                ?: targetSources.takeIf { target.value?.videoId == videoId }
        return held?.filterNotNull()?.filter { it.videoId == videoId } ?: sources.of(request.type, videoId)
    }

    private val loadedName: String?
        get() = (state.value as? DetailUiState.Loaded)?.title?.name
}

/** A resolution [filter] chosen on the sources of [videoId]. */
private class FilterChoice(val videoId: String?, val filter: SourceFilter)
