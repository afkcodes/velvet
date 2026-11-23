package codes.afk.velvet.core.data

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.WatchProgress
import codes.afk.velvet.core.model.WatchedTitle
import kotlin.time.Duration
import kotlinx.coroutines.flow.Flow

/** Where the user stopped in each video, kept on the device (syncing with AIOStreams' media server is phase 3). */
public interface ProgressRepository {
    /**
     * The titles to continue, most recently watched first, at most [limit]. A series shows its latest episode once; a
     * video watched to the end (90%) is left out, and so is a series whose latest episode is finished.
     */
    public fun continueWatching(limit: Int = DEFAULT_CONTINUE_WATCHING_LIMIT): Flow<List<WatchProgress>>

    /**
     * The titles watched to the end, most recently watched first, one per title: exactly the ones [continueWatching]
     * leaves out. A series is watched when its latest episode is.
     */
    public fun watched(): Flow<List<WatchProgress>>

    /** Where the user stopped in [videoId], following changes; null when they never played it. */
    public fun progress(videoId: String): Flow<WatchProgress?>

    /** Where the user stopped in each video of one title (a movie, or the episodes of a series), following changes. */
    public fun titleProgress(type: ContentType, titleId: String): Flow<List<WatchProgress>>

    /**
     * The latest video of title [titleId] the user played (a movie, or the most recent episode), whatever its state,
     * following changes; null when they never played one.
     */
    public fun latest(type: ContentType, titleId: String): Flow<WatchProgress?>

    /**
     * Forgets where the user stopped in [videoId], so it counts as never played: it leaves "continue watching" and the
     * watched list. Forgetting a video that was never played succeeds.
     */
    public suspend fun forget(videoId: String): Outcome<Unit>

    /**
     * Records that the user is at [position] of [duration] in [videoId] (a movie id, or an episode id such as
     * `tt0903747:1:1`) of [title], stamped with the current time. A [duration] of zero means the player didn't know it.
     */
    public suspend fun record(
        videoId: String,
        title: WatchedTitle,
        position: Duration,
        duration: Duration,
    ): Outcome<Unit>

    public companion object {
        /** How many titles "continue watching" shows unless asked for another number. */
        public const val DEFAULT_CONTINUE_WATCHING_LIMIT: Int = 20

        /** The Library lists every title, so it asks for more than Home's row ever shows. */
        public const val ALL: Int = Int.MAX_VALUE
    }
}
