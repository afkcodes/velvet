package codes.afk.velvet.core.data

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.database.ProgressStore
import codes.afk.velvet.core.database.WatchlistStore
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.WatchProgress
import codes.afk.velvet.core.model.WatchedTitle
import codes.afk.velvet.core.model.WatchlistItem
import java.time.Clock
import javax.inject.Inject
import kotlin.time.Duration
import kotlinx.coroutines.flow.Flow

internal class DefaultWatchlistRepository
@Inject
constructor(private val store: WatchlistStore, private val clock: Clock) : WatchlistRepository {
    override val items: Flow<List<WatchlistItem>> = store.observeAll()

    override fun isOnWatchlist(type: ContentType, id: String): Flow<Boolean> = store.observeIsOnWatchlist(type, id)

    override suspend fun add(title: WatchedTitle): Outcome<Unit> = storage {
        store.put(WatchlistItem(title.type, title.id, title.name, title.poster, clock.instant()))
    }

    override suspend fun remove(type: ContentType, id: String): Outcome<Unit> = storage { store.remove(type, id) }
}

internal class DefaultProgressRepository
@Inject
constructor(private val store: ProgressStore, private val clock: Clock) : ProgressRepository {
    override fun continueWatching(limit: Int): Flow<List<WatchProgress>> = store.observeContinueWatching(limit)

    override fun watched(): Flow<List<WatchProgress>> = store.observeWatched()

    override fun progress(videoId: String): Flow<WatchProgress?> = store.observe(videoId)

    override fun titleProgress(type: ContentType, titleId: String): Flow<List<WatchProgress>> =
        store.observeTitle(type, titleId)

    override fun latest(type: ContentType, titleId: String): Flow<WatchProgress?> = store.observeLatestOf(type, titleId)

    override suspend fun forget(videoId: String): Outcome<Unit> = storage { store.delete(videoId) }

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
