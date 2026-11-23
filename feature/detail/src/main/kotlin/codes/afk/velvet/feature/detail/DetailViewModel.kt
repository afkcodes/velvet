package codes.afk.velvet.feature.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import codes.afk.velvet.core.data.ProgressRepository
import codes.afk.velvet.core.data.WatchlistRepository
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.WatchedTitle
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MILLIS = 5_000L

/** The title the page is for: [type] and [id] are the navigation key's. */
internal data class DetailRequest(val type: ContentType, val id: String)

/**
 * A title's page. The title's meta and the viewer's progress make the page and decide what Play plays; the releases of
 * that video are fetched while the page is shown, so Play starts at once with the first of them (the one the sources
 * list marks), and an episode starts with the first of its own.
 */
@OptIn(ExperimentalCoroutinesApi::class) // flatMapLatest: a new attempt, video or genre replaces the one in flight
@HiltViewModel(assistedFactory = DetailViewModel.Factory::class)
internal class DetailViewModel
@AssistedInject
constructor(
    @Assisted private val request: DetailRequest,
    private val titles: TitleLoader,
    private val sources: TitleSources,
    progress: ProgressRepository,
    private val watchlist: WatchlistRepository,
    private val clock: Clock,
) : ViewModel() {
    @AssistedFactory
    interface Factory {
        fun create(request: DetailRequest): DetailViewModel
    }

    private val titleAttempt = MutableStateFlow(0)
    private val sourcesAttempt = MutableStateFlow(0)
    private val chosenSeason = MutableStateFlow<Int?>(null)
    private val filter = MutableStateFlow<SourceFilter>(SourceFilter.All)
    private val starting = MutableStateFlow<Starting?>(null)
    private var start: Job? = null

    private val title: Flow<TitleState> =
        combine(
                titleAttempt.flatMapLatest { titles.title(request.type, request.id) },
                progress.titleProgress(request.type, request.id),
            ) { load, watched ->
                titleStateOf(load, watched, clock.instant())
            }
            .shareIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), replay = 1)

    private val target: StateFlow<PlayTarget?> =
        title
            .map { it.target }
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    /** The releases of what Play plays, kept while the page is shown so Play never waits for them; again on a retry. */
    private val targetSources: StateFlow<VideoSources?> =
        combine(target.map { it?.videoId }, sourcesAttempt) { videoId, tries -> videoId to tries }
            .distinctUntilChanged()
            .flatMapLatest { (videoId, _) -> if (videoId == null) flowOf(null) else sources.of(request.type, videoId) }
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
                        emit(moreOf(genre, titles.inGenre(request.type, genre), request.id))
                    }
                }
            }

    private val live: Flow<LiveParts> =
        combine(
            combine(targetSources, filter) { found, shown ->
                SourcesPart(found?.videoId, badgesOf(found), sourcesContentOf(found, shown))
            },
            more,
            watchlist.isOnWatchlist(request.type, request.id),
            starting,
            ::LiveParts,
        )

    val state: StateFlow<DetailUiState> =
        combine(title, chosenSeason, live) { titled, season, parts ->
                withLive(pageOf(titled, season, clock.instant()), parts)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), DetailUiState.Loading)

    /** Play (or Resume): starts what [PlayUi] says, with its best release. */
    fun onPlay() {
        target.value?.let { startBest(it.videoId) }
    }

    /** An episode: starts it with its best release, from where the viewer stopped in it. */
    fun onPlayEpisode(videoId: String) {
        startBest(videoId)
    }

    /** A row of the sources: starts that release of what Play plays. */
    fun onChooseSource(key: String) {
        val found = targetSources.value
        val release = found?.release(key)
        val name = loadedName()
        if (found == null || release == null || name == null) return
        start?.cancel()
        start = viewModelScope.launch {
            sources.choose(found.videoId, name, release)
            starting.value = Starting.Open(found.videoId)
        }
    }

    /** The screen opened the player for [Starting.Open], or the viewer dismissed [Starting.NothingToPlay]. */
    fun onStartHandled() {
        starting.update { it as? Starting.Finding }
    }

    fun onSeason(number: Int) {
        chosenSeason.value = number
    }

    fun onSourceFilter(shown: SourceFilter) {
        filter.value = shown
    }

    /** Adds the title to My List, or takes it off. */
    fun onToggleMyList() {
        val page = state.value as? DetailUiState.Loaded ?: return
        viewModelScope.launch {
            if (page.onMyList) watchlist.remove(request.type, request.id)
            else watchlist.add(WatchedTitle(request.id, request.type, page.title.name, page.title.poster))
        }
    }

    /**
     * Asks the add-ons again: for the title when it could not be shown, else for the releases of what Play plays (the
     * page stays as it is while they are asked).
     */
    fun retry() {
        if (state.value is DetailUiState.Loaded) sourcesAttempt.value++ else titleAttempt.value++
    }

    /**
     * Looks for [videoId]'s best release and hands it to the player: the first of the ranked releases as soon as one
     * has arrived (for what Play plays, the very first row of the sources list), or nothing to play once every add-on
     * has answered without one.
     */
    private fun startBest(videoId: String) {
        val name = loadedName() ?: return
        start?.cancel()
        starting.value = Starting.Finding(videoId)
        start = viewModelScope.launch {
            val best = releasesOf(videoId).firstOrNull { it.isDecided }?.releases?.firstOrNull()
            if (best == null) {
                starting.value = Starting.NothingToPlay(videoId)
            } else {
                sources.choose(videoId, name, best)
                starting.value = Starting.Open(videoId)
            }
        }
    }

    private fun releasesOf(videoId: String): Flow<VideoSources> =
        if (target.value?.videoId == videoId) targetSources.filterNotNull().filter { it.videoId == videoId }
        else sources.of(request.type, videoId)

    private fun loadedName(): String? = (state.value as? DetailUiState.Loaded)?.title?.name
}
