package codes.afk.velvet.feature.home.seeall

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.CardActions
import codes.afk.velvet.core.data.CardMenuHost
import codes.afk.velvet.core.data.CatalogInfo
import codes.afk.velvet.core.data.CatalogRepository
import codes.afk.velvet.core.data.TitleArtRepository
import codes.afk.velvet.core.model.CatalogKey
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.feature.home.heading
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MILLIS = 5_000L

/** The next page is fetched when the grid shows one of its last this-many titles. */
internal const val PREFETCH_TITLES = 12

/** True when the grid, showing item [lastVisibleIndex] of [count], is near enough to its end to fetch the next page. */
internal fun nearsEnd(lastVisibleIndex: Int, count: Int): Boolean =
    count > 0 && lastVisibleIndex >= count - PREFETCH_TITLES

/** True when the grid should fetch the next page: it can, it is not waiting for one, and it shows the end. */
private fun SeeAllContent.Loaded.wantsMore(lastVisibleIndex: Int): Boolean =
    canLoadMore && !isLoadingMore && !moreFailed && nearsEnd(lastVisibleIndex, titles.size)

/** The catalog the screen is about, and the [genre] it opens on (null for all of it). */
internal data class SeeAllRequest(val catalog: CatalogKey, val genre: String? = null)

@HiltViewModel(assistedFactory = SeeAllViewModel.Factory::class)
internal class SeeAllViewModel
@AssistedInject
constructor(
    @Assisted private val request: SeeAllRequest,
    private val catalogs: CatalogRepository,
    private val art: TitleArtRepository,
    cardActions: CardActions,
) : ViewModel() {
    @AssistedFactory
    interface Factory {
        fun create(request: SeeAllRequest): SeeAllViewModel
    }

    private val paging = MutableStateFlow(SeeAllUiState())

    /** The long-press menu of a card; the route hands it to the screen as its menu controls. */
    val menu = CardMenuHost(cardActions, viewModelScope)

    private var info: CatalogInfo? = null

    /** What the add-on has given so far, and how many titles it counted, which is what `skip` asks for next. */
    private var titles: List<MetaPreview> = emptyList()
    private var fetched = 0
    private var ended = false
    private var loading: Job? = null

    val state: StateFlow<SeeAllUiState> =
        combine(paging, menu.menu) { paging, open -> paging.copy(menu = open) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), SeeAllUiState())

    init {
        start()
    }

    /** A genre was chosen (null is "All"): the grid starts again with that genre. */
    fun onSelectGenre(genre: String?) {
        val offered = info?.genres.orEmpty()
        val notOffered = if (genre == null) info?.genreRequired == true else genre !in offered
        if (genre == paging.value.genre || notOffered) return
        load(genre)
    }

    /** The grid shows its item [lastVisibleIndex]: near the end, the next page is fetched, one at a time. */
    fun onVisible(lastVisibleIndex: Int) {
        val shown = paging.value.content as? SeeAllContent.Loaded ?: return
        if (shown.wantsMore(lastVisibleIndex)) fetchMore()
    }

    /** Ask again for what did not come: the first page, or the next one. */
    fun onRetry() {
        when (val shown = paging.value.content) {
            SeeAllContent.Failed -> load(paging.value.genre)
            is SeeAllContent.Loaded -> if (shown.moreFailed) fetchMore()
            else -> Unit
        }
    }

    /** Finds out what the catalog offers, then loads its first page. */
    private fun start() {
        loading = viewModelScope.launch {
            val found = catalogs.info(request.catalog)
            if (found == null) {
                paging.update { it.copy(content = SeeAllContent.Gone) }
                return@launch
            }
            info = found
            // It opens on the genre it was asked for when the catalog offers it; a catalog that needs a genre cannot be
            // listed as a whole, so it otherwise starts on its first one.
            val first =
                request.genre?.let { asked -> found.genres.firstOrNull { it.equals(asked, ignoreCase = true) } }
                    ?: if (found.genreRequired) found.genres.firstOrNull() else null
            paging.value =
                SeeAllUiState(
                    heading = found.source.heading,
                    source = found.source.addonName,
                    genres = found.genres.toImmutableList(),
                    genre = first,
                    genreRequired = found.genreRequired,
                )
            fetchFirst(first)
        }
    }

    private fun load(genre: String?) {
        loading?.cancel()
        paging.update { it.copy(genre = genre, content = SeeAllContent.Loading) }
        loading = viewModelScope.launch { fetchFirst(genre) }
    }

    private suspend fun fetchFirst(genre: String?) {
        titles = emptyList()
        fetched = 0
        ended = false
        when (val outcome = catalogs.page(request.catalog, genre, skip = 0)) {
            is Outcome.Failure -> paging.update { it.copy(content = SeeAllContent.Failed) }
            is Outcome.Success -> {
                accept(art.withArt(outcome.value).last())
                paging.update { it.copy(content = shown(moreFailed = false, isLoadingMore = false)) }
            }
        }
    }

    private fun fetchMore() {
        val genre = paging.value.genre
        paging.update { it.copy(content = shown(moreFailed = false, isLoadingMore = true)) }
        loading = viewModelScope.launch {
            when (val outcome = catalogs.page(request.catalog, genre, skip = fetched)) {
                is Outcome.Failure ->
                    paging.update { it.copy(content = shown(moreFailed = true, isLoadingMore = false)) }
                is Outcome.Success -> {
                    accept(art.withArt(outcome.value).last())
                    paging.update { it.copy(content = shown(moreFailed = false, isLoadingMore = false)) }
                }
            }
        }
    }

    /**
     * Adds [page] to what is shown, once per title. The catalog has ended when a page is empty, or adds nothing new
     * (asking again would give the same page for ever).
     */
    private fun accept(page: List<MetaPreview>) {
        fetched += page.size
        val before = titles.size
        titles = (titles + page).distinctBy { it.id }
        ended = page.isEmpty() || titles.size == before
    }

    private fun shown(moreFailed: Boolean, isLoadingMore: Boolean): SeeAllContent =
        if (titles.isEmpty()) {
            SeeAllContent.Empty
        } else {
            SeeAllContent.Loaded(
                titles = titles.toImmutableList(),
                canLoadMore = info?.canPage == true && !ended,
                isLoadingMore = isLoadingMore,
                moreFailed = moreFailed,
            )
        }
}
