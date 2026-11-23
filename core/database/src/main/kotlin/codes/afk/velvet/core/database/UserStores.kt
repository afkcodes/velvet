package codes.afk.velvet.core.database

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

/** The titles the user put on their watchlist. */
public class WatchlistStore internal constructor(private val dao: WatchlistDao) {
    /** The watchlist, most recently added first. */
    public fun observeAll(): Flow<List<WatchlistItem>> = dao.observeAll().map { rows -> rows.map { it.toModel() } }

    /** Whether title [id] is on the watchlist. */
    public fun observeIsOnWatchlist(type: ContentType, id: String): Flow<Boolean> =
        dao.observeIsOnWatchlist(type.value, id)

    /** Adds [item], replacing an earlier entry of the same title (which moves it to the front). */
    public suspend fun put(item: WatchlistItem) {
        dao.upsert(WatchlistRow(item.type.value, item.id, item.name, item.poster, item.addedAt.toEpochMilli()))
    }

    /** Removes title [id] from the watchlist. */
    public suspend fun remove(type: ContentType, id: String) {
        dao.delete(type.value, id)
    }

    private fun WatchlistRow.toModel() =
        WatchlistItem(ContentType(type), id, name, poster, Instant.ofEpochMilli(addedAt))
}

/** Where the user stopped in each video. */
public class ProgressStore internal constructor(private val dao: ProgressDao) {
    /** Where the user stopped in [videoId]; null when they never played it. */
    public fun observe(videoId: String): Flow<WatchProgress?> = dao.observe(videoId).map { it?.toModel() }

    /** Where the user stopped in each video of title [titleId] of [type]; empty when they never played it. */
    public fun observeTitle(type: ContentType, titleId: String): Flow<List<WatchProgress>> =
        dao.observeTitle(titleId, type.value).map { rows -> rows.map { it.toModel() } }

    /**
     * The titles to continue, most recently watched first, one per title (its latest video), without the ones watched
     * to the end.
     */
    public fun observeContinueWatching(limit: Int): Flow<List<WatchProgress>> =
        dao.observeContinueWatching(limit, FINISHED_PERCENT).map { rows -> rows.map { it.toModel() } }

    /**
     * The titles whose latest video was watched to the end (90%), most recently watched first, one per title: what
     * "continue watching" leaves out.
     */
    public fun observeWatched(): Flow<List<WatchProgress>> =
        dao.observeWatched(FINISHED_PERCENT).map { rows -> rows.map { it.toModel() } }

    /** The latest video the user played of title [titleId], whatever its state; null when they never played one. */
    public fun observeLatestOf(type: ContentType, titleId: String): Flow<WatchProgress?> =
        dao.observeLatestOf(type.value, titleId).map { it?.toModel() }

    /** Forgets where the user stopped in [videoId]; one they never played is left alone. */
    public suspend fun delete(videoId: String) {
        dao.delete(videoId)
    }

    /** Stores [progress], replacing the earlier position in the same video. */
    public suspend fun put(progress: WatchProgress) {
        dao.upsert(
            ProgressRow(
                videoId = progress.videoId,
                titleId = progress.title.id,
                type = progress.title.type.value,
                title = progress.title.name,
                poster = progress.title.poster,
                positionMs = progress.position.inWholeMilliseconds,
                durationMs = progress.duration.inWholeMilliseconds,
                updatedAt = progress.updatedAt.toEpochMilli(),
            )
        )
    }

    private fun ProgressRow.toModel() =
        WatchProgress(
            videoId = videoId,
            title = WatchedTitle(titleId, ContentType(type), title, poster),
            position = positionMs.milliseconds,
            duration = durationMs.milliseconds,
            updatedAt = Instant.ofEpochMilli(updatedAt),
        )
}
