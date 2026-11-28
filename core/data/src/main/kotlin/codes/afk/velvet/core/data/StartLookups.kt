package codes.afk.velvet.core.data

import codes.afk.velvet.core.common.IoDispatcher
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.Subtitle
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * What a start looks up besides its release: the add-ons' subtitles matched to its file, which the player must have
 * before it prepares (side-loaded subtitles can't be added after), and what the video is (its name and episode, for the
 * screen). The player asks here, and so does whatever gets a start ready ahead of it ([warm]: a Play tap, the title
 * page, the next episode), so that the player's asking is answered from memory: the subtitles from
 * [SubtitleRepository]'s, the video from the meta cache.
 */
@Singleton
public class StartLookups
@Inject
constructor(
    private val subtitleRepository: SubtitleRepository,
    private val videoInfo: VideoInfoLoader,
    @IoDispatcher io: CoroutineDispatcher,
) {
    /** Where [warm] asks, apart from its caller: a page left at once still leaves the answers for the player. */
    private val background = CoroutineScope(SupervisorJob() + io)

    /** The add-ons' subtitles for [choice]'s file, merged by language; null when every add-on asked failed. */
    public suspend fun subtitles(type: ContentType, choice: ChosenStream): Map<String, List<Subtitle>>? =
        (subtitleRepository.subtitles(type, choice.videoId, subtitleExtrasOf(choice)) as? Outcome.Success)?.value

    /** What [videoId] is; null when no add-on knows its title. */
    public suspend fun info(type: ContentType, videoId: String): VideoInfo? = videoInfo.info(type, videoId)

    /** Asks for [choice]'s subtitles and what its video is now, so a start made soon after finds them. */
    public fun warm(type: ContentType, choice: ChosenStream) {
        background.launch { subtitles(type, choice) }
        background.launch { info(type, choice.videoId) }
    }
}
