package codes.afk.velvet.core.data

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.ContentType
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
    val last = episodePosition(lastWatchedVideoId) ?: return false
    return videos.any { video ->
        val season = video.season ?: return@any false
        val number = video.episode ?: return@any false
        val released = video.released ?: return@any false
        season > 0 && !released.isAfter(now) && (season to number) > last
    }
}

private operator fun Pair<Int, Int>.compareTo(other: Pair<Int, Int>): Int =
    compareValuesBy(this, other, { it.first }, { it.second })

/** `(season, episode)` of an episode id `tt:S:E`; null for a movie id or anything else. */
private fun episodePosition(videoId: String): Pair<Int, Int>? {
    val parts = videoId.split(':')
    val season = parts.getOrNull(1)?.toIntOrNull()
    val episode = parts.getOrNull(2)?.toIntOrNull()
    return if (season != null && episode != null) season to episode else null
}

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
