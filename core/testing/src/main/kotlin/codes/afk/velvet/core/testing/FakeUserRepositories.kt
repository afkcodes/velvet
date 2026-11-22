package codes.afk.velvet.core.testing

import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.LibraryRepository
import codes.afk.velvet.core.data.ProgressRepository
import codes.afk.velvet.core.data.StreamRepository
import codes.afk.velvet.core.data.StreamResults
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.LibraryEntry
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.model.WatchProgress
import codes.afk.velvet.core.model.WatchedTitle
import java.time.Clock
import kotlin.time.Duration
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

private const val FINISHED_PERCENT = 90
private const val PERCENT = 100

/** A [StreamRepository] that emits what the test registers with [respond]; any other video has no results. */
public class FakeStreamRepository : StreamRepository {
    private val responses = mutableMapOf<String, Flow<StreamResults>>()

    /** The `(type, videoId)` pairs [streams] was asked for. */
    public val requests: MutableList<Pair<ContentType, String>> = mutableListOf()

    /** Makes [streams] emit [snapshots] for [videoId], then complete. */
    public fun respond(videoId: String, vararg snapshots: StreamResults) {
        responses[videoId] = flowOf(*snapshots)
    }

    override fun streams(type: ContentType, videoId: String): Flow<StreamResults> {
        requests += type to videoId
        return responses[videoId] ?: emptyFlow()
    }
}

/** An in-memory [LibraryRepository]. Set [failWith] to make writes fail. */
public class FakeLibraryRepository(private val clock: Clock = FixedClock()) : LibraryRepository {
    private val state = MutableStateFlow<List<LibraryEntry>>(emptyList())

    /** When set, [save] and [remove] answer it as a failure. */
    public var failWith: DomainError? = null

    override val titles: Flow<List<LibraryEntry>> = state.map { list ->
        list.asReversed().sortedByDescending { it.savedAt }
    }

    override fun isSaved(type: ContentType, id: String): Flow<Boolean> = state.map { list ->
        list.any { it.title.type == type && it.title.id == id }
    }

    override suspend fun save(title: MetaPreview): Outcome<Unit> =
        failWith?.let { Outcome.Failure(it) }
            ?: run {
                state.update { list ->
                    list.filterNot { it.matches(title.type, title.id) } + LibraryEntry(title, clock.instant())
                }
                Outcome.Success(Unit)
            }

    override suspend fun remove(type: ContentType, id: String): Outcome<Unit> =
        failWith?.let { Outcome.Failure(it) }
            ?: run {
                state.update { list -> list.filterNot { it.matches(type, id) } }
                Outcome.Success(Unit)
            }

    private fun LibraryEntry.matches(type: ContentType, id: String) = title.type == type && title.id == id
}

/** An in-memory [ProgressRepository] with the same "continue watching" rules as the real one. */
public class FakeProgressRepository(private val clock: Clock = FixedClock()) : ProgressRepository {
    private val state = MutableStateFlow<Map<String, WatchProgress>>(emptyMap())

    /** When set, [record] answers it as a failure. */
    public var failWith: DomainError? = null

    override fun continueWatching(limit: Int): Flow<List<WatchProgress>> = state.map { byVideo ->
        byVideo.values
            .groupBy { it.title.type to it.title.id }
            .values
            .map { episodes -> episodes.maxWith(compareBy({ it.updatedAt }, { it.videoId })) }
            .filterNot { it.isFinished() }
            .sortedByDescending { it.updatedAt }
            .take(limit)
    }

    override fun progress(videoId: String): Flow<WatchProgress?> = state.map { it[videoId] }

    override suspend fun record(
        videoId: String,
        title: WatchedTitle,
        position: Duration,
        duration: Duration,
    ): Outcome<Unit> =
        failWith?.let { Outcome.Failure(it) }
            ?: run {
                state.update { it + (videoId to WatchProgress(videoId, title, position, duration, clock.instant())) }
                Outcome.Success(Unit)
            }

    private fun WatchProgress.isFinished() =
        duration > Duration.ZERO &&
            position.inWholeMilliseconds * PERCENT >= duration.inWholeMilliseconds * FINISHED_PERCENT
}
