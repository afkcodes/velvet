package codes.afk.velvet.core.testing

import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.PlayerChoicesRepository
import codes.afk.velvet.core.data.PreferencesRepository
import codes.afk.velvet.core.data.ProgressRepository
import codes.afk.velvet.core.data.StreamRepository
import codes.afk.velvet.core.data.StreamResults
import codes.afk.velvet.core.data.WatchlistRepository
import codes.afk.velvet.core.data.remembering
import codes.afk.velvet.core.model.AppPreferences
import codes.afk.velvet.core.model.Appearance
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.PickedSubtitles
import codes.afk.velvet.core.model.PictureFit
import codes.afk.velvet.core.model.PlaybackPreferences
import codes.afk.velvet.core.model.PlayedRelease
import codes.afk.velvet.core.model.PlayerChoices
import codes.afk.velvet.core.model.SubtitleStyle
import codes.afk.velvet.core.model.TitleChoices
import codes.afk.velvet.core.model.WatchProgress
import codes.afk.velvet.core.model.WatchedTitle
import codes.afk.velvet.core.model.WatchlistItem
import codes.afk.velvet.core.model.isWatched
import java.time.Clock
import kotlin.time.Duration
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** A [StreamRepository] that emits what the test registers with [respond]; any other video has no results. */
public class FakeStreamRepository : StreamRepository {
    private val responses = mutableMapOf<String, Flow<StreamResults>>()

    /** The `(type, videoId)` pairs [streams] was asked for. */
    public val requests: MutableList<Pair<ContentType, String>> = mutableListOf()

    /** Makes [streams] emit [snapshots] for [videoId], then complete. */
    public fun respond(videoId: String, vararg snapshots: StreamResults) {
        responses[videoId] = flowOf(*snapshots)
    }

    /** Makes [streams] emit what [snapshots] emits for [videoId]: for answers that take time, or never finish. */
    public fun respond(videoId: String, snapshots: Flow<StreamResults>) {
        responses[videoId] = snapshots
    }

    override fun streams(type: ContentType, videoId: String): Flow<StreamResults> {
        requests += type to videoId
        return responses[videoId] ?: emptyFlow()
    }
}

/** An in-memory [WatchlistRepository]. Set [failWith] to make writes fail. */
public class FakeWatchlistRepository(private val clock: Clock = FixedClock()) : WatchlistRepository {
    private val state = MutableStateFlow<List<WatchlistItem>>(emptyList())

    /** When set, [add] and [remove] answer it as a failure. */
    public var failWith: DomainError? = null

    override val items: Flow<List<WatchlistItem>> = state.map { list ->
        list.asReversed().sortedByDescending { it.addedAt }
    }

    override fun isOnWatchlist(type: ContentType, id: String): Flow<Boolean> = state.map { list ->
        list.any { it.matches(type, id) }
    }

    override suspend fun add(title: WatchedTitle): Outcome<Unit> =
        failWith?.let { Outcome.Failure(it) }
            ?: run {
                state.update { list ->
                    list.filterNot { it.matches(title.type, title.id) } +
                        WatchlistItem(title.type, title.id, title.name, title.poster, clock.instant())
                }
                Outcome.Success(Unit)
            }

    override suspend fun remove(type: ContentType, id: String): Outcome<Unit> =
        failWith?.let { Outcome.Failure(it) }
            ?: run {
                state.update { list -> list.filterNot { it.matches(type, id) } }
                Outcome.Success(Unit)
            }

    private fun WatchlistItem.matches(type: ContentType, id: String) = this.type == type && this.id == id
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

    override fun watched(): Flow<List<WatchProgress>> = state.map { byVideo ->
        byVideo.values
            .groupBy { it.title.type to it.title.id }
            .values
            .map { episodes -> episodes.maxWith(compareBy({ it.updatedAt }, { it.videoId })) }
            .filter { it.isFinished() }
            .sortedByDescending { it.updatedAt }
    }

    override fun progress(videoId: String): Flow<WatchProgress?> = state.map { it[videoId] }

    override fun titleProgress(type: ContentType, titleId: String): Flow<List<WatchProgress>> = state.map { byVideo ->
        byVideo.values.filter { it.title.type == type && it.title.id == titleId }
    }

