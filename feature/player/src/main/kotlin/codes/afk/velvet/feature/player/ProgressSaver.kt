package codes.afk.velvet.feature.player

import codes.afk.velvet.core.data.ProgressRepository
import codes.afk.velvet.core.data.VideoInfo
import codes.afk.velvet.core.data.titleIdOf
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.WatchedTitle
import codes.afk.velvet.core.playback.PlaybackStatus
import codes.afk.velvet.core.playback.PlayerController
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

/** Progress is saved this often while playing (and at once on pause, error, end and exit). */
internal const val SAVE_EVERY_MILLIS = 10_000L

/**
 * Writes where the viewer is to [ProgressRepository]. Nothing is saved for a video that never played. From 90 % the
 * repository counts the video as watched (see [isWatched]), so saving the position is all it takes. Each save also
 * [remember]s the release the video plays on, for Resume to play it again. Nothing is saved while what plays isn't the
 * video ([playsVideo]): a placeholder clip's place is not the film's.
 */
internal class ProgressSaver(
    private val controller: PlayerController,
    private val progress: ProgressRepository,
    private var videoId: String,
    type: ContentType,
    name: String,
    private val remember: suspend (videoId: String) -> Unit,
    private val playsVideo: () -> Boolean,
) {
    private var started = false
    private var title = WatchedTitle(titleIdOf(videoId), type, name, poster = null)

    /** Playback has started: from now on there is something to save. */
    fun markStarted() {
        started = true
    }

    /** Another video of the same title is starting: nothing is saved for it until it plays. */
    fun switchTo(next: String) {
        videoId = next
        started = false
    }

    /** What the add-on's detail calls the title and its poster, once known. */
    fun know(info: VideoInfo) {
        title = WatchedTitle(info.titleId, title.type, info.name, info.poster ?: title.poster)
    }

    /** The title as it was saved before, with its poster. */
    fun know(saved: WatchedTitle) {
        title = saved
    }

    /** Writes the position now; the whole video when [status] says it ended. */
    suspend fun save(status: PlaybackStatus = controller.state.value.status) {
        if (!started || !playsVideo()) return
        val duration = controller.state.value.durationMs ?: 0
        val position = if (status == PlaybackStatus.Ended && duration > 0) duration else controller.currentPositionMs()
        progress.record(videoId, title, position.milliseconds, duration.milliseconds)
        remember(videoId)
    }

    /** Saves every [SAVE_EVERY_MILLIS] while playing, for as long as it is collected. */
    suspend fun saveWhilePlaying() {
        while (true) {
            delay(SAVE_EVERY_MILLIS)
            if (controller.state.value.status == PlaybackStatus.Playing) save()
        }
    }
}
