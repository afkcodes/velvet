package codes.afk.velvet.feature.player

import codes.afk.velvet.core.addons.Release
import codes.afk.velvet.core.common.Logger
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.CastRepository
import codes.afk.velvet.core.data.ChosenStream
import codes.afk.velvet.core.data.ChosenStreamHolder
import codes.afk.velvet.core.data.ConnectionSpeedRepository
import codes.afk.velvet.core.data.IntroTimingsRepository
import codes.afk.velvet.core.data.MetaRepository
import codes.afk.velvet.core.data.NetworkMonitor
import codes.afk.velvet.core.data.Placeholders
import codes.afk.velvet.core.data.PlayerChoicesRepository
import codes.afk.velvet.core.data.PreferencesRepository
import codes.afk.velvet.core.data.ProgressRepository
import codes.afk.velvet.core.data.ReleaseFinder
import codes.afk.velvet.core.data.StartLookups
import codes.afk.velvet.core.data.VideoInfo
import codes.afk.velvet.core.data.label
import codes.afk.velvet.core.data.playbackRequestOf
import codes.afk.velvet.core.data.titleIdOf
import codes.afk.velvet.core.data.toChosen
import codes.afk.velvet.core.model.MetaDetail
import codes.afk.velvet.core.model.StartLead
import codes.afk.velvet.core.model.StreamSource
import codes.afk.velvet.core.model.Subtitle
import codes.afk.velvet.core.model.TitleChoices
import codes.afk.velvet.core.playback.PlayerController
import codes.afk.velvet.core.playback.StartWarmer
import java.time.Clock
import javax.inject.Inject
import kotlin.time.ComparableTimeMark
import kotlin.time.TimeSource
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

/**
 * Add-on subtitles are waited for this long before playback starts without them, when nothing asked for them ahead
 * (`StartLookups.warm`): side-loaded subtitles can't be added once the player has prepared.
 */
internal const val SUBTITLE_WAIT_MILLIS = 2_000L

/** What the add-on knows about the video (its names, its logo) is waited for this long; the start never waits on it. */
internal const val INFO_WAIT_MILLIS = 2_000L

/** Everything the player asks of the app's data layer, in one place so the ViewModel's constructor stays small. */
internal class PlayerServices
@Inject
constructor(
    val chosen: ChosenStreamHolder,
    val progress: ProgressRepository,
    val lookups: StartLookups,
    val preferences: PreferencesRepository,
    val meta: MetaRepository,
    val choices: PlayerChoicesRepository,
    val releases: ReleaseFinder,
    val introTimings: IntroTimingsRepository,
    val casts: CastRepository,
    val speeds: ConnectionSpeedRepository,
    val clock: Clock,
    val logger: Logger,
    val warmer: StartWarmer,
    val network: NetworkMonitor,
    val time: TimeSource.WithComparableMarks,
    val placeholders: Placeholders,
)

/** Where a video starts. */
internal sealed interface StartAt {
    /**
     * At the saved place when there is one worth resuming (else the beginning): the film waits paused on it for the
     * viewer's choice, or, with "Ask before resuming" off, plays from it at once. For starts that didn't say "resume":
     * Play from the sources, an episode, a poster.
     */
    data object Prompt : StartAt

    /**
     * At the saved place when there is one worth resuming (else the beginning), playing at once: the viewer tapped
     * something that said Resume, and that tap was the answer.
     */
    data object Resume : StartAt

    /** At [ms], playing at once: another release of the video picks up where the last one stopped. */
    data class Position(val ms: Long) : StartAt

    /** At the beginning, playing at once: the next episode. */
    data object Beginning : StartAt
}

/** Why another release (or the same one, from another link) takes the place of what plays, at the same second. */
internal enum class SwapReason {
    /** The release playing again, as its link was refused. */
    FreshLink,

    /** A lighter one: the connection can't keep up. */
    StepDown,

    /** The viewer chose it from the sources. */
    ByHand,
}