    override fun latest(type: ContentType, titleId: String): Flow<WatchProgress?> = state.map { byVideo ->
        byVideo.values
            .filter { it.title.type == type && it.title.id == titleId }
            .maxWithOrNull(compareBy({ it.updatedAt }, { it.videoId }))
    }

    override suspend fun forget(videoId: String): Outcome<Unit> =
        failWith?.let { Outcome.Failure(it) }
            ?: run {
                state.update { it - videoId }
                Outcome.Success(Unit)
            }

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

    private fun WatchProgress.isFinished() = isWatched
}

/** An in-memory [PreferencesRepository]; [update] sets the choices directly, as if the viewer had made them. */
public class FakePreferencesRepository(initial: AppPreferences = AppPreferences()) : PreferencesRepository {
    private val state = MutableStateFlow(initial)

    /** When set, every change ([updatePlayback], [updateAppearance], [updateSubtitleStyle]) answers it as a failure. */
    public var failWith: DomainError? = null

    override val preferences: Flow<AppPreferences> = state

    /** Changes the choices without going through the repository's own API. */
    public fun update(change: (AppPreferences) -> AppPreferences) {
        state.update(change)
    }

    override suspend fun updatePlayback(change: (PlaybackPreferences) -> PlaybackPreferences): Outcome<Unit> =
        failWith?.let { Outcome.Failure(it) }
            ?: run {
                state.update { it.copy(playback = change(it.playback)) }
                Outcome.Success(Unit)
            }

    override suspend fun updateAppearance(change: (Appearance) -> Appearance): Outcome<Unit> =
        failWith?.let { Outcome.Failure(it) }
            ?: run {
                state.update { it.copy(appearance = change(it.appearance)) }
                Outcome.Success(Unit)
            }

    override suspend fun updateSubtitleStyle(change: (SubtitleStyle) -> SubtitleStyle): Outcome<Unit> =
        failWith?.let { Outcome.Failure(it) }
            ?: run {
                state.update { it.copy(subtitleStyle = change(it.subtitleStyle)) }
                Outcome.Success(Unit)
            }
}

/** An in-memory [PlayerChoicesRepository]. Set [failWith] to make writes fail. */
public class FakePlayerChoicesRepository(initial: PlayerChoices = PlayerChoices()) : PlayerChoicesRepository {
    private val state = MutableStateFlow(initial)

    /** When set, every write answers it as a failure. */
    public var failWith: DomainError? = null

    override val choices: Flow<PlayerChoices> = state

    override suspend fun setFit(titleId: String, fit: PictureFit): Outcome<Unit> = write {
        it.changeTitle(titleId) { title -> title.copy(fit = fit) }
    }

    override suspend fun setSubtitleDelay(titleId: String, delayMs: Int): Outcome<Unit> = write {
        it.changeTitle(titleId) { title -> title.copy(subtitleDelayMs = delayMs) }
    }

    override suspend fun setAudioDelay(delayMs: Int): Outcome<Unit> = write { it.copy(audioDelayMs = delayMs) }

    override suspend fun setNightMode(on: Boolean): Outcome<Unit> = write { it.copy(nightMode = on) }

    override suspend fun setDialogueBoost(on: Boolean): Outcome<Unit> = write { it.copy(dialogueBoost = on) }

    override suspend fun setAudioLanguage(titleId: String, language: String?): Outcome<Unit> = write {
        it.changeTitle(titleId) { title -> title.copy(audioLanguage = language) }
    }

    override suspend fun setSubtitles(titleId: String, subtitles: PickedSubtitles?): Outcome<Unit> = write {
        it.changeTitle(titleId) { title -> title.copy(subtitles = subtitles) }
    }

    override suspend fun rememberRelease(videoId: String, release: PlayedRelease): Outcome<Unit> = write {
        it.copy(releases = it.releases.remembering(videoId, release))
    }

    private fun write(change: (PlayerChoices) -> PlayerChoices): Outcome<Unit> =
        failWith?.let { Outcome.Failure(it) }
            ?: run {
                state.update(change)
                Outcome.Success(Unit)
            }

    private fun PlayerChoices.changeTitle(titleId: String, change: (TitleChoices) -> TitleChoices) =
        copy(titles = titles + (titleId to change(titles[titleId] ?: TitleChoices())))
}
