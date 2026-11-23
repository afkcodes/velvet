package codes.afk.velvet.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.AddonSearch
import codes.afk.velvet.core.data.AddonSearchStatus
import codes.afk.velvet.core.data.Browse
import codes.afk.velvet.core.data.CardActions
import codes.afk.velvet.core.data.CardMenuHost
import codes.afk.velvet.core.data.CatalogRepository
import codes.afk.velvet.core.data.MetaRepository
import codes.afk.velvet.core.data.SearchRepository
import codes.afk.velvet.core.data.SearchState
import codes.afk.velvet.core.data.WatchlistRepository
import codes.afk.velvet.core.model.WatchedTitle
import codes.afk.velvet.core.model.WatchlistItem
import codes.afk.velvet.core.ui.ArtworkAnalysis
import codes.afk.velvet.core.ui.formatRuntime
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MILLIS = 5_000L

@OptIn(ExperimentalCoroutinesApi::class) // flatMapLatest: a newer snapshot replaces the detail still loading
@HiltViewModel
internal class SearchViewModel
@Inject
constructor(
    private val search: SearchRepository,
    private val meta: MetaRepository,
    private val catalogs: CatalogRepository,
    private val analysis: ArtworkAnalysis,
    private val watchlist: WatchlistRepository,
    cardActions: CardActions,
) : ViewModel() {
    private val query = MutableStateFlow("")

    /** The long-press menu of a card; the route hands it to the screen as its menu controls. */
    val menu = CardMenuHost(cardActions, viewModelScope)

    /** The still and logo found for a top result, by title, so a snapshot of the same search does not ask again. */
    private val details = mutableMapOf<String, TopResult>()

    /** What Try again found for the query that was shown when it was pressed; it replaces that query's results. */
    private val retried = MutableStateFlow<SearchState.Results?>(null)
    private val retrying = MutableStateFlow(false)

    /** The latest results the screen was built from: what Try again asks again. */
    private var shown: SearchState = SearchState.Idle

    // Idle until the repository has settled on a query that is worth searching: the field itself never waits.
    private val results =
        combine(search.results(query).onStart { emit(SearchState.Idle) }, retried) { found, again ->
                if (found is SearchState.Results && again != null && again.query == found.query && !found.isSearching)
                    again
                else found
            }
            .onEach { shown = it }

    /** The genres to browse, worked out once for the screen's life (their pages are kept a day). */
    private val browse = flow {
        emit(catalogs.browse()?.toTiles().orEmpty().toImmutableList())
    }
        .stateIn(viewModelScope, SharingStarted.Lazily, persistentListOf())

    val state: StateFlow<SearchUiState> =
        combine(query, search.recent, results, browse, retrying) { query, recent, results, browse, retrying ->
                SearchUiState(query, recent.toImmutableList(), results.toContent(query, retrying), browse = browse)
            }
            .flatMapLatest(::withTopDetail)
            .combine(watchlist.items) { state, saved -> state.withTopOnList(saved) }
            .combine(menu.menu) { state, open -> state.copy(menu = open) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), SearchUiState())

    /** [ui] at once, and again with the top result's still and logo when its detail has arrived. */
    private fun withTopDetail(ui: SearchUiState): Flow<SearchUiState> = flow {
        val empty = ui.content as? SearchContent.Empty
        if (empty != null) {
            emitWithSuggestions(ui, empty, search)
            return@flow
        }
        val found = ui.content as? SearchContent.Found
        val top = found?.top
        if (found == null || top == null) {
            emit(ui)
            return@flow
        }
        val known = details[top.title.id]
        emit(if (known != null) ui.withTop(found, known) else ui)
        if (known != null) return@flow
        val detail = (meta.meta(top.title.type, top.title.id).first() as? Outcome.Success)?.value ?: return@flow
        val logoIsDark = detail.logo?.let { analysis.isDarkLogo(it) } ?: false
        val loaded =
            TopResult(
                top.title,
                detail.background ?: top.title.poster,
                detail.logo,
                logoIsDark,
                runtime = detail.runtime?.let(::formatRuntime),
            )
        details[top.title.id] = loaded
        emit(ui.withTop(found, loaded))
    }

    private fun SearchUiState.withTop(found: SearchContent.Found, top: TopResult) =
        copy(content = found.copy(top = top))

    /** Puts the top result in My List, or takes it out when it is there. */
    fun onToggleTopList() {
        val top = (state.value.content as? SearchContent.Found)?.top ?: return
        val title = top.title
        viewModelScope.launch {
            if (top.onList) watchlist.remove(title.type, title.id)
            else watchlist.add(WatchedTitle(title.id, title.type, title.name, title.poster))
        }
    }

    /** Try again: asks again the catalogs that did not answer, keeping every title already found. */
    fun onRetryMissed() {
        val current = shown as? SearchState.Results ?: return
        if (current.missed.isEmpty() || !retrying.compareAndSet(expect = false, update = true)) return
        viewModelScope.launch {
            try {
                retried.value = search.retry(current)
            } finally {
                retrying.value = false
            }
        }
    }

    /** The text of the field changed (typed, pasted, or built from the TV's letter grid). */
    fun onQueryChange(text: String) {
        setQuery(text)
    }

    /** The field was emptied with its clear button. */
    fun onClear() {
        setQuery("")
    }

    private fun setQuery(text: String) {
        retried.value = null
        query.value = text
    }

    /** The viewer submitted the query (the keyboard's search key, or OK on the TV's grid): it becomes a recent one. */
    fun onSubmit() {
        remember(query.value)
    }

    /** A title was opened from the results: the query that found it is worth keeping. */
    fun onOpenResult() {
        remember(query.value)
    }

    /** A recent search was chosen: it fills the field and searches again. */
    fun onRecent(text: String) {
        setQuery(text)
        remember(text)
    }

    fun onForgetRecent(text: String) {
        viewModelScope.launch { search.forget(text) }
    }

    fun onClearRecent() {
        viewModelScope.launch { search.clearRecent() }
    }

    private fun remember(text: String) {
        viewModelScope.launch { search.remember(text) }
    }
}

