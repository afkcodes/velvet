package codes.afk.velvet

import androidx.navigation3.runtime.NavKey
import codes.afk.velvet.core.data.ChosenStreamHolder
import codes.afk.velvet.core.data.VideoInfoLoader
import codes.afk.velvet.core.data.WatchlistRepository
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.WatchedTitle
import codes.afk.velvet.core.navigation.Player
import codes.afk.velvet.core.navigation.Streams
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * Works out where Home's play buttons lead. A catalog title has no video yet (a movie is its own video, a series starts
 * at its first episode) and a navigation key needs the title's name, so both are looked up (they are cached) before the
 * key is made. The release itself is never in a key: [ChosenStreamHolder] has it, or the stream list is where to
 * choose.
 */
internal class PlayLauncher
@Inject
constructor(
    private val videoInfo: VideoInfoLoader,
    private val chosen: ChosenStreamHolder,
    private val watchlist: WatchlistRepository,
) {
    /**
     * Puts title [titleId] on the watchlist, or takes it off when it is there. Adding needs the title's name and
     * poster, which the cached meta has; a title no add-on knows is not added.
     */
    suspend fun toggleWatchlist(type: ContentType, titleId: String) {
        if (watchlist.isOnWatchlist(type, titleId).first()) {
            watchlist.remove(type, titleId)
        } else {
            videoInfo.info(type, titleId)?.let { watchlist.add(WatchedTitle(titleId, type, it.name, it.poster)) }
        }
    }

    /** The stream list for what plays when [titleId] is played; null when no add-on knows the title. */
    suspend fun forTitle(type: ContentType, titleId: String): NavKey? =
        videoInfo.defaultVideo(type, titleId)?.let { Streams(type.value, it.videoId, it.name) }

    /**
     * Where resuming [videoId] leads: the player when its release is still in memory, otherwise the stream list (which
     * opens under the video's id when its detail cannot be looked up).
     */
    suspend fun forResume(type: ContentType, videoId: String): NavKey {
        chosen.get(videoId)?.let {
            return Player(type.value, videoId, it.title)
        }
        return Streams(type.value, videoId, videoInfo.info(type, videoId)?.name ?: videoId)
    }
}
