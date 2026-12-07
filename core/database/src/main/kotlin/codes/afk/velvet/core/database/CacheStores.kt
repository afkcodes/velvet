package codes.afk.velvet.core.database

import codes.afk.velvet.core.common.traced
import codes.afk.velvet.core.common.tracedAsync
import codes.afk.velvet.core.model.AddonKey
import codes.afk.velvet.core.model.AddonManifest
import codes.afk.velvet.core.model.CacheFreshness
import codes.afk.velvet.core.model.Cached
import codes.afk.velvet.core.model.CatalogKey
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaPreview
import java.time.Instant
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

private fun Duration?.toSeconds(): Long? = this?.inWholeSeconds

private fun Long?.toDuration(): Duration? = this?.seconds

/** The manifests of the installed add-ons, kept so the add-on list and catalog rows show without a network call. */
public class ManifestStore internal constructor(private val dao: ManifestDao) {
    /** Every cached manifest by add-on, re-emitted whenever one changes. */
    public fun observeAll(): Flow<Map<AddonKey, Cached<AddonManifest>>> =
        dao.observeAll().map { rows ->
            traced({ "db.manifests.decode n=${rows.size}" }) {
                buildMap {
                    for (row in rows) {
                        val manifest = decodeOrNull(ManifestPayload.serializer(), row.json)?.toModel() ?: continue
                        put(
                            AddonKey(row.addonKey),
                            Cached(manifest, Instant.ofEpochMilli(row.fetchedAt), CacheFreshness.Unspecified),
                        )
                    }
                }
            }
        }

    /** Stores [manifest] for [addon], replacing the previous one. Manifests carry no freshness of their own. */
    public suspend fun put(addon: AddonKey, manifest: AddonManifest, fetchedAt: Instant) {
        val json = encode(ManifestPayload.serializer(), manifest.toPayload())
        dao.upsert(ManifestRow(addon.value, json, fetchedAt.toEpochMilli()))
    }

    internal suspend fun remove(addon: AddonKey) {
        dao.delete(addon.value)
    }
}

/** A cached catalog page and where it sits in its catalog. */
public data class CachedCatalogPage(val catalog: CatalogKey, val skip: Int, val page: Cached<List<MetaPreview>>)

/** Catalog pages, grouped by catalog in page order. Everything is paged by the add-on's `skip` extra. */
public class CatalogStore internal constructor(private val dao: CatalogPageDao) {
    /**
     * Every cached page of every catalog, grouped by catalog and in page order, re-emitted whenever one changes. Each
     * collection reads and decodes a page once while it stays as it was: when one catalog is written, only its pages
     * are read again, and every other page is the very same object as before. Traced as `db.catalog.pages` with the
     * number of pages, each page read anew as `db.catalog.read` and `db.catalog.decode`.
     */
    public fun observeAll(): Flow<List<CachedCatalogPage>> = flow {
        var decoded = emptyMap<CatalogPageHeader, CachedCatalogPage>()
        dao.observeHeaders().collect { headers ->
            val next =
                tracedAsync({ "db.catalog.pages n=${headers.size}" }) {
                    HashMap<CatalogPageHeader, CachedCatalogPage>(headers.size).also { next ->
                        for (header in headers) (decoded[header] ?: read(header))?.let { next[header] = it }
                    }
                }
            decoded = next
            emit(headers.mapNotNull(next::get))
        }
    }

    /** The cached first page of [catalog], or null when none is stored (or it cannot be read). */
    public suspend fun firstPage(catalog: CatalogKey): Cached<List<MetaPreview>>? =
        tracedAsync("db.catalog.firstPage") {
                dao.firstPage(catalog.addon.value, catalog.type.value, catalog.catalogId)
            }
            ?.toPage()
            ?.page

    /** How many titles of [catalog] are cached, which is the `skip` of the next page. */
    public suspend fun itemCount(catalog: CatalogKey): Int =
        dao.itemCount(catalog.addon.value, catalog.type.value, catalog.catalogId)

    /** Stores the first page of [catalog] and forgets its later pages, which a refreshed first page makes stale. */
    public suspend fun replaceCatalog(catalog: CatalogKey, page: Cached<List<MetaPreview>>) {
        val row = page.toRow(catalog, skip = 0)
        tracedAsync("db.catalog.write") { dao.replaceCatalog(row) }
    }

    internal suspend fun removeAddon(addon: AddonKey) {
        dao.deleteAddon(addon.value)
    }

