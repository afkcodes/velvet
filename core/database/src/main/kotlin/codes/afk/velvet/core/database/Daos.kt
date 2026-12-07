package codes.afk.velvet.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
internal interface ManifestDao {
    @Query("SELECT * FROM manifests") fun observeAll(): Flow<List<ManifestRow>>

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(row: ManifestRow)

    @Query("DELETE FROM manifests WHERE addonKey = :addonKey") suspend fun delete(addonKey: String)
}

@Dao
internal abstract class CatalogPageDao {
    /**
     * Every page without its titles, re-emitted whenever one changes: what says which pages to read again. A page's
     * `rowid` is its version: every write of a page inserts it anew ([upsert] replaces), with a rowid never used
     * before.
     */
    @Query(
        "SELECT rowid AS version, addonKey, type, catalogId, skip, itemCount, fetchedAt, cacheMaxAge, " +
            "staleRevalidate, staleError FROM catalog_pages ORDER BY addonKey, type, catalogId, skip"
    )
    abstract fun observeHeaders(): Flow<List<CatalogPageHeader>>

    /** The titles of the page at [version], or null when it is gone or was written again since. */
    @Query("SELECT json FROM catalog_pages WHERE rowid = :version") abstract suspend fun json(version: Long): String?

    @Query(
        "SELECT COALESCE(SUM(itemCount), 0) FROM catalog_pages " +
            "WHERE addonKey = :addonKey AND type = :type AND catalogId = :catalogId"
    )
    abstract suspend fun itemCount(addonKey: String, type: String, catalogId: String): Int

    @Query(
        "SELECT * FROM catalog_pages " +
            "WHERE addonKey = :addonKey AND type = :type AND catalogId = :catalogId AND skip = 0"
    )
    abstract suspend fun firstPage(addonKey: String, type: String, catalogId: String): CatalogPageRow?

    @Insert(onConflict = OnConflictStrategy.REPLACE) abstract suspend fun upsert(row: CatalogPageRow)

    @Query(
        "DELETE FROM catalog_pages WHERE addonKey = :addonKey AND type = :type AND catalogId = :catalogId AND skip > 0"
    )
    abstract suspend fun deleteLaterPages(addonKey: String, type: String, catalogId: String)

    @Query("DELETE FROM catalog_pages WHERE addonKey = :addonKey") abstract suspend fun deleteAddon(addonKey: String)

    /**
     * A fresh first page makes every later page stale (titles shift), so they go in the same transaction. The first
     * page replaces the old one before anything is deleted, so it is inserted with a rowid above every other: a new
     * version ([observeHeaders]).
     */
    @Transaction
    open suspend fun replaceCatalog(row: CatalogPageRow) {
        upsert(row)
        deleteLaterPages(row.addonKey, row.type, row.catalogId)
    }
}

@Dao
internal interface MetaDao {
    @Query("SELECT * FROM metas WHERE type = :type AND id = :id") suspend fun get(type: String, id: String): MetaRow?

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(row: MetaRow)

    @Query("DELETE FROM metas WHERE addonKey = :addonKey") suspend fun deleteAddon(addonKey: String)
}

@Dao
internal interface WatchlistDao {
    @Query("SELECT * FROM watchlist ORDER BY addedAt DESC, id") fun observeAll(): Flow<List<WatchlistRow>>

    @Query("SELECT EXISTS(SELECT 1 FROM watchlist WHERE type = :type AND id = :id)")
    fun observeIsOnWatchlist(type: String, id: String): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(row: WatchlistRow)

    @Query("DELETE FROM watchlist WHERE type = :type AND id = :id") suspend fun delete(type: String, id: String)
}

@Dao
internal interface ProgressDao {
    @Query("SELECT * FROM watch_progress WHERE videoId = :videoId") fun observe(videoId: String): Flow<ProgressRow?>

    /** Every video of one title the user has played (the episodes of a series, or the movie itself). */
    @Query("SELECT * FROM watch_progress WHERE titleId = :titleId AND type = :type")
    fun observeTitle(titleId: String, type: String): Flow<List<ProgressRow>>

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(row: ProgressRow)

    @Query("DELETE FROM watch_progress WHERE videoId = :videoId") suspend fun delete(videoId: String)

    @Query(
        "SELECT * FROM watch_progress WHERE type = :type AND titleId = :titleId " +
            "ORDER BY updatedAt DESC, videoId DESC LIMIT 1"
    )
    fun observeLatestOf(type: String, titleId: String): Flow<ProgressRow?>

    /**
     * The latest video of each title, newest first, leaving out the ones watched to the end (at least [finishedPercent]
     * of the duration). A title whose latest video is finished is finished, even when an older episode is not. Ties on
     * time are broken by video id so the answer is stable. SQLite on Android 9 has no window functions, hence the
     * anti-join.
     */
    @Query("SELECT * FROM watch_progress AS p WHERE $LATEST AND $UNFINISHED ORDER BY p.updatedAt DESC LIMIT :limit")
    fun observeContinueWatching(limit: Int, finishedPercent: Int): Flow<List<ProgressRow>>

    /** The titles whose latest video was watched to the end, newest first: the other half of the split above. */
    @Query("SELECT * FROM watch_progress AS p WHERE $LATEST AND NOT $UNFINISHED ORDER BY p.updatedAt DESC")
    fun observeWatched(finishedPercent: Int): Flow<List<ProgressRow>>
}

/** The watchlist and the progress whole: what a backup reads and replaces (`LibraryStore`). */
@Dao
internal abstract class LibraryDao {
    @Query("SELECT * FROM watchlist") abstract suspend fun watchlist(): List<WatchlistRow>

    @Query("SELECT * FROM watch_progress") abstract suspend fun progress(): List<ProgressRow>

    @Query("DELETE FROM watchlist") abstract suspend fun clearWatchlist()

    @Query("DELETE FROM watch_progress") abstract suspend fun clearProgress()

    @Insert(onConflict = OnConflictStrategy.REPLACE) abstract suspend fun insertWatchlist(rows: List<WatchlistRow>)

    @Insert(onConflict = OnConflictStrategy.REPLACE) abstract suspend fun insertProgress(rows: List<ProgressRow>)

    /** Both tables replaced in one transaction: a failure part way leaves them as they were. */
    @Transaction
    open suspend fun replace(watchlist: List<WatchlistRow>, progress: List<ProgressRow>) {
        clearWatchlist()
        clearProgress()
        insertWatchlist(watchlist)
        insertProgress(progress)
    }
}

/** Row `p` is the latest video of its title: no other video of the title is newer (ties broken by video id). */
private const val LATEST =
    "NOT EXISTS (SELECT 1 FROM watch_progress AS q WHERE q.titleId = p.titleId AND q.type = p.type AND " +
        "(q.updatedAt > p.updatedAt OR (q.updatedAt = p.updatedAt AND q.videoId > p.videoId)))"

/** Row `p` was not watched to the end; a video of unknown length counts as not finished. */
private const val UNFINISHED = "(p.durationMs <= 0 OR p.positionMs * 100 < p.durationMs * :finishedPercent)"
