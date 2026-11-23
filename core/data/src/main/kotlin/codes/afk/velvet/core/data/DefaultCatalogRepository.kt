package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.AddonClient
import codes.afk.velvet.core.common.DefaultDispatcher
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Logger
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.common.flatMap
import codes.afk.velvet.core.common.map
import codes.afk.velvet.core.database.CachedCatalogPage
import codes.afk.velvet.core.database.CatalogStore
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.Cached
import codes.afk.velvet.core.model.CatalogDefinition
import codes.afk.velvet.core.model.CatalogKey
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.model.key
import java.time.Clock
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "Catalogs"

internal class DefaultCatalogRepository
@Inject
constructor(
    private val addons: AddonRepository,
    private val network: NetworkMonitor,
    private val client: AddonClient,
    private val store: CatalogStore,
    private val clock: Clock,
    private val logger: Logger,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
) : CatalogRepository {
    /** Search's Browse, kept apart: it reads the same add-ons and keeps its pages in the same cache. */
    private val browsing = GenreBrowsing(addons, network, client, store, clock)

    @OptIn(ExperimentalCoroutinesApi::class) // flatMapLatest
    override fun homeRows(): Flow<HomeRows> =
        combine(addons.addons.map { it.homeSources() }.distinctUntilChanged(), network.isOnline) { sources, online ->
                sources to online
            }
            .distinctUntilChanged()
            .flatMapLatest { (sources, online) -> rowsOf(sources, online) }

    override suspend fun loadMore(source: CatalogSource): Outcome<Int> {
        val (addon, definition) = find(source.catalog) ?: return Outcome.Failure(DomainError.NotFound)
        return if (definition.extras.none { it.name == SKIP }) Outcome.Success(0)
        else fetchNextPage(addon, definition, source.catalog)
    }

    override suspend fun info(catalog: CatalogKey): CatalogInfo? =
        find(catalog)?.let { (addon, definition) ->
            val genre = definition.extras.firstOrNull { it.name == GENRE }
            CatalogInfo(
                source = CatalogSource(catalog, addon.manifest.name, definition.name),
                genres = genre?.options.orEmpty(),
                genreRequired = genre?.isRequired == true,
                canPage = definition.extras.any { it.name == SKIP },
            )
        }

    override suspend fun page(catalog: CatalogKey, genre: String?, skip: Int): Outcome<List<MetaPreview>> {
        val (addon, definition) = find(catalog) ?: return Outcome.Failure(DomainError.NotFound)
        val extras = buildMap {
            genre?.let { put(GENRE, it) }
            if (skip > 0) put(SKIP, skip.toString())
        }
        return client.catalog(addon, definition.type, definition.id, extras).map { it.value }
    }

    /** The installed, switched-on add-on and catalog that [catalog] names. */
    private suspend fun find(catalog: CatalogKey): Pair<Addon, CatalogDefinition>? {
        val addon = addons.addons.first().firstOrNull { it.key == catalog.addon } ?: return null
        val definition = addon.manifest.catalogs.firstOrNull { it.type == catalog.type && it.id == catalog.catalogId }
        return definition?.let { addon to it }
    }

    override suspend fun titlesInGenre(type: ContentType, genre: String): Outcome<GenreTitles> {
        val found = addons.addons.first().genreCatalog(type, genre) ?: return Outcome.Failure(DomainError.NotFound)
        val catalog = CatalogKey(found.addon.key, type, found.definition.id)
        return client.catalog(found.addon, type, found.definition.id, mapOf(GENRE to found.genre)).map {
            GenreTitles(catalog, found.genre, it.value)
        }
    }

    override suspend fun browse(): Browse? = withContext(defaultDispatcher) { browsing.browse() }

    private suspend fun fetchNextPage(addon: Addon, definition: CatalogDefinition, catalog: CatalogKey): Outcome<Int> =
        storageOutcome {
            val skip = store.itemCount(catalog)
            client.catalog(addon, definition.type, definition.id, mapOf(SKIP to skip.toString())).flatMap { page ->
                storage {
                    store.putPage(catalog, skip, Cached(page.value, clock.instant(), page.freshness))
                    page.value.size
                }
            }
        }

    /**
     * The cache first, then each stale catalog's refresh as it lands: the rows are the cache seen through
     * [RefreshStatus]. The database is the single source; refreshing only writes to it.
     */
    private fun rowsOf(sources: List<Source>, online: Boolean): Flow<HomeRows> = channelFlow {
        val status = MutableStateFlow(RefreshStatus())
        val cached = store.observeAll().first()
        // Offline nothing is asked: what is remembered is shown as it is, and coming back online starts this again.
        val due = if (online) sources.filter { it.needsRefresh(cached, clock.instant()) } else emptyList()
        status.value = RefreshStatus(due = due.mapTo(mutableSetOf()) { it.key })
        launch { due.mapParallel { refresh(it, status) } }
        combine(store.observeAll(), status) { pages, state ->
                assemble(sources, pages, state, clock.instant(), offline = !online)
            }
            .distinctUntilChanged()
            .conflate()
            .collect { send(it) }
    }
        .flowOn(defaultDispatcher)

    private suspend fun refresh(source: Source, status: MutableStateFlow<RefreshStatus>) {
        val fetchedAt = clock.instant()
        val outcome =
            client.catalog(source.addon, source.definition.type, source.definition.id).flatMap { page ->
                storage { store.replaceCatalog(source.key, Cached(page.value, fetchedAt, page.freshness)) }
            }
        when (outcome) {
            is Outcome.Success -> status.update { it.copy(written = it.written + (source.key to fetchedAt)) }
            is Outcome.Failure -> {
                logger.warn(TAG, "${source.shown.catalogName} of ${source.shown.addonName} failed: ${outcome.error}")
                status.update { it.copy(failures = it.failures + (source.key to outcome.error)) }
            }
        }
    }

    private fun Source.needsRefresh(cached: List<CachedCatalogPage>, now: Instant): Boolean {
        val first = cached.firstOrNull { it.catalog == key && it.skip == 0 }
        return first == null || first.page.state(now, CacheDefaults.Catalog) != CacheState.Fresh
    }
}
