package codes.afk.velvet.feature.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import codes.afk.velvet.core.data.playedReleaseOf
import codes.afk.velvet.core.data.titleIdOf
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.SubtitleStyle
import codes.afk.velvet.core.playback.PlaybackProgress
import codes.afk.velvet.core.playback.PlaybackStatus
import codes.afk.velvet.core.playback.PlayerController
import codes.afk.velvet.core.playback.PlayerControllerFactory
import codes.afk.velvet.core.playback.SubtitleCues
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val STOP_TIMEOUT_MILLIS = 5_000L

/**
 * The video to play. The release itself is in the chosen-stream holder, never in a navigation key. [resume] says the
 * viewer already chose to resume, so the saved place plays without the question.
 */
internal data class PlayerRequest(
    val type: ContentType,
    val videoId: String,
    val title: String,
    val resume: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class) // flatMapLatest: the overlay's diagnostics are collected only while it is on
@HiltViewModel(assistedFactory = PlayerViewModel.Factory::class)
internal class PlayerViewModel
@AssistedInject
constructor(
    @Assisted private val request: PlayerRequest,
    controllerFactory: PlayerControllerFactory,
    private val services: PlayerServices,
) : ViewModel() {
    @AssistedFactory
    interface Factory {
        fun create(request: PlayerRequest): PlayerViewModel
    }

    private val controller: PlayerController = controllerFactory.create(viewModelScope)
    private val saver =
        ProgressSaver(
            controller,
            services.progress,
            request.videoId,
            request.type,
            request.title,
            ::rememberRelease,
            ::playsVideo,
        )

    /** The controls, panels and lock: what the touch and the remote do to the screen. */
    val controls = ControlsModel()

    private val local = controls.local
    private val session = PlayerSession(request, controller, services, local, viewModelScope, saver)
    private val sameSecond = SameSecond(controller, session, viewModelScope)
    private val linkRecovery = LinkRecoveryModel(request, controller, services, session, sameSecond, local)
    private val stepDown = StepDownModel(request, controller, services, session, sameSecond, local)
    private val placeholder = PlaceholderModel(request, controller, services, session, local)
    private val failure = FailureModel(request, controller, services, session, local, viewModelScope)
    private val upNext = UpNextModel(request, controller, services, session, local, viewModelScope)
    private val episodes =
        EpisodesModel(request, services, session, local, viewModelScope) { videoId ->
            upNext.found?.takeIf { it.videoId == videoId }?.release
        }
    private val tuningModel = TuningModel(controller, services, session, local, viewModelScope)
    private val skips =
        SkipModel(controller, local, session.playing.map { it?.videoId }, services.introTimings::timings)
    private val chapters = ChapterModel(controller, local)
    private val sources = SourcesModel(request, services, session, sameSecond, local, viewModelScope)
    private val cast = CastModel(request.type, services.casts, session.playing.map { it?.videoId }, local)

    /**
     * Play, seek, tracks, sources: what they do to the playback; a track picked by hand is remembered for the title.
     */
    val transport: TransportActions =
        TransportModel(
            controller,
            controls,
            PickMemory(
                controller,
                services.choices,
                { session.playing.value?.videoId?.let(::titleIdOf) },
                viewModelScope,
            ),
            sources,
        )

    /** The moments the player offers something: a failed release, the next episode, the episodes, a lighter release. */
    val moments: MomentActions = MomentModel(skips, controls, failure, upNext, episodes, stepDown)

    /** Speed, picture fit, sleep timer and delays. */
    val tuning: TuningActions = tuningModel

    /** Taps, double taps and swipes on the picture. */
    val gestures: GestureActions = GestureModel(viewModelScope, controller, controls)

    /** Position and buffer, a few times a second: for the scrub bar, never part of [state]. */
    val progressFlow: StateFlow<PlaybackProgress>
        get() = controller.progress

    /** The subtitles to draw now. */
    val cues: StateFlow<SubtitleCues>
        get() = controller.cues

    /** What the video surface draws. */
    val surface: PlayerController
        get() = controller

    private val stats: Flow<List<StatSection>?> =
        local.map { it.statsOn }.distinctUntilChanged().flatMapLatest { on -> if (on) liveStats() else flowOf(null) }

    // The engine's snapshot comes once a second while collected: the stats are built from it then, and only then.
    private fun liveStats(): Flow<List<StatSection>> = combine(controller.diagnostics, statsContext(), ::statsOf)

    /** What the stats tell besides the engine's diagnostics, changing only when one of its parts does. */
    private fun statsContext(): Flow<StatsContext> =
        combine(
            controller.state.map { Triple(it.unplayableAudio, it.durationMs, it.chapters.size) }.distinctUntilChanged(),
            local.map { Triple(it.about, it.tuning, it.steppedDown) }.distinctUntilChanged(),
            services.preferences.preferences.map { it.playback.matchFrameRate }.distinctUntilChanged(),
            services.speeds.current,
        ) { (unplayable, duration, chapters), (about, tuning, steppedDown), matchFrameRate, usualSpeed ->
            StatsContext(unplayable, duration, about, tuning, matchFrameRate, usualSpeed, steppedDown, chapters)
        }

    private val subtitleStyle: Flow<SubtitleStyle> =
        services.preferences.preferences.map { it.subtitleStyle }.distinctUntilChanged()

    val state: StateFlow<PlayerUiState> =
        combine(local, controller.state, stats, subtitleStyle) { local, engine, stats, style ->
                uiStateOf(request.title, local, engine, stats, style)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), PlayerUiState(request.title))

    init {
        session.startChosen()
        // First of those that follow the engine, so nothing acts on a placeholder's length or end before it is known.
        viewModelScope.launch { placeholder.run() }
        viewModelScope.launch { watchStatus() }
        viewModelScope.launch { controls.hideWhenIdle(controller.state.map { it.status == PlaybackStatus.Playing }) }
        viewModelScope.launch { controls.unlockWhenHeld() }
        viewModelScope.launch { controls.hideLockHintWhenIdle() }
        viewModelScope.launch { saver.saveWhilePlaying() }
        viewModelScope.launch { learnVideoFrame() }
        viewModelScope.launch { linkRecovery.run() }
        viewModelScope.launch { stepDown.run() }
        viewModelScope.launch { failure.run() }
        viewModelScope.launch { upNext.run() }
        viewModelScope.launch { upNext.resetOnTouch() }
        viewModelScope.launch { episodes.run() }
        viewModelScope.launch { tuningModel.run() }
        viewModelScope.launch { tuningModel.clearSleepAtTheEnd() }
        viewModelScope.launch { skips.run() }
        viewModelScope.launch { chapters.run() }
        viewModelScope.launch { cast.run() }
        viewModelScope.launch { sources.run() }
        viewModelScope.launch { learnConnectionSpeed() }
    }

    /** Whether what plays is the video, not a placeholder clip in its place. */
    private fun playsVideo(): Boolean = session.playing.value?.placeholder != true

    /**
     * Keeps the release a Resume of [videoId] plays again, as its progress is saved: the one the viewer chose (or Play
     * or Resume started), or another the player went on to after a failure; never a lighter one a step down switched to
     * ([PlayingVideo.resumeOn]).
     */
    private suspend fun rememberRelease(videoId: String) {
        val release = session.playing.value?.takeIf { it.videoId == videoId }?.resumeOn ?: return
        services.choices.rememberRelease(videoId, playedReleaseOf(release))
    }

    /**
     * Hands each sample of the speed the connection sustains while this plays to what remembers it (ranking's), and to
     * the step down, which watches whether it keeps up with the release.
     */
    private suspend fun learnConnectionSpeed() {
        controller.sustainedSpeed.collect {
            stepDown.onSpeed(it)
            services.speeds.record(it)
        }
    }

    /**
     * Waits for the first frame size and rate, which the display's mode is matched to (on the phone, while nothing is
     * drawn over the film). With "match the frame rate" off in Settings the frame is never reported, so no mode is
     * asked for.
     */
    private suspend fun learnVideoFrame() {
        if (!services.preferences.preferences.first().playback.matchFrameRate) return
        val video = controller.diagnostics.mapNotNull { it.video?.takeIf { video -> video.frameRate != null } }.first()
        local.update { it.copy(videoFrame = VideoFrame(checkNotNull(video.frameRate), video.widthPx, video.heightPx)) }
    }

    /**
     * Saves at the moments that matter (pausing, an error, the end) and brings the controls back when playing stops.
     * Starting is noted, so a video that never played is not saved.
     */
    private suspend fun watchStatus() {
        var last: PlaybackStatus = PlaybackStatus.Idle
        // A refused link being mended by itself is not an error to save at or to bring the controls back for.
        combine(controller.state.map { it.status }, local.map { it.linkStage }, PlaybackStatus::shownAt)
            .distinctUntilChanged()
            .collect { status ->
                val wasPlaying = last == PlaybackStatus.Playing
                if (status == PlaybackStatus.Playing) {
                    saver.markStarted()
                    local.update { if (it.hasPlayed) it else it.copy(hasPlayed = true) }
                }
                if (stoppedPlaying(status, wasPlaying)) local.update { it.copy(controlsVisible = true) }
                if (shouldSave(status, wasPlaying)) saver.save(status)
                last = status
            }
    }

    /**
     * The screen left the foreground (or its picture-in-picture window was closed): nobody is watching, so pause, and
     * save where they were. The save is finished even if the screen goes away meanwhile, as it does when the system
     * removes a closed picture-in-picture window's task.
     */
    fun onStopped() {
        controller.pause()
        viewModelScope.launch { withContext(NonCancellable) { saver.save() } }
    }

    /** The viewer is leaving: pause and save first, so the position is written before the screen goes. */
    fun onLeave(then: () -> Unit) {
        viewModelScope.launch {
            controller.pause()
            saver.save()
            then()
        }
    }

    override fun onCleared() {
        controller.release()
    }
}

/** Playback was going and is not any more, or failed: the controls should be there for what to do next. */
private fun stoppedPlaying(status: PlaybackStatus, wasPlaying: Boolean): Boolean =
    status is PlaybackStatus.Error || (wasPlaying && status != PlaybackStatus.Playing)

private fun shouldSave(status: PlaybackStatus, wasPlaying: Boolean): Boolean =
    when (status) {
        PlaybackStatus.Paused -> wasPlaying
        PlaybackStatus.Ended,
        is PlaybackStatus.Error -> true
        else -> false
    }
