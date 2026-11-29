package codes.afk.velvet

import androidx.navigation3.runtime.NavKey
import codes.afk.velvet.core.data.ChosenStreamHolder
import codes.afk.velvet.core.data.ReleasePicker
import codes.afk.velvet.core.data.VideoInfoLoader
import codes.afk.velvet.core.data.WatchlistRepository
import codes.afk.velvet.core.data.titleIdOf
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.WatchedTitle
import codes.afk.velvet.core.navigation.Detail
import codes.afk.velvet.core.navigation.Player
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * Works out where the play buttons outside a title's page lead (Home's Play, continue watching, the card menu's Play
 * and Resume): straight to the player with the best release ([ReleasePicker], the order a title's sources list shows),
 * so the viewer never chooses. A catalog title has no video yet (a movie is its own video, a series starts at its first
 * episode) and a navigation key needs the title's name, so both are looked up (they are cached). The release is never
 * in a key: the holder has it. With nothing to play, the title's page opens, which says so and offers to try again.
 */
internal class PlayLauncher
@Inject
constructor(
    private val videoInfo: VideoInfoLoader,
    private val chosen: ChosenStreamHolder,
    private val picker: ReleasePicker,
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

    /** Where playing [titleId] leads: its first video with its best release; null when no add-on knows the title. */
    suspend fun forTitle(type: ContentType, titleId: String): NavKey? {
        val video = videoInfo.defaultVideo(type, titleId) ?: return null
        return start(type, video.videoId, video.name)
    }

    /**
     * Where playing [videoId], one the viewer was in, leads: the player with the release it was playing when that is
     * still in memory. Else, with [resume] (the viewer tapped something that said Resume), with the release it last
     * played on when it still can ([ReleasePicker.resume]), and the player plays from the saved place without asking;
     * without, with its best release, and the player asks when Settings say to.
     */
    suspend fun forVideo(type: ContentType, videoId: String, resume: Boolean): NavKey {
        if (picker.handAgain(videoId))
            chosen.get(videoId)?.let {
                return Player(type.value, videoId, it.title, resume)
            }
        val name = videoInfo.info(type, videoId)?.name ?: videoId
        val handed = if (resume) picker.resume(type, videoId, name) else picker.start(type, videoId, name)
        return if (handed) Player(type.value, videoId, name, resume) else Detail(type.value, titleIdOf(videoId))
    }

    private suspend fun start(type: ContentType, videoId: String, name: String): NavKey =
        if (picker.start(type, videoId, name)) Player(type.value, videoId, name)
        else Detail(type.value, titleIdOf(videoId))
}
