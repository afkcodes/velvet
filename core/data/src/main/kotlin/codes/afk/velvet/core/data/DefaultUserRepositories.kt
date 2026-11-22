package codes.afk.velvet.core.data

import codes.afk.velvet.core.common.DefaultDispatcher
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.database.LibraryStore
import codes.afk.velvet.core.database.ProgressStore
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.LibraryEntry
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.model.WatchProgress
import codes.afk.velvet.core.model.WatchedTitle
import java.time.Clock
import javax.inject.Inject
import kotlin.time.Duration
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn

internal class DefaultLibraryRepository
@Inject
constructor(
    private val store: LibraryStore,
    private val clock: Clock,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
) : LibraryRepository {
    // Decoding the saved cards is CPU work, so it runs on the default dispatcher, never the collector's.
    override val titles: Flow<List<LibraryEntry>> = store.observeAll().flowOn(defaultDispatcher)

    override fun isSaved(type: ContentType, id: String): Flow<Boolean> = store.observeIsSaved(type, id)

    override suspend fun save(title: MetaPreview): Outcome<Unit> = storage {
        store.put(LibraryEntry(title, clock.instant()))
    }

    override suspend fun remove(type: ContentType, id: String): Outcome<Unit> = storage { store.remove(type, id) }
}

internal class DefaultProgressRepository
@Inject
constructor(private val store: ProgressStore, private val clock: Clock) : ProgressRepository {
    override fun continueWatching(limit: Int): Flow<List<WatchProgress>> = store.observeContinueWatching(limit)

    override fun progress(videoId: String): Flow<WatchProgress?> = store.observe(videoId)

    override suspend fun record(
        videoId: String,
        title: WatchedTitle,
        position: Duration,
        duration: Duration,
    ): Outcome<Unit> = storage {
        // A player can report a position just before the start or an unknown duration; neither goes below zero.
        store.put(
            WatchProgress(
                videoId = videoId,
                title = title,
                position = position.coerceAtLeast(Duration.ZERO),
                duration = duration.coerceAtLeast(Duration.ZERO),
                updatedAt = clock.instant(),
            )
        )
    }
}
