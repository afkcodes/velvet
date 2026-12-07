package codes.afk.velvet.core.data

import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.database.CachedCatalogPage
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.Cached
import codes.afk.velvet.core.model.CatalogDefinition
import codes.afk.velvet.core.model.CatalogKey
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.key
import java.time.Instant
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore

internal const val SKIP = "skip"
internal const val GENRE = "genre"

/** A catalog of an installed add-on that the home screen shows. */
internal data class Source(val addon: Addon, val definition: CatalogDefinition) {
    val key = CatalogKey(addon.key, definition.type, definition.id)
    val shown = CatalogSource(key, addon.manifest.name, definition.name)
    val pages = definition.extras.any { it.name == SKIP }
}

/**
 * Every catalog the home screen shows: in add-on order, leaving out those that can't be fetched without an argument.
 */
internal fun List<Addon>.homeSources(): List<Source> = flatMap { addon ->
    addon.manifest.catalogs.filter { catalog -> catalog.extras.none { it.isRequired } }.map { Source(addon, it) }
}

/**
 * The first catalog of [type], in add-on order, that offers [genre] through its `genre` extra (a free-text extra, or
 * one whose options list the genre, in any case) and needs no other extra; with the genre spelled as the catalog lists
 * it.
 */
internal fun List<Addon>.genreCatalog(type: ContentType, genre: String): GenreCatalog? =
    asSequence()
        .flatMap { addon -> addon.manifest.catalogs.asSequence().map { addon to it } }
        .filter { (_, catalog) -> catalog.type == type && catalog.extras.none { it.isRequired && it.name != GENRE } }
        .firstNotNullOfOrNull { (addon, catalog) ->
            val extra = catalog.extras.firstOrNull { it.name == GENRE } ?: return@firstNotNullOfOrNull null
            val spelled = if (extra.options.isEmpty()) genre else extra.options.firstOrNull { it.equals(genre, true) }
            spelled?.let { GenreCatalog(addon, catalog, it) }
        }

/** A catalog that lists the titles of one genre, and the genre as it takes it. */
internal data class GenreCatalog(val addon: Addon, val definition: CatalogDefinition, val genre: String)

/**
 * What one collection of the home rows knows about its own refreshing: the catalogs it has started to refresh ([due]),
 * which failed, and which were written (and when). A written catalog counts as refreshing until the database's own
 * change notification has delivered that very write, so "done" is never announced next to the old rows.
 */
internal data class RefreshStatus(
    val due: Set<CatalogKey> = emptySet(),
    val failures: Map<CatalogKey, DomainError> = emptyMap(),
    val written: Map<CatalogKey, Instant> = emptyMap(),
) {
    fun isPending(catalog: CatalogKey, firstPage: Cached<*>?): Boolean =
        catalog in due && catalog !in failures && !landed(catalog, firstPage)

    /** Whether [catalog] was written by this collection and [firstPage] is that write. */
    fun landed(catalog: CatalogKey, firstPage: Cached<*>?): Boolean {
        val writtenAt = written[catalog]
        return writtenAt != null && firstPage?.fetchedAt == writtenAt
    }
}

/**
 * The home screen's state: the cache of [sources] seen through what [status] says about this collection's refreshing. A
 * catalog [near] the viewer whose cache is due counts as refreshing before its request has gone out. [memo] keeps the
 * rows of catalogs whose pages did not change.
 */
internal fun assemble(
    sources: List<Source>,
    pages: List<CachedCatalogPage>,
    status: RefreshStatus,
    now: Instant,
    offline: Boolean = false,
    near: Set<CatalogKey> = emptySet(),
    memo: RowMemo = RowMemo(),
): HomeRows {
    val byCatalog = pages.groupBy { it.catalog }
    val first = { source: Source -> byCatalog[source.key]?.firstOrNull { it.skip == 0 }?.page }
    return HomeRows(
        rows =
            sources.mapNotNull { source ->
                val own = byCatalog[source.key].orEmpty()
                memo.rowOf(source, own, rowState(source, own, status, now, offline))
            },
        failures =
            sources.mapNotNull { source -> status.failures[source.key]?.let { CatalogFailure(source.shown, it) } },
        isRefreshing =
            sources.any { source ->
                status.isPending(source.key, first(source)) ||
                    (!offline && source.key in near && source.key !in status.due && first(source).isDue(now))
            },
        isOffline = offline,
    )
}

/** What a catalog's row is: its titles, a row waiting for them, or none at all. */
internal enum class RowState {
    Shown,
    Waiting,
    None,
}

/**
 * The rows assembled last, by catalog, with the pages each was made from: a catalog whose pages are the very same (the
 * store hands an unchanged page over again as the same object) keeps its very row, which nothing downstream need read
 * again. One collection of the rows has one.
 */
internal class RowMemo {
    private val made = HashMap<CatalogKey, Made>()