/** Starts [choice] for [videoId] at [at], replacing whatever is playing or still being started. */
internal fun PlayerSession.begin(choice: ChosenStream, videoId: String, at: StartAt) =
    beginFound(videoId, at) { choice }

/** The video being played and the release it plays in. */
internal data class PlayingVideo(
    val videoId: String,
    val choice: ChosenStream,
    /**
     * The release a Resume of the video plays again: the one started (chosen, Play's or Resume's pick, or another after
     * a failure), never a lighter one a step down switched to, which is about the connection at that moment (AGENTS.md
     * rule 11); the next Resume plays the original, and steps down again if it must.
     */
    val resumeOn: Release? = choice.release,
    /** The file opened is a placeholder clip, not the video (see [PlaceholderModel]): nothing of it is kept. */
    val placeholder: Boolean = false,
)

/**
 * Starts videos on the controller, one after another: the one the viewer chose, another release of it when it failed or
 * was a placeholder, the next episode, an episode picked from the list. Each start saves where the last one was, finds
 * the saved place and the add-ons' subtitles (from memory when they were asked for ahead), prepares at once, and plays,
 * or (for a saved place, when the viewer wants to be asked) waits for the viewer's answer. What the video is (its name,
 * its episode) is shown when it comes; the start never waits for it.
 *
 * Each start tells the engine what it took before prepare ([StartLead]), so the start's timeline runs from the viewer's
 * tap: the first from when its release was chosen and the player opened, the ones after from when they began.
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

    /** Where what was prepared last was asked to start. */
    private var asked: StartAt = StartAt.Beginning
    private val detail = scope.async(start = CoroutineStart.LAZY) { loadDetail() }

    /** When the player opened; the first start counts its opening until then, and later ones have none. */
    private var opened: ComparableTimeMark? = services.time.markNow()

    /** What is playing; null until the first start has prepared its video. */
    val playing: StateFlow<PlayingVideo?>
        get() = current

    /** The title's detail (its episodes), once; null when no add-on has it. */
    suspend fun detail(): MetaDetail? = detail.await()

    private suspend fun loadDetail(): MetaDetail? =
        (services.meta.meta(request.type, titleIdOf(request.videoId)).first() as? Outcome.Success)?.value

    /**
     * Starts the release the stream list chose, from its saved place without asking when the viewer chose to resume, or
     * tells the screen there is none (the process was restarted).
     */
    fun startChosen() {
        val choice = services.chosen.get(request.videoId)
        if (choice == null) local.update { it.copy(noStream = true) }
        else begin(choice, request.videoId, if (request.resume) StartAt.Resume else StartAt.Prompt)
    }

    /**
     * Starts [videoId] at [at] in what [find] comes back with, replacing whatever is playing or still being started or
     * found; nothing starts when it finds none.
     */
    fun beginFound(videoId: String, at: StartAt, find: suspend () -> ChosenStream?) {
        val begun = services.time.markNow()
        val openedAt = opened.also { opened = null }
        starting?.cancel()
        starting = scope.launch { find()?.let { start(it, videoId, at, Began(begun, openedAt)) } }
    }

    /**
     * Where the viewer wants what plays to start, for another release to start there: their answer, once they gave it.
     */
    val wanted: StartAt
        get() = if (asked == StartAt.Prompt) local.value.answered ?: asked else asked

    /** What was opened is, or isn't, a [placeholder] clip. */
    fun mark(placeholder: Boolean) = current.update { it?.copy(placeholder = placeholder) }

    /** When a start began, and when the player opened if it is the first. */
    private class Began(val at: ComparableTimeMark, val opened: ComparableTimeMark?)

    private suspend fun start(choice: ChosenStream, videoId: String, at: StartAt, began: Began) = coroutineScope {
        if (choice.stream.source !is StreamSource.Url) {
            local.update { it.copy(noStream = true) }
            return@coroutineScope
        }
        saver.save()
        saver.switchTo(videoId)
        services.chosen.set(choice)
        val release = choice.release
        // Another release of the same video: what the start screen says of the video stands.
        val before = local.value.starting.takeIf { current.value?.videoId == videoId }
        val about = StartingUi(before?.what, before?.logo, before?.backdrop, release?.let(::releaseUiOf))
        local.update { it.freshFor(about, release?.let(::aboutOf)) }
        val info = async { withTimeoutOrNull(INFO_WAIT_MILLIS) { services.lookups.info(request.type, videoId) } }
        val saved = services.progress.progress(videoId).first()
        saved?.title?.let(saver::know)
        launch { info.await()?.let(::learn) }
        val found = withTimeoutOrNull(SUBTITLE_WAIT_MILLIS) { services.lookups.subtitles(request.type, choice) }
        val resumeAt = if (at is StartAt.Prompt || at is StartAt.Resume) resumePositionMs(saved) else null
        val askAt = resumeAt?.takeIf {
            at is StartAt.Prompt && services.preferences.preferences.first().playback.askBeforeResuming
        }
        addOnSubtitles = found
        picked = services.choices.choices.first().titles[titleIdOf(videoId)]
        val lead = leadOf(choice, began)
        asked = at
        playbackRequestOf(choice, found, resumeAt ?: startOf(at), lead, picked)?.let(controller::prepare)
        current.value = PlayingVideo(videoId, choice)
        if (askAt != null) local.update { it.copy(resume = resumePromptOf(info.await(), request.title, askAt)) }
        else controller.play()
    }

    /**
     * What [choice]'s start took before prepare: from the tap until its release was chosen, from then until the player
     * opened (the first start only), and from then, or from when it [began], until now.
     */
    private fun leadOf(choice: ChosenStream, began: Began): StartLead {
        val chosen = choice.marks?.chosen
        val opening = began.opened?.let { opened -> chosen?.let { (opened - it).inWholeMilliseconds.coerceAtLeast(0) } }
        val since = began.opened ?: chosen?.takeIf { it < began.at } ?: began.at
        return StartLead(choice.marks?.choosingMs, opening, since.elapsedNow().inWholeMilliseconds)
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
     * Plays [release] in place of what is playing, from [positionMs], for [reason]: the failed one offered again with a
     * fresh link, a lighter one when the connection can't keep up, or the one the viewer chose (see [SameSecond]). A
     * step down leaves what a Resume plays again ([PlayingVideo.resumeOn]) as it was. Nothing is saved of one the
     * viewer chose until it plays, as it may open a placeholder clip.
     */
    suspend fun swap(release: Release, positionMs: Long, reason: SwapReason) {
        val playing = current.value ?: return
        val playback = services.preferences.preferences.first().playback
        val byHand = reason == SwapReason.ByHand || (reason == SwapReason.FreshLink && playing.choice.byHand)
        val choice = release.toChosen(playing.videoId, playing.choice.title, playback, byHand = byHand)
        if (reason == SwapReason.ByHand) {
            saver.save()
            saver.switchTo(playing.videoId)
        }
        val stepDown = reason == SwapReason.StepDown
        // The holder keeps what was chosen: a start later in this session plays that, not the lighter one.
        if (!stepDown) services.chosen.set(choice)
        current.value = PlayingVideo(playing.videoId, choice, if (stepDown) playing.resumeOn else release)
        local.update {
            it.copy(about = aboutOf(release), starting = it.starting?.copy(release = releaseUiOf(release)))
        }
        prepareAgain(choice, positionMs)
    }

    // The tracks heard and read are put back by SameSecond; the title's picks only start them as the first start did.
    private fun prepareAgain(choice: ChosenStream, positionMs: Long) {
        asked = StartAt.Position(positionMs)
        playbackRequestOf(choice, addOnSubtitles, positionMs, picked = picked)?.let(controller::prepare)
    }

    /** What is now known of the video: its episode, what the start screen shows of it, and its title for saving. */
    private fun learn(info: VideoInfo) {
        saver.know(info)
        local.update {
            it.copy(
                episode = info.episode?.label,
                headline = headlineOf(info),
                art = info.backdrop ?: it.art,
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
