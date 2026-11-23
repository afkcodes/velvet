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

private const val TAG = "Catalogs"

internal class DefaultCatalogRepository
@Inject
constructor(
    private val addons: AddonRepository,
    private val client: AddonClient,
    private val store: CatalogStore,
    private val clock: Clock,
    private val logger: Logger,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
) : CatalogRepository {
    @OptIn(ExperimentalCoroutinesApi::class) // flatMapLatest
    override fun homeRows(): Flow<HomeRows> =
        addons.addons.map { it.homeSources() }.distinctUntilChanged().flatMapLatest { rowsOf(it) }

    override suspend fun loadMore(source: CatalogSource): Outcome<Int> {
        val addon = addons.addons.first().firstOrNull { it.key == source.catalog.addon }
        val definition =
            addon?.manifest?.catalogs?.firstOrNull {
                it.type == source.catalog.type && it.id == source.catalog.catalogId
            }
        return when {
            addon == null || definition == null -> Outcome.Failure(DomainError.NotFound)
            definition.extras.none { it.name == SKIP } -> Outcome.Success(0)
            else -> fetchNextPage(addon, definition, source.catalog)
        }
    }

    override suspend fun titlesInGenre(type: ContentType, genre: String): Outcome<List<MetaPreview>> {
        val found = addons.addons.first().genreCatalog(type, genre) ?: return Outcome.Failure(DomainError.NotFound)
        return client.catalog(found.addon, type, found.definition.id, mapOf(GENRE to found.genre)).map { it.value }
    }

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
    private fun rowsOf(sources: List<Source>): Flow<HomeRows> = channelFlow {
        val status = MutableStateFlow(RefreshStatus())
        val cached = store.observeAll().first()
        val due = sources.filter { it.needsRefresh(cached, clock.instant()) }
        status.value = RefreshStatus(due = due.mapTo(mutableSetOf()) { it.key })
        launch { due.mapParallel { refresh(it, status) } }
        combine(store.observeAll(), status) { pages, state -> assemble(sources, pages, state, clock.instant()) }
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
