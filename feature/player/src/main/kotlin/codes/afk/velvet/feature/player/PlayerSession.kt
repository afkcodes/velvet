package codes.afk.velvet.feature.player

import codes.afk.velvet.core.addons.Release
import codes.afk.velvet.core.common.Logger
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.ChosenStream
import codes.afk.velvet.core.data.ChosenStreamHolder
import codes.afk.velvet.core.data.ConnectionSpeedRepository
import codes.afk.velvet.core.data.IntroTimingsRepository
import codes.afk.velvet.core.data.MetaRepository
import codes.afk.velvet.core.data.PlayerChoicesRepository
import codes.afk.velvet.core.data.PreferencesRepository
import codes.afk.velvet.core.data.ProgressRepository
import codes.afk.velvet.core.data.ReleaseFinder
import codes.afk.velvet.core.data.SubtitleRepository
import codes.afk.velvet.core.data.VideoInfo
import codes.afk.velvet.core.data.VideoInfoLoader
import codes.afk.velvet.core.data.label
import codes.afk.velvet.core.data.titleIdOf
import codes.afk.velvet.core.data.toChosen
import codes.afk.velvet.core.model.MetaDetail
import codes.afk.velvet.core.model.StreamSource
import codes.afk.velvet.core.model.Subtitle
import codes.afk.velvet.core.model.TitleChoices
import codes.afk.velvet.core.model.WatchProgress
import codes.afk.velvet.core.playback.PlayerController
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Add-on subtitles are waited for this long before playback starts without them. */
internal const val SUBTITLE_WAIT_MILLIS = 2_000L

/** What the add-on knows about the video (its names, its logo) is waited for this long before the start goes on. */
internal const val INFO_WAIT_MILLIS = 2_000L

/** Everything the player asks of the app's data layer, in one place so the ViewModel's constructor stays small. */
internal class PlayerServices
@Inject
constructor(
    val chosen: ChosenStreamHolder,
    val progress: ProgressRepository,
    val subtitles: SubtitleRepository,
    val videoInfo: VideoInfoLoader,
    val preferences: PreferencesRepository,
    val meta: MetaRepository,
    val choices: PlayerChoicesRepository,
    val releases: ReleaseFinder,
    val introTimings: IntroTimingsRepository,
    val speeds: ConnectionSpeedRepository,
    val clock: Clock,
    val logger: Logger,
)

/** Where a video starts. */
internal sealed interface StartAt {
    /**
     * At the saved place when there is one worth resuming (else the beginning): the film waits paused on it for the
     * viewer's choice, or, with "Ask before resuming" off, plays from it at once.
     */
    data object Prompt : StartAt

    /** At [ms], playing at once: another release of the video that failed picks up where it stopped. */
    data class Position(val ms: Long) : StartAt

    /** At the beginning, playing at once: the next episode. */
    data object Beginning : StartAt
}

/** The video being played and the release it plays in. */
internal data class PlayingVideo(val videoId: String, val choice: ChosenStream)

/**
 * Starts videos on the controller, one after another: the one the viewer chose, another release of it when it failed,
 * the next episode, an episode picked from the list. Each start saves where the last one was, finds the saved place and
 * the add-ons' subtitles, and plays, or (for a saved place, when the viewer wants to be asked) waits for the viewer's
 * answer.
 */
