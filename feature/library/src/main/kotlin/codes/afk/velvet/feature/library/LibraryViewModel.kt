package codes.afk.velvet.feature.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.CardActions
import codes.afk.velvet.core.data.CardMenuHost
import codes.afk.velvet.core.data.MetaRepository
import codes.afk.velvet.core.data.NewEpisodeChecker
import codes.afk.velvet.core.data.ProgressRepository
import codes.afk.velvet.core.data.TitleArtRepository
import codes.afk.velvet.core.data.WatchlistRepository
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaDetail
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.model.WatchProgress
import codes.afk.velvet.core.model.WatchedTitle
import codes.afk.velvet.core.ui.ContinueCardModel
import codes.afk.velvet.core.ui.continueCardOf
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit

private const val STOP_TIMEOUT_MILLIS = 5_000L

/** Titles are checked for a new episode a few at a time: the check may reach for the network. */
private const val CHECKS_AT_ONCE = 4

/** What the viewer picked: which list, which titles of it, in which order. */
private data class Selection(val list: LibraryList, val filter: LibraryFilter, val sort: LibrarySort)

@OptIn(ExperimentalCoroutinesApi::class) // flatMapLatest: a newer list of titles replaces the check in flight
@HiltViewModel
internal class LibraryViewModel
@Inject
constructor(
    private val watchlist: WatchlistRepository,
    progress: ProgressRepository,
    private val newEpisodes: NewEpisodeChecker,
    private val meta: MetaRepository,
    art: TitleArtRepository,
    cardActions: CardActions,
) : ViewModel() {

    /** The long-press menu of a card; the route hands it to the screen as its menu controls. */
    val menu = CardMenuHost(cardActions, viewModelScope)

    private val selection = MutableStateFlow(Selection(LibraryList.Watchlist, LibraryFilter.All, LibrarySort.Added))

    /** What was found out about a video's title, by the video: a title is asked again only when it has a new video. */
    private val checked = ConcurrentHashMap<String, Boolean>()

    private val started: Flow<List<WatchProgress>> = progress.continueWatching(ProgressRepository.ALL)
    private val finished: Flow<List<WatchProgress>> = progress.watched()

    /** The titles with a released episode after the last one watched; fills in as the checks come back. */
    private val withNewEpisode: Flow<Set<String>> =
        combine(started, finished) { started, finished -> started + finished }
            .map { all -> all.filter { it.title.type == ContentType.Series } }
            .distinctUntilChanged()
            .flatMapLatest { series -> newEpisodesOf(series) }

    private val data: Flow<LibraryData> =
        combine(watchlist.items, started, finished, withNewEpisode) { items, started, finished, news ->
            LibraryData(items, started, finished, news)
        }

    /** The backdrop and logo of every title the lists hold, by [titleKey]: the grid's cards show them as they come. */
    private val artwork: Flow<Map<String, MetaPreview>> =
        data
            .map { it.titles() }
            .distinctUntilChanged()
            .flatMapLatest { titles -> art.withArt(titles) }
            .map { titles -> titles.associateBy { titleKey(it.type, it.id) } }
            .onStart { emit(emptyMap()) }

    /** The continue-watching cards, at once from what was remembered and again as each title's detail arrives. */
    private val cards: Flow<List<ContinueCardModel>> = started.flatMapLatest(::cardsOf)

    val state: StateFlow<LibraryUiState> =
        combine(selection, data, cards, artwork) { selected, data, cards, artwork ->
                stateOf(selected, data, artwork)
                    .copy(continueWatching = cards.admitted(selected.filter).toImmutableList())
            }
            .combine(menu.menu) { state, open -> state.copy(menu = open) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), LibraryUiState())

    /** A list was chosen; the order stays unless the new list does not offer it (see [sorts]). */
    fun onSelectList(list: LibraryList) = selection.update {
        it.copy(list = list, sort = it.sort.takeIf { sort -> sort in list.sorts() } ?: list.sorts().first())
    }

    fun onSelectFilter(filter: LibraryFilter) = selection.update { it.copy(filter = filter) }

    fun onSelectSort(sort: LibrarySort) = selection.update { if (sort in it.list.sorts()) it.copy(sort = sort) else it }

    /** The filter after the current one: all, movies, series, and round again. */
    fun onNextFilter() = selection.update { it.copy(filter = it.filter.next()) }

    /** The order after the current one, among those the list offers. */
    fun onNextSort() = selection.update {
        val orders = it.list.sorts()
        it.copy(sort = orders[(orders.indexOf(it.sort) + 1) % orders.size])
    }

    /** Takes [poster] off the watchlist (a long press on TV, a swipe or menu on the phone). */
    fun onRemoveFromWatchlist(poster: LibraryPoster) {
        viewModelScope.launch { watchlist.remove(poster.type, poster.id) }
    }

    private fun stateOf(selected: Selection, data: LibraryData, art: Map<String, MetaPreview>): LibraryUiState {
        val all = data.postersOf(selected.list).map { it.withNewEpisodeFrom(data.withNewEpisode).withArtFrom(art) }
        val shown = all.filtered(selected.filter).sorted(selected.sort)
        val content =
            if (shown.isEmpty()) LibraryContent.Empty(selected.list, filtered = all.isNotEmpty())
            else LibraryContent.Loaded(shown.toImmutableList())
        return LibraryUiState(selected.list, selected.filter, selected.sort, data.counts(), content)
    }

    /** Cards for [items] at once, then again as each title's detail (its stills and backdrop) arrives. */
    private fun cardsOf(items: List<WatchProgress>): Flow<List<ContinueCardModel>> = channelFlow {
        val details = MutableStateFlow<Map<String, MetaDetail>>(emptyMap())
        items
            .map { it.title }
            .distinctBy { titleKey(it.type, it.id) }
            .forEach { title ->
                launch {
                    val detail = (meta.meta(title.type, title.id).first() as? Outcome.Success)?.value
                    if (detail != null) details.update { it + (titleKey(title.type, title.id) to detail) }
                }
            }
        details.collect { known ->
            send(items.map { continueCardOf(it, known[titleKey(it.title.type, it.title.id)]) })
        }
    }

    /** The set of series with a new episode, growing as each series is checked; the known answers come at once. */
    private fun newEpisodesOf(series: List<WatchProgress>): Flow<Set<String>> = channelFlow {
        val found = series.filter { checked[it.videoId] == true }.mapTo(mutableSetOf()) { it.title.key() }
        send(found.toSet())
        val slots = Semaphore(CHECKS_AT_ONCE)
        val lock = Mutex()
        series
            .filterNot { checked.containsKey(it.videoId) }
            .forEach { episode ->
                launch {
                    val isNew = slots.withPermit { newEpisodes.hasNewEpisode(episode) }
                    checked[episode.videoId] = isNew
                    if (isNew)
                        lock.withLock {
                            found += episode.title.key()
                            send(found.toSet())
                        }
                }
            }
    }
}

private fun WatchedTitle.key() = titleKey(type, id)

private inline fun <reified E : Enum<E>> E.next(): E = enumValues<E>().let { it[(ordinal + 1) % it.size] }
