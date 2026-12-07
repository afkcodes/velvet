package codes.afk.velvet.core.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

// Everything here is non-secret. Add-ons are named by AddonKey (a hash of the URL), never by the URL. Timestamps are
// epoch milliseconds and freshness is whole seconds. Cached payloads are JSON: a cache row that no longer decodes is
// dropped as a miss, so the schema never has to follow every change of the model.

@Entity(tableName = "manifests")
internal data class ManifestRow(@PrimaryKey val addonKey: String, val json: String, val fetchedAt: Long)

@Entity(tableName = "catalog_pages", primaryKeys = ["addonKey", "type", "catalogId", "skip"])
internal data class CatalogPageRow(
    val addonKey: String,
    val type: String,
    val catalogId: String,
    /** How many titles precede this page in the catalog: the value of the `skip` extra that fetched it. */
    val skip: Int,
    val itemCount: Int,
    val json: String,
    val fetchedAt: Long,
    val cacheMaxAge: Long?,
    val staleRevalidate: Long?,
    val staleError: Long?,
)

/**
 * A catalog page without its titles ([CatalogPageRow] but its JSON): which page it is, when it was fetched, and its
 * [version] (its rowid), which every write changes.
 */
internal data class CatalogPageHeader(
    val version: Long,
    val addonKey: String,
    val type: String,
    val catalogId: String,
    val skip: Int,
    val itemCount: Int,
    val fetchedAt: Long,
    val cacheMaxAge: Long?,
    val staleRevalidate: Long?,
    val staleError: Long?,
)

/** The meta that the first answering add-on gave; [addonKey] says which, so removing an add-on can drop its metas. */
@Entity(tableName = "metas", primaryKeys = ["type", "id"], indices = [Index("addonKey")])
internal data class MetaRow(
    val type: String,
    val id: String,
    val addonKey: String,
    val json: String,
    val fetchedAt: Long,
    val cacheMaxAge: Long?,
    val staleRevalidate: Long?,
    val staleError: Long?,
)

/** A watchlist entry: just what a card shows. The title's details come from the add-ons when it is opened. */
@Entity(tableName = "watchlist", primaryKeys = ["type", "id"], indices = [Index("addedAt")])
internal data class WatchlistRow(
    val type: String,
    val id: String,
    val name: String,
    val poster: String?,
    val addedAt: Long,
)

@Entity(tableName = "watch_progress", indices = [Index("titleId", "type", "updatedAt"), Index("updatedAt")])
internal data class ProgressRow(
    @PrimaryKey val videoId: String,
    val titleId: String,
    val type: String,
    val title: String,
    val poster: String?,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAt: Long,
)
