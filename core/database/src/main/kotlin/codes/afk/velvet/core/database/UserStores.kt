package codes.afk.velvet.core.database

import codes.afk.velvet.core.common.tracedUntil
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.WatchProgress
import codes.afk.velvet.core.model.WatchedTitle
import codes.afk.velvet.core.model.WatchlistItem
import java.time.Instant
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** A video counts as watched to the end at this share of its duration, and leaves "continue watching". */
private const val FINISHED_PERCENT = 90

// Each observation is traced from its start to its first answer (`db.watchlist.*`, `db.progress.*`): the query on the
// database's thread and the rows read into the model.

/** The titles the user put on their watchlist. */
public class WatchlistStore internal constructor(private val dao: WatchlistDao) {
    /** The watchlist, most recently added first. */
    public fun observeAll(): Flow<List<WatchlistItem>> =
        dao.observeAll().map { rows -> rows.map { it.toModel() } }.tracedUntil("db.watchlist.all")

    /** Whether title [id] is on the watchlist. */
    public fun observeIsOnWatchlist(type: ContentType, id: String): Flow<Boolean> =
        dao.observeIsOnWatchlist(type.value, id).tracedUntil("db.watchlist.has")

    /** Adds [item], replacing an earlier entry of the same title (which moves it to the front). */
    public suspend fun put(item: WatchlistItem) {
        dao.upsert(item.toRow())
    }

    /** Removes title [id] from the watchlist. */
    public suspend fun remove(type: ContentType, id: String) {
        dao.delete(type.value, id)
    }
}

/** Where the user stopped in each video. */
public class ProgressStore internal constructor(private val dao: ProgressDao) {
    /** Where the user stopped in [videoId]; null when they never played it. */
    public fun observe(videoId: String): Flow<WatchProgress?> =
        dao.observe(videoId).map { it?.toModel() }.tracedUntil("db.progress.video")

    /** Where the user stopped in each video of title [titleId] of [type]; empty when they never played it. */
    public fun observeTitle(type: ContentType, titleId: String): Flow<List<WatchProgress>> =
        dao.observeTitle(titleId, type.value).map { rows -> rows.map { it.toModel() } }.tracedUntil("db.progress.title")

    /**
     * The titles to continue, most recently watched first, one per title (its latest video), without the ones watched
     * to the end.
     */
    public fun observeContinueWatching(limit: Int): Flow<List<WatchProgress>> =
        dao.observeContinueWatching(limit, FINISHED_PERCENT)
            .map { rows -> rows.map { it.toModel() } }
            .tracedUntil("db.progress.continue")

    /**
     * The titles whose latest video was watched to the end (90%), most recently watched first, one per title: what
     * "continue watching" leaves out.
     */
    public fun observeWatched(): Flow<List<WatchProgress>> =
        dao.observeWatched(FINISHED_PERCENT)
            .map { rows -> rows.map { it.toModel() } }
            .tracedUntil("db.progress.watched")

    /** The latest video the user played of title [titleId], whatever its state; null when they never played one. */
    public fun observeLatestOf(type: ContentType, titleId: String): Flow<WatchProgress?> =
        dao.observeLatestOf(type.value, titleId).map { it?.toModel() }.tracedUntil("db.progress.latest")

    /** Forgets where the user stopped in [videoId]; one they never played is left alone. */
    public suspend fun delete(videoId: String) {
        dao.delete(videoId)
    }

    /** Stores [progress], replacing the earlier position in the same video. */
    public suspend fun put(progress: WatchProgress) {
        dao.upsert(progress.toRow())
    }
}

/**
 * The watchlist and the watch progress whole, as a backup takes them and gives them back (ADR 0017). The screens use
 * [WatchlistStore] and [ProgressStore]; this reads every row and replaces every row, both tables in one transaction.
 */
public class LibraryStore internal constructor(private val dao: LibraryDao) {
    /** Every title on the watchlist, in no particular order. */
    public suspend fun watchlist(): List<WatchlistItem> = dao.watchlist().map { it.toModel() }

    /** Where the user stopped in every video they played, in no particular order. */
    public suspend fun progress(): List<WatchProgress> = dao.progress().map { it.toModel() }

    /**
     * Replaces the whole watchlist with [watchlist] and all the progress with [progress], in one transaction: should it
     * fail, both tables are as they were.
     */
    public suspend fun replace(watchlist: List<WatchlistItem>, progress: List<WatchProgress>) {
        dao.replace(watchlist.map { it.toRow() }, progress.map { it.toRow() })
    }
}

private fun WatchlistRow.toModel() = WatchlistItem(ContentType(type), id, name, poster, Instant.ofEpochMilli(addedAt))

private fun WatchlistItem.toRow() = WatchlistRow(type.value, id, name, poster, addedAt.toEpochMilli())

private fun ProgressRow.toModel() =
    WatchProgress(
        videoId = videoId,
        title = WatchedTitle(titleId, ContentType(type), title, poster),
        position = positionMs.milliseconds,
        duration = durationMs.milliseconds,
        updatedAt = Instant.ofEpochMilli(updatedAt),
    )

private fun WatchProgress.toRow() =
    ProgressRow(
        videoId = videoId,
        titleId = title.id,
        type = title.type.value,
        title = title.name,
        poster = title.poster,
        positionMs = position.inWholeMilliseconds,
        durationMs = duration.inWholeMilliseconds,
        updatedAt = updatedAt.toEpochMilli(),
    )
