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
import kotlinx.coroutines.flow.first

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
 * What one collection of the home rows knows about its own refreshing: the catalogs that were stale when it started,
 * which failed, and which were written (and when). A written catalog counts as refreshing until the database's own
 * change notification has delivered that very write, so "done" is never announced next to the old rows.
 */
internal data class RefreshStatus(
    val due: Set<CatalogKey> = emptySet(),
    val failures: Map<CatalogKey, DomainError> = emptyMap(),
    val written: Map<CatalogKey, Instant> = emptyMap(),
) {
    fun isPending(catalog: CatalogKey, firstPage: Cached<*>?): Boolean {
        val writtenAt = written[catalog]
        val landed = writtenAt != null && firstPage?.fetchedAt == writtenAt
        return catalog in due && catalog !in failures && !landed
    }
}

/** The home screen's state: the cache of [sources] seen through what [status] says about this session's refreshing. */
internal fun assemble(
    sources: List<Source>,
    pages: List<CachedCatalogPage>,
    status: RefreshStatus,
    now: Instant,
    offline: Boolean = false,
): HomeRows {
    val byCatalog = pages.groupBy { it.catalog }.mapValues { (_, list) -> list.sortedBy { it.skip } }
    return HomeRows(
        rows = sources.mapNotNull { rowOf(it, byCatalog[it.key].orEmpty(), status, now, offline) },
        failures =
            sources.mapNotNull { source -> status.failures[source.key]?.let { CatalogFailure(source.shown, it) } },
        isRefreshing =
            sources.any { source ->
                status.isPending(source.key, byCatalog[source.key]?.firstOrNull { it.skip == 0 }?.page)
            },
        isOffline = offline,
    )
}

/** The installed, switched-on add-on and catalog that [catalog] names. */
internal suspend fun AddonRepository.find(catalog: CatalogKey): Pair<Addon, CatalogDefinition>? {
    val addon = addons.first().firstOrNull { it.key == catalog.addon } ?: return null
    val definition = addon.manifest.catalogs.firstOrNull { it.type == catalog.type && it.id == catalog.catalogId }
    return definition?.let { addon to it }
}

/** Whether [this] catalog has no usable fresh first page in [cached] at [now]. */
internal fun Source.needsRefresh(cached: List<CachedCatalogPage>, now: Instant): Boolean {
    val first = cached.firstOrNull { it.catalog == key && it.skip == 0 }
    return first == null || first.page.state(now, CacheDefaults.Catalog) != CacheState.Fresh
}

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
 * The row for [source] from its cached [pages], or null when there is nothing to show: no first page, titles that are
 * too old to show without a refresh (unless that refresh failed within `staleError`, or the device is [offline], when
 * whatever is remembered is shown), or an empty catalog.
 */
private fun rowOf(
    source: Source,
    pages: List<CachedCatalogPage>,
    status: RefreshStatus,
    now: Instant,
    offline: Boolean,
): CatalogRow? {
    val first = pages.firstOrNull { it.skip == 0 }?.page
    val items = pages.flatMap { it.page.value }.distinctBy { it.id }
    val showable =
        first != null &&
            (offline ||
                first.state(now, CacheDefaults.Catalog) != CacheState.Expired ||
                (source.key in status.failures && first.usableOnError(now, CacheDefaults.Catalog)))
    return if (showable && items.isNotEmpty()) {
        CatalogRow(source.shown, items, canLoadMore = source.pages && pages.last().page.value.isNotEmpty())
    } else {
        null
    }
}