    fun rowOf(source: Source, pages: List<CachedCatalogPage>, state: RowState): CatalogRow? {
        val last = made[source.key]
        if (last != null && last.state == state && last.pages.isSameAs(pages)) return last.row
        val row =
            when (state) {
                RowState.Shown ->
                    CatalogRow(
                        source.shown,
                        pages.flatMap { it.page.value }.distinctBy { it.id },
                        canLoadMore = source.pages && pages.last().page.value.isNotEmpty(),
                    )
                RowState.Waiting -> CatalogRow(source.shown, emptyList(), canLoadMore = false, isWaiting = true)
                RowState.None -> null
            }
        made[source.key] = Made(pages, state, row)
        return row
    }

    private class Made(val pages: List<CachedCatalogPage>, val state: RowState, val row: CatalogRow?)

    private fun List<CachedCatalogPage>.isSameAs(other: List<CachedCatalogPage>): Boolean =
        size == other.size && indices.all { this[it] === other[it] }
}

/** Whether this cached first page needs a refresh at [now]: none at all, or no longer fresh. */
private fun Cached<*>?.isDue(now: Instant): Boolean =
    this == null || state(now, CacheDefaults.Catalog) != CacheState.Fresh

/** The installed, switched-on add-on and catalog that [catalog] names. */
internal suspend fun AddonRepository.find(catalog: CatalogKey): Pair<Addon, CatalogDefinition>? {
    val addon = addons.first().firstOrNull { it.key == catalog.addon } ?: return null
    val definition = addon.manifest.catalogs.firstOrNull { it.type == catalog.type && it.id == catalog.catalogId }
    return definition?.let { addon to it }
}

/** Whether [this] catalog has no usable fresh first page in [cached] at [now]. */
internal fun Source.needsRefresh(cached: List<CachedCatalogPage>, now: Instant): Boolean =
    cached.firstOrNull { it.catalog == key && it.skip == 0 }?.page.isDue(now)

/** The first [limit] different posters of the cached first pages of [sources], in the order Home shows them. */
internal fun postersOf(sources: List<Source>, pages: List<CachedCatalogPage>, limit: Int): List<String> {
    val firstPages = pages.filter { it.skip == 0 }.associateBy { it.catalog }
    return sources
        .asSequence()
        .flatMap { source -> firstPages[source.key]?.page?.value.orEmpty() }
        .mapNotNull { it.poster }
        .distinct()
        .take(limit)
        .toList()
}

/**
 * What the row of [source] is from its cached [pages]. Its titles are shown unless there are none, or they are too old
 * to show without a refresh (unless that refresh failed within `staleError`, or the device is [offline], when whatever
 * is remembered is shown). Without a first page, or with one too old to show, the row waits for its titles while they
 * can still come (online, not failed, not just written empty); a catalog that answered with nothing has no row.
 */
private fun rowState(
    source: Source,
    pages: List<CachedCatalogPage>,
    status: RefreshStatus,
    now: Instant,
    offline: Boolean,
): RowState {
    val first = pages.firstOrNull { it.skip == 0 }?.page
    val failed = source.key in status.failures
    val expired = first != null && first.state(now, CacheDefaults.Catalog) == CacheState.Expired
    val canCome = !offline && !failed && !status.landed(source.key, first)
    return when {
        first.isShowable(now, offline, failed) && pages.any { it.page.value.isNotEmpty() } -> RowState.Shown
        canCome && (first == null || expired) -> RowState.Waiting
        else -> RowState.None
    }
}

/**
 * Whether this first page may be shown at [now]: unless it is too old to show without a refresh (and that refresh did
 * not fail within `staleError`); [offline], whatever is remembered is shown.
 */
private fun Cached<*>?.isShowable(now: Instant, offline: Boolean, failed: Boolean): Boolean =
    this != null &&
        (offline ||
            state(now, CacheDefaults.Catalog) != CacheState.Expired ||
            (failed && usableOnError(now, CacheDefaults.Catalog)))

/**
 * Refreshes ([refresh]) the catalogs of [sources] [near] the viewer that are [due], at most [MAX_CATALOGS_REFRESHING]
 * at a time and each once: a free slot takes the nearest catalog due at that moment, so the rows by focus always go
 * next and one far from it is never asked about. It runs until it is cancelled.
 */
internal suspend fun refreshNear(
    sources: List<Source>,
    near: StateFlow<List<CatalogKey>>,
    due: (Source) -> Boolean,
    refresh: suspend (Source) -> Unit,
): Unit = coroutineScope {
    val bySource = sources.associateBy { it.key }
    val started = HashSet<CatalogKey>()
    val slots = Semaphore(MAX_CATALOGS_REFRESHING)
    while (true) {
        slots.acquire()
        val next =
            near
                .map { keys ->
                    keys.firstNotNullOfOrNull { key -> bySource[key]?.takeIf { key !in started && due(it) } }
                }
                .filterNotNull()
                .first()
        started += next.key
        launch {
            try {
                refresh(next)
            } finally {
                slots.release()
            }
        }
    }
}
