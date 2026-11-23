package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.AddonClient
import codes.afk.velvet.core.addons.AddonResponse
import codes.afk.velvet.core.addons.AddonResponses
import codes.afk.velvet.core.addons.SearchAnswer
import codes.afk.velvet.core.addons.searchCatalogs
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.database.CatalogStore
import codes.afk.velvet.core.database.ProgressStore
import codes.afk.velvet.core.database.WatchlistStore
import codes.afk.velvet.core.datastore.RecentSearchesStore
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.CatalogDefinition
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaPreview
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

internal class DefaultSearchRepository
@Inject
constructor(
    private val addons: AddonRepository,
    private val client: AddonClient,
    private val store: RecentSearchesStore,
    private val catalogs: CatalogStore,
    private val watchlist: WatchlistStore,
    private val progress: ProgressStore,
) : SearchRepository {
    @OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class) // debounce; flatMapLatest cancels a stale search
    override fun results(queries: Flow<String>): Flow<SearchState> =
        queries
            .map { it.trim() }
            .distinctUntilChanged()
            .debounce { if (it.isSearchable()) SearchRepository.DEBOUNCE_MILLIS else 0 }
            .distinctUntilChanged()
            .flatMapLatest { query -> if (query.isSearchable()) search(query) else flowOf(SearchState.Idle) }

    private fun search(query: String): Flow<SearchState> = flow {
        val installed = addons.addons.first()
        // A stream-only add-on has no catalogs and is not a place to search, so it gets no line.
        val sources = installed.filter { it.manifest.catalogs.isNotEmpty() }
        emitAll(client.searchAddons(installed, query).map { snapshot -> resultsOf(query, sources, snapshot) })
    }

    override suspend fun retry(results: SearchState.Results): SearchState.Results {
        val asked = results.missed.groupBy({ it.addon }, { it.catalog })
        val again = coroutineScope {
            asked
                .map { (addon, catalogs) ->
                    async { AddonResponse(addon, client.searchCatalogs(addon, catalogs, results.query)) }
                }
                .awaitAll()
        }
        return withRetried(results, again)
    }

    override val recent: Flow<List<String>> = store.queries

    override suspend fun suggestions(query: String): List<String> {
        val titles =
            catalogs.observeAll().first().flatMap { page -> page.page.value.map { it.name } } +
                watchlist.observeAll().first().map { it.name } +
                progress.observeWatched().first().map { it.title.name } +
                progress.observeContinueWatching(ProgressRepository.ALL).first().map { it.title.name }
        return didYouMean(query, store.queries.first() + titles)
    }

    override suspend fun remember(query: String): Outcome<Unit> = storage {
        val trimmed = query.trim()
        if (trimmed.isSearchable()) store.update { it.withRecent(trimmed) }
    }

    override suspend fun forget(query: String): Outcome<Unit> = storage {
        store.update { list -> list.filterNot { it.equals(query.trim(), ignoreCase = true) } }
    }

    override suspend fun clearRecent(): Outcome<Unit> = storage { store.update { emptyList() } }
}

private fun String.isSearchable(): Boolean = length >= SearchRepository.MIN_QUERY_LENGTH

/** This list with [query] first (a repeat in any case moves up, not doubles), at most `MAX_RECENT` long. */
internal fun List<String>.withRecent(query: String): List<String> =
    (listOf(query) + filterNot { it.equals(query, ignoreCase = true) }).take(SearchRepository.MAX_RECENT)

internal fun resultsOf(
    query: String,
    sources: List<Addon>,
    snapshot: AddonResponses<SearchAnswer>,
): SearchState.Results {
    val found = snapshot.answered.mapNotNull { (it.outcome as? Outcome.Success)?.value?.titles }
    val movies = mergeByRank(found, ContentType.Movie)
    val series = mergeByRank(found, ContentType.Series)
    return SearchState.Results(
        query = query,
        movies = movies,
        series = series,
        top = topResult(query, movies, series),
        addons = linesOf(sources, snapshot),
        isSearching = !snapshot.isComplete,
        missed = snapshot.answered.flatMap { missedBy(it.addon, it.outcome) },
    )
}