    /** Stores the page of [catalog] that starts after [skip] titles. */
    public suspend fun putPage(catalog: CatalogKey, skip: Int, page: Cached<List<MetaPreview>>) {
        val row = page.toRow(catalog, skip)
        tracedAsync("db.catalog.write") { dao.upsert(row) }
    }

    private fun Cached<List<MetaPreview>>.toRow(catalog: CatalogKey, skip: Int) =
        CatalogPageRow(
            addonKey = catalog.addon.value,
            type = catalog.type.value,
            catalogId = catalog.catalogId,
            skip = skip,
            itemCount = value.size,
            json =
                traced({ "db.catalog.encode n=${value.size}" }) {
                    encode(previewsSerializer(), value.map { it.toPayload() })
                },
            fetchedAt = fetchedAt.toEpochMilli(),
            cacheMaxAge = freshness.maxAge.toSeconds(),
            staleRevalidate = freshness.staleRevalidate.toSeconds(),
            staleError = freshness.staleError.toSeconds(),
        )

    /**
     * The page [header] names, or null when it was written again meanwhile (the next emission has it) or is unreadable.
     */
    private suspend fun read(header: CatalogPageHeader): CachedCatalogPage? =
        tracedAsync("db.catalog.read") { dao.json(header.version) }?.let { json -> pageOf(header, json) }

    private fun CatalogPageRow.toPage(): CachedCatalogPage? =
        pageOf(
            CatalogPageHeader(
                UNOBSERVED,
                addonKey,
                type,
                catalogId,
                skip,
                itemCount,
                fetchedAt,
                cacheMaxAge,
                staleRevalidate,
                staleError,
            ),
            json,
        )

    private fun pageOf(header: CatalogPageHeader, json: String): CachedCatalogPage? =
        traced({ "db.catalog.decode chars=${json.length}" }) {
            with(header) {
                val items = decodeOrNull(previewsSerializer(), json)?.map { it.toModel() } ?: return null
                val freshness =
                    CacheFreshness(cacheMaxAge.toDuration(), staleRevalidate.toDuration(), staleError.toDuration())
                CachedCatalogPage(
                    CatalogKey(AddonKey(addonKey), ContentType(type), catalogId),
                    skip,
                    Cached(items, Instant.ofEpochMilli(fetchedAt), freshness),
                )
            }
        }
}

/**
 * The detail of titles, so opening one again shows at once. Each is kept as its add-on wrote it (the JSON object
 * `:core:addons` cuts from the answer, with only the members Velvet reads), so a card can read what it shows without
 * the episodes and a title's page all of it; nothing here decodes it.
 */
public class MetaStore internal constructor(private val dao: MetaDao) {
    /**
     * The cached detail of title [id] as its add-on wrote it, or null when none is stored. A row an older Velvet wrote
     * in a form of its own is none: the title is fetched again.
     */
    public suspend fun get(type: ContentType, id: String): Cached<String>? {
        val row = tracedAsync("db.meta.get") { dao.get(type.value, id) }?.takeIf { it.json.startsWith(META_FORMAT) }
        if (row == null) return null
        val freshness =
            CacheFreshness(row.cacheMaxAge.toDuration(), row.staleRevalidate.toDuration(), row.staleError.toDuration())
        return Cached(row.json, Instant.ofEpochMilli(row.fetchedAt), freshness)
    }

    internal suspend fun removeAddon(addon: AddonKey) {
        dao.deleteAddon(addon.value)
    }

    /** Stores [meta], the JSON object of title [id]'s detail as [addon] wrote it. */
    public suspend fun put(addon: AddonKey, type: ContentType, id: String, meta: Cached<String>) {
        val row =
            MetaRow(
                type = type.value,
                id = id,
                addonKey = addon.value,
                json = tagged(meta.value),
                fetchedAt = meta.fetchedAt.toEpochMilli(),
                cacheMaxAge = meta.freshness.maxAge.toSeconds(),
                staleRevalidate = meta.freshness.staleRevalidate.toSeconds(),
                staleError = meta.freshness.staleError.toSeconds(),
            )
        tracedAsync("db.meta.put") { dao.upsert(row) }
    }
}

/**
 * The first member of every meta row, saying which form it is in. Rows from before metas were kept as their add-on
 * wrote them lack it, and read as missing. A reader of the detail skips a member it doesn't know.
 */
private const val META_FORMAT = "{\"velvetMeta\":2"

/** The JSON object [meta] with [META_FORMAT] as its first member. */
/** The version of a page read on its own, outside an observation: it is never compared. */
private const val UNOBSERVED = -1L

private fun tagged(meta: String): String =
    if (meta == "{}") "$META_FORMAT}" else "$META_FORMAT," + meta.removePrefix("{")