/**
 * The screen's content for what the repository says about [typed], the text in the field. A result that belongs to an
 * older query (the field has moved on while the repository debounces) is not shown as the answer to this one.
 */
private fun SearchState.toContent(typed: String, retrying: Boolean): SearchContent =
    when (this) {
        SearchState.Idle -> idleContent(typed)
        is SearchState.Results -> toContent(typed, retrying)
    }

/**
 * The repository waits for the typing to settle, so a query that will be searched shows as searching meanwhile; one
 * that is too short shows the recent searches.
 */
private fun idleContent(typed: String): SearchContent =
    if (typed.trim().length >= SearchRepository.MIN_QUERY_LENGTH) SearchContent.Searching else SearchContent.Idle

private fun SearchState.Results.toContent(typed: String, retrying: Boolean): SearchContent =
    when {
        query != typed.trim() -> SearchContent.Searching
        isEmpty -> SearchContent.Empty(addons.lines(), missed = missedOf(retrying))
        isSearching && movies.isEmpty() && series.isEmpty() -> SearchContent.Searching
        else ->
            SearchContent.Found(
                top = top?.let { TopResult(it, it.poster, null, false) },
                movies = movies.toImmutableList(),
                series = series.toImmutableList(),
                lines = addons.lines(),
                isSearching = isSearching,
                missed = missedOf(retrying),
            )
    }

/** [this] with its top result marked as in My List when [saved] holds it. */
private fun SearchUiState.withTopOnList(saved: List<WatchlistItem>): SearchUiState {
    val found = content as? SearchContent.Found
    val top = found?.top ?: return this
    val onList = saved.any { it.type == top.title.type && it.id == top.title.id }
    return if (onList == top.onList) this else copy(content = found.copy(top = top.copy(onList = onList)))
}

private fun Browse.toTiles(): List<BrowseTile> = genres.map { BrowseTile(catalog, it.genre, it.art) }

/** The lines to say under the results; an add-on that did not answer is in [missedOf] instead. */
private fun List<AddonSearch>.lines(): ImmutableList<AddonLine> = mapNotNull { it.toLine() }.toImmutableList()

private fun AddonSearch.toLine(): AddonLine? =
    when (val found = status) {
        AddonSearchStatus.Searching -> AddonLine(addonName, AddonLineStatus.Searching)
        is AddonSearchStatus.Found -> AddonLine(addonName, AddonLineStatus.Found, found.count)
        AddonSearchStatus.CannotSearch -> AddonLine(addonName, AddonLineStatus.CannotSearch)
        AddonSearchStatus.DidNotAnswer -> null
    }

/** The catalogs that did not answer, once each, in the add-ons' order. */
private fun SearchState.Results.missedOf(retrying: Boolean): Missed =
    Missed(
        missed.map { MissedCatalog(it.addon.manifest.name, it.catalog.type) }.distinct().toImmutableList(),
        retrying,
    )

/** [ui], which found nothing, at once, and again with "Did you mean" alternatives when there are any. */
private suspend fun FlowCollector<SearchUiState>.emitWithSuggestions(
    ui: SearchUiState,
    empty: SearchContent.Empty,
    search: SearchRepository,
) {
    emit(ui)
    val alternatives = search.suggestions(ui.query)
    if (alternatives.isNotEmpty()) emit(ui.copy(content = empty.copy(suggestions = alternatives.toImmutableList())))
}
