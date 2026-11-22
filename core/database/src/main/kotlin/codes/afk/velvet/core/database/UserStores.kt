package codes.afk.velvet.core.database

import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.LibraryEntry
import codes.afk.velvet.core.model.WatchProgress
import codes.afk.velvet.core.model.WatchedTitle
import java.time.Instant
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** A video counts as watched to the end at this share of its duration, and leaves "continue watching". */
private const val FINISHED_PERCENT = 90

/** The titles the user saved. */
public class LibraryStore internal constructor(private val dao: LibraryDao) {
    /** Saved titles, most recently saved first. */
    public fun observeAll(): Flow<List<LibraryEntry>> =
        dao.observeAll().map { rows -> rows.mapNotNull { it.toEntry() } }

    /** Whether title [id] is in the library. */
    public fun observeIsSaved(type: ContentType, id: String): Flow<Boolean> = dao.observeIsSaved(type.value, id)

    /** Saves [entry], replacing an earlier save of the same title. */
    public suspend fun put(entry: LibraryEntry) {
        val title = entry.title
        dao.upsert(
            LibraryRow(
                type = title.type.value,
                id = title.id,
                json = encode(PreviewPayload.serializer(), title.toPayload()),
                savedAt = entry.savedAt.toEpochMilli(),
            )
        )
    }

    /** Removes title [id] from the library. */
    public suspend fun remove(type: ContentType, id: String) {
        dao.delete(type.value, id)
    }

    private fun LibraryRow.toEntry(): LibraryEntry? =
        decodeOrNull(PreviewPayload.serializer(), json)?.let {
            LibraryEntry(it.toModel(), Instant.ofEpochMilli(savedAt))
        }
}

/** Where the user stopped in each video. */
public class ProgressStore internal constructor(private val dao: ProgressDao) {
    /** Where the user stopped in [videoId]; null when they never played it. */
    public fun observe(videoId: String): Flow<WatchProgress?> = dao.observe(videoId).map { it?.toModel() }

    /**
     * The titles to continue, most recently watched first, one per title (its latest video), without the ones watched
     * to the end.
     */
    public fun observeContinueWatching(limit: Int): Flow<List<WatchProgress>> =
        dao.observeContinueWatching(limit, FINISHED_PERCENT).map { rows -> rows.map { it.toModel() } }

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