/** The catalogs of [addon] that [outcome] did not answer: the ones it names, or all [asked] when it failed. */
private fun missedBy(
    addon: Addon,
    outcome: Outcome<SearchAnswer>,
    asked: List<CatalogDefinition> = addon.searchCatalogs(),
): List<MissedCatalog> =
    when (outcome) {
        is Outcome.Success -> outcome.value.missed
        is Outcome.Failure -> asked
    }.map { MissedCatalog(addon, it) }

/**
 * [results] with [again] (what the retried add-ons said, for the catalogs that were missed) joined in: their titles
 * ranked against those already shown as one more list, their lines refreshed, and what failed again kept in `missed`.
 */
internal fun withRetried(
    results: SearchState.Results,
    again: List<AddonResponse<SearchAnswer>>,
): SearchState.Results {
    val found = again.mapNotNull { (it.outcome as? Outcome.Success)?.value?.titles }
    val movies = mergeByRank(listOf(results.movies) + found, ContentType.Movie)
    val series = mergeByRank(listOf(results.series) + found, ContentType.Series)
    val answered = again.filter { it.outcome is Outcome.Success }.associate { it.addon.manifest.name to it.count() }
    return results.copy(
        movies = movies,
        series = series,
        top = topResult(results.query, movies, series),
        addons = results.addons.map { it.after(answered[it.addonName]) },
        missed =
            again.flatMap { response ->
                missedBy(
                    response.addon,
                    response.outcome,
                    results.missed.filter { it.addon == response.addon }.map { it.catalog },
                )
            },
    )
}

private fun AddonResponse<SearchAnswer>.count(): Int = (outcome as Outcome.Success).value.titles.size

private fun AddonSearch.after(more: Int?): AddonSearch =
    when {
        more == null -> this
        status is AddonSearchStatus.Found -> copy(status = AddonSearchStatus.Found(status.count + more))
        status == AddonSearchStatus.DidNotAnswer -> copy(status = AddonSearchStatus.Found(more))
        else -> this
    }

/**
 * The titles of [type] from every add-on, the best of each first: all the first results, then all the second ones. A
 * title two add-ons both list appears once, at its best rank.
 */
private fun mergeByRank(answers: List<List<MetaPreview>>, type: ContentType): List<MetaPreview> {
    val lists = answers.map { list -> list.filter { it.type == type } }
    val longest = lists.maxOfOrNull { it.size } ?: 0
    return (0 until longest).flatMap { rank -> lists.mapNotNull { it.getOrNull(rank) } }.distinctBy { it.id }
}

/** An exact match on the name beats the first result; otherwise the first movie, then the first series. */
private fun topResult(query: String, movies: List<MetaPreview>, series: List<MetaPreview>): MetaPreview? {
    val wanted = query.letters()
    return (movies + series).firstOrNull { it.name.letters() == wanted } ?: movies.firstOrNull() ?: series.firstOrNull()
}

private fun String.letters(): String = lowercase().filter { it.isLetterOrDigit() }

private fun linesOf(sources: List<Addon>, snapshot: AddonResponses<SearchAnswer>): List<AddonSearch> =
    sources
        .sortedByDescending { it.isAiostreams }
        .map { addon ->
            val status =
                when {
                    addon.searchCatalogs().isEmpty() -> AddonSearchStatus.CannotSearch
                    else ->
                        when (val outcome = snapshot.answered.firstOrNull { it.addon == addon }?.outcome) {
                            null -> AddonSearchStatus.Searching
                            is Outcome.Success -> AddonSearchStatus.Found(outcome.value.titles.size)
                            is Outcome.Failure -> AddonSearchStatus.DidNotAnswer
                        }
                }
            AddonSearch(addon.manifest.name, status)
        }
