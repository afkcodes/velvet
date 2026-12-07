package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.AddonClient
import codes.afk.velvet.core.common.DefaultDispatcher
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Logger
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.common.flatMap
import codes.afk.velvet.core.common.map
import codes.afk.velvet.core.common.traced
import codes.afk.velvet.core.common.tracedAsync
import codes.afk.velvet.core.database.CatalogStore
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.AddonKey
import codes.afk.velvet.core.model.Cached
import codes.afk.velvet.core.model.CatalogDefinition
import codes.afk.velvet.core.model.CatalogKey
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.model.key
import java.time.Clock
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
import kotlinx.coroutines.flow.stateIn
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
    override fun homeRows(near: Flow<List<CatalogKey>>): Flow<HomeRows> =
        combine(addons.addons.map { it.homeSources() }.distinctUntilChanged(), network.isOnline) { sources, online ->
                sources to online
            }
            .distinctUntilChanged()
            .flatMapLatest { (sources, online) -> rowsOf(sources, online, near) }

    override fun cachedPosters(limit: Int): Flow<List<String>> =
        combine(addons.addons.map { it.homeSources() }.distinctUntilChanged(), store.observeAll()) { sources, pages ->
                postersOf(sources, pages, limit)
            }
            .distinctUntilChanged()
            .flowOn(defaultDispatcher)

    override suspend fun cacheFirstPage(addon: AddonKey) {
        val source = addons.addons.first().homeSources().firstOrNull { it.addon.key == addon } ?: return
        if (!network.isOnline.first() || store.firstPage(source.key) != null) return
        val fetchedAt = clock.instant()
        val outcome =
            client.catalog(source.addon, source.definition.type, source.definition.id).flatMap { page ->
                storage { store.replaceCatalog(source.key, Cached(page.value, fetchedAt, page.freshness)) }
            }
        if (outcome is Outcome.Failure) {
            logger.warn(TAG, "${source.shown.catalogName} of ${source.shown.addonName} failed: ${outcome.error}")
        }
    }

    override suspend fun loadMore(source: CatalogSource): Outcome<Int> {
        val (addon, definition) = addons.find(source.catalog) ?: return Outcome.Failure(DomainError.NotFound)
        return if (definition.extras.none { it.name == SKIP }) Outcome.Success(0)
        else fetchNextPage(addon, definition, source.catalog)
    }

    override suspend fun info(catalog: CatalogKey): CatalogInfo? =
        addons.find(catalog)?.let { (addon, definition) ->
            val genre = definition.extras.firstOrNull { it.name == GENRE }
            CatalogInfo(
                source = CatalogSource(catalog, addon.manifest.name, definition.name),
                genres = genre?.options.orEmpty(),
                genreRequired = genre?.isRequired == true,
                canPage = definition.extras.any { it.name == SKIP },
            )
        }

    override suspend fun page(catalog: CatalogKey, genre: String?, skip: Int): Outcome<List<MetaPreview>> {
        val (addon, definition) = addons.find(catalog) ?: return Outcome.Failure(DomainError.NotFound)
        val extras = buildMap {
            genre?.let { put(GENRE, it) }
            if (skip > 0) put(SKIP, skip.toString())
        }
        return client.catalog(addon, definition.type, definition.id, extras).map { it.value }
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
     * The cache first, every row at once, then the refresh of each due catalog near the viewer as it lands: the rows
     * are the cache seen through [RefreshStatus]. The database is the single source; refreshing only writes to it.
     */
    private fun rowsOf(sources: List<Source>, online: Boolean, near: Flow<List<CatalogKey>>): Flow<HomeRows> =
        channelFlow {
            val status = MutableStateFlow(RefreshStatus())
            val pages = store.observeAll().stateIn(this)
            val wanted = near.stateIn(this)
            // Offline nothing is asked: what is remembered is shown as it is, and coming back online starts again.
            if (online) {
                launch {
                    refreshNear(sources, wanted, { it.needsRefresh(pages.value, clock.instant()) }) { source ->
                        status.update { it.copy(due = it.due + source.key) }
                        refresh(source, status)
                    }
                }
            }
            val memo = RowMemo()
            combine(pages, status, wanted) { cached, state, nearKeys ->
                    traced({ "catalog.rows n=${sources.size}" }) {
                        assemble(sources, cached, state, clock.instant(), !online, nearKeys.toSet(), memo)
                    }
                }
                .distinctUntilChanged()
                .conflate()
                .collect { send(it) }
        }
        .flowOn(defaultDispatcher)

    /** Asks [source]'s add-on for its first page and writes it; traced as `catalog.refresh`. */
    private suspend fun refresh(source: Source, status: MutableStateFlow<RefreshStatus>) {
        val fetchedAt = clock.instant()
        val outcome =
            tracedAsync("catalog.refresh") {
                client.catalog(source.addon, source.definition.type, source.definition.id).flatMap { page ->
                    storage { store.replaceCatalog(source.key, Cached(page.value, fetchedAt, page.freshness)) }
                }
            }
        when (outcome) {
            is Outcome.Success -> status.update { it.copy(written = it.written + (source.key to fetchedAt)) }
            is Outcome.Failure -> {
                logger.warn(TAG, "${source.shown.catalogName} of ${source.shown.addonName} failed: ${outcome.error}")
                status.update { it.copy(failures = it.failures + (source.key to outcome.error)) }
            }
        }
    }
}
