package codes.afk.velvet.core.data

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.EpisodeRef
import codes.afk.velvet.core.model.MetaDetail
import codes.afk.velvet.core.model.Video
import codes.afk.velvet.core.model.WatchProgress
import java.time.Clock
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * Whether [videos] hold an episode that is out by [now] and comes after [lastWatchedVideoId] (an episode id such as
 * `tt0903747:1:3`): the honest meaning of "New episode". Specials (season 0) and episodes without a release date or
 * with a future one don't count, and nothing is claimed when the id of the last watched video can't be read.
 */
public fun hasNewEpisode(
    videos: List<Video>,
    lastWatchedVideoId: String,
    now: Instant,
): Boolean {
    val last = EpisodeRef.of(lastWatchedVideoId) ?: return false
    return videos.any { video ->
        val released = video.released ?: return@any false
        val place = video.place() ?: return@any false
        place.season > 0 && !released.isAfter(now) && place > last
    }
}

/**
 * The episode that follows [videoId] (an episode id such as `tt0903747:1:3`) in [videos], for "Play the next episode":
 * the nearest one after it that is not a special and is not yet to come. Unlike [hasNewEpisode] an episode with no
 * release date counts (many add-ons leave it out), a future date does not. Null when there is none, or when [videoId]
 * is not an episode.
 */
public fun nextEpisodeAfter(videos: List<Video>, videoId: String, now: Instant): Video? {
    val last = EpisodeRef.of(videoId) ?: return null
    return videos
        .mapNotNull { video -> video.place()?.let { it to video } }
        .filter { (place, video) -> place.season > 0 && place > last && video.released?.isAfter(now) != true }
        .minByOrNull { it.first }
        ?.second
}

private fun Video.place(): EpisodeRef? = season?.let { s -> episode?.let { e -> EpisodeRef(s, e) } }

/**
 * Asks the title's meta (cached, so quick for any title the viewer has seen) whether a series has an episode newer than
 * the one they last watched.
 */
public class NewEpisodeChecker @Inject constructor(private val meta: MetaRepository, private val clock: Clock) {
    /** True when [progress] is a series and a released episode follows its latest watched video. */
    public suspend fun hasNewEpisode(progress: WatchProgress): Boolean {
        if (progress.title.type != ContentType.Series) return false
        val detail = (meta.meta(progress.title.type, progress.title.id).first() as? Outcome.Success)?.value
        return detail != null && detail.hasNewEpisodeAfter(progress.videoId)
    }

    private fun MetaDetail.hasNewEpisodeAfter(videoId: String): Boolean =
        hasNewEpisode(videos, videoId, clock.instant())
}