internal class PlayerSession(
    private val request: PlayerRequest,
    private val controller: PlayerController,
    private val services: PlayerServices,
    private val local: MutableStateFlow<Local>,
    private val scope: CoroutineScope,
    private val saver: ProgressSaver,
) {
    private val current = MutableStateFlow<PlayingVideo?>(null)
    private var addOnSubtitles: Map<String, List<Subtitle>>? = null

    /** What the viewer picked by hand in the title playing, as it was when its video started. */
    private var picked: TitleChoices? = null
    private var starting: Job? = null
    private val detail = scope.async(start = CoroutineStart.LAZY) { loadDetail() }

    /** What is playing; null until the first start has prepared its video. */
    val playing: StateFlow<PlayingVideo?>
        get() = current

    /** The title's detail (its episodes), once; null when no add-on has it. */
    suspend fun detail(): MetaDetail? = detail.await()

    private suspend fun loadDetail(): MetaDetail? =
        (services.meta.meta(request.type, titleIdOf(request.videoId)).first() as? Outcome.Success)?.value

    /** Starts the release the stream list chose, or tells the screen there is none (the process was restarted). */
    fun startChosen() {
        val choice = services.chosen.get(request.videoId)
        if (choice == null) local.update { it.copy(noStream = true) }
        else begin(choice, request.videoId, StartAt.Prompt)
    }

    /** Starts [choice] for [videoId] at [at], replacing whatever is playing or still being started. */
    fun begin(choice: ChosenStream, videoId: String, at: StartAt) {
        starting?.cancel()
        starting = scope.launch { start(choice, videoId, at) }
    }

    private suspend fun start(choice: ChosenStream, videoId: String, at: StartAt) {
        val source = choice.stream.source as? StreamSource.Url
        if (source == null) {
            local.update { it.copy(noStream = true) }
            return
        }
        saver.save()
        saver.switchTo(videoId)
        services.chosen.set(choice)
        val release = choice.release
        local.update { it.freshFor(StartingUi(null, null, null, release?.let(::releaseUiOf)), release?.let(::aboutOf)) }
        val (saved, found, info) = lookUp(choice, videoId)
        saved?.title?.let(saver::know)
        info?.let(saver::know)
        val resumeAt = (at as? StartAt.Prompt)?.let { resumePositionMs(saved) }
        val askAt = resumeAt?.takeIf { services.preferences.preferences.first().playback.askBeforeResuming }
        addOnSubtitles = found
        picked = services.choices.choices.first().titles[titleIdOf(videoId)]
        controller.prepare(playbackRequestOf(choice, source, found, resumeAt ?: startOf(at), picked))
        current.value = PlayingVideo(videoId, choice)
        if (askAt != null) local.update { it.copy(resume = resumePromptOf(info, request.title, askAt)) }
        else controller.play()
    }

    /**
     * Opens what is playing again at [positionMs], with its subtitles: its link is asked for anew, and nothing else on
     * the screen changes. The engine keeps the speed and the playing or paused wish.
     */
    fun reopen(positionMs: Long) {
        val playing = current.value ?: return
        prepareAgain(playing.choice, positionMs)
    }

    /**
     * Plays [release] in place of what is playing, from [positionMs]: the failed one offered again with a fresh link,
     * or a lighter one when the connection can't keep up (see [SameSecond]).
     */
    suspend fun swap(release: Release, positionMs: Long) {
        val playing = current.value ?: return
        val playback = services.preferences.preferences.first().playback
        val choice = release.toChosen(playing.videoId, playing.choice.title, playback)
        services.chosen.set(choice)
        current.value = PlayingVideo(playing.videoId, choice)
        local.update { it.copy(about = aboutOf(release)) }
        prepareAgain(choice, positionMs)
    }

    // The tracks heard and read are put back by SameSecond; the title's picks only start them as the first start did.
    private fun prepareAgain(choice: ChosenStream, positionMs: Long) {
        val source = choice.stream.source as? StreamSource.Url ?: return
        controller.prepare(playbackRequestOf(choice, source, addOnSubtitles, positionMs, picked))
    }

    private data class Found(
        val saved: WatchProgress?,
        val subtitles: Map<String, List<Subtitle>>?,
        val info: VideoInfo?,
    )

    private suspend fun lookUp(choice: ChosenStream, videoId: String): Found = coroutineScope {
        val info = async { withTimeoutOrNull(INFO_WAIT_MILLIS) { services.videoInfo.info(request.type, videoId) } }
        val saved = async { services.progress.progress(videoId).first() }
        val found = async { withTimeoutOrNull(SUBTITLE_WAIT_MILLIS) { addOnSubtitles(choice, videoId) } }
        launch { info.await()?.let(::learn) }
        Found(saved.await(), found.await(), info.await())
    }

    private suspend fun addOnSubtitles(choice: ChosenStream, videoId: String) =
        (services.subtitles.subtitles(request.type, videoId, subtitleExtrasOf(choice)) as? Outcome.Success)?.value

    /** What is now known of the video: its episode, and what the start screen shows of it. */
    private fun learn(info: VideoInfo) {
        local.update {
            it.copy(
                episode = info.episode?.label,
                headline = headlineOf(info),
                starting =
                    it.starting?.copy(
                        what = info.episode?.let(::episodeWhat),
                        logo = info.logo,
                        backdrop = info.backdrop,
                    ),
            )
        }
    }
}

/** What add-ons match subtitles by: the file's hash, size and name. */
private fun subtitleExtrasOf(choice: ChosenStream): Map<String, String> =
    with(choice.stream.hints) {
        listOfNotNull(
                videoHash?.let { "videoHash" to it },
                videoSize?.let { "videoSize" to it.toString() },
                filename?.let { "filename" to it },
            )
            .toMap()
    }
