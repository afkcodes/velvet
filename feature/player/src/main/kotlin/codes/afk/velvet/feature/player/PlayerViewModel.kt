package codes.afk.velvet.feature.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.ChosenStream
import codes.afk.velvet.core.data.ChosenStreamHolder
import codes.afk.velvet.core.data.PreferencesRepository
import codes.afk.velvet.core.data.ProgressRepository
import codes.afk.velvet.core.data.SubtitleRepository
import codes.afk.velvet.core.data.VideoInfoLoader
import codes.afk.velvet.core.data.label
import codes.afk.velvet.core.data.mergeSubtitles
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.StreamSource
import codes.afk.velvet.core.playback.PlaybackProgress
import codes.afk.velvet.core.playback.PlaybackRequest
import codes.afk.velvet.core.playback.PlaybackStatus
import codes.afk.velvet.core.playback.PlayerController
import codes.afk.velvet.core.playback.PlayerControllerFactory
import codes.afk.velvet.core.playback.SubtitleCues
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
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
import kotlinx.coroutines.withTimeoutOrNull

private const val STOP_TIMEOUT_MILLIS = 5_000L

/** "Start over" is offered for this long after a resumed start. */
internal const val RESUME_OFFER_MILLIS = 8_000L

/** Add-on subtitles are waited for this long before playback starts without them. */
internal const val SUBTITLE_WAIT_MILLIS = 2_000L

/** The video to play. The release itself is in [ChosenStreamHolder], never in a navigation key. */
internal data class PlayerRequest(val type: ContentType, val videoId: String, val title: String)

@OptIn(ExperimentalCoroutinesApi::class) // flatMapLatest: the overlay's diagnostics are collected only while it is on
@HiltViewModel(assistedFactory = PlayerViewModel.Factory::class)
internal class PlayerViewModel
@AssistedInject
constructor(
    @Assisted private val request: PlayerRequest,
    controllerFactory: PlayerControllerFactory,
    private val chosen: ChosenStreamHolder,
    private val progress: ProgressRepository,
    private val subtitles: SubtitleRepository,
    private val videoInfo: VideoInfoLoader,
    private val preferences: PreferencesRepository,
) : ViewModel() {
    @AssistedFactory
    interface Factory {
        fun create(request: PlayerRequest): PlayerViewModel
    }

    private val controller: PlayerController = controllerFactory.create(viewModelScope)
    private val saver = ProgressSaver(controller, progress, request.videoId, request.type, request.title)

    /** The controls, panels and lock: what the touch and the remote do to the screen. */
    val controls = ControlsModel()

    /** Play, seek, tracks: what they do to the playback. */
    val transport: TransportActions = TransportModel(controller, controls)

    /** Position and buffer, a few times a second: for the scrub bar, never part of [state]. */
    val progressFlow: StateFlow<PlaybackProgress>
        get() = controller.progress

    /** The subtitles to draw now. */
    val cues: StateFlow<SubtitleCues>
        get() = controller.cues

    /** What the video surface draws. */
    val surface: PlayerController
        get() = controller

    private val stats: Flow<List<StatRow>?> =
        controls.local
            .map { it.statsOn }
            .distinctUntilChanged()
            .flatMapLatest { on -> if (on) controller.diagnostics.map(::statsOf) else flowOf(null) }

    val state: StateFlow<PlayerUiState> =
        combine(controls.local, controller.state, stats) { local, engine, stats ->
                val pickers = trackPickers(engine)
                PlayerUiState(
                    title = request.title,
                    episode = local.episode,
                    playback = if (local.noStream) PlaybackUi.NoStream else engine.status.toUi(),
                    durationMs = engine.durationMs,
                    controlsVisible = local.controlsVisible,
                    locked = local.locked,
                    panel = local.panel,
                    audioTracks = pickers.audio.toImmutableList(),
                    subtitleTracks = pickers.subtitles.toImmutableList(),
                    audioLabel = pickers.audioLabel,
                    subtitleLabel = pickers.subtitleLabel,
                    resume = local.resume,
                    stats = stats?.toImmutableList(),
                    videoFrame = local.videoFrame,
                )
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), PlayerUiState(request.title))

    init {
        viewModelScope.launch { start() }
        viewModelScope.launch { watchStatus() }
        viewModelScope.launch { controls.hideWhenIdle(controller.state.map { it.status == PlaybackStatus.Playing }) }
        viewModelScope.launch { saver.saveWhilePlaying() }
        viewModelScope.launch { learnVideoFrame() }
    }

    private suspend fun start() {
        val choice = chosen.get(request.videoId)
        val source = choice?.stream?.source as? StreamSource.Url
        if (choice == null || source == null) {
            controls.local.update { it.copy(noStream = true) }
            return
        }
        viewModelScope.launch { learnVideoInfo() }
        val (saved, found) =
            coroutineScope {
                val saved = async { progress.progress(request.videoId).first() }
                val found = async { withTimeoutOrNull(SUBTITLE_WAIT_MILLIS) { addOnSubtitles(choice) } }
                saved.await() to found.await()
            }
        // "Resume where I left off" is a setting: off, every video starts at the beginning.
        val resumeAt = resumePositionMs(saved).takeIf { preferences.preferences.first().playback.resume }
        saved?.title?.let(saver::know)
        controller.prepare(
            PlaybackRequest.of(
                source = source,
                hints = choice.stream.hints,
                title = choice.title,
                subtitles = mergeSubtitles(choice.subtitles, found.orEmpty(), choice.preferredSubtitleLanguages),
                startPositionMs = resumeAt ?: 0,
                preferredAudioLanguages = choice.preferredAudioLanguages,
                preferredSubtitleLanguages = choice.preferredSubtitleLanguages,
            )
        )
        controller.play()
        if (resumeAt != null) offerStartOver(resumeAt)
    }

    private suspend fun addOnSubtitles(choice: ChosenStream) =
        (subtitles.subtitles(request.type, request.videoId, subtitleExtrasOf(choice)) as? Outcome.Success)?.value

    private suspend fun offerStartOver(positionMs: Long) {
        controls.local.update { it.copy(resume = ResumeOffer(timeLabel(positionMs))) }
        delay(RESUME_OFFER_MILLIS)
        controls.local.update { it.copy(resume = null) }
    }

    private suspend fun learnVideoInfo() {
        val info = videoInfo.info(request.type, request.videoId) ?: return
        controls.local.update { it.copy(episode = info.episode?.label) }
        saver.know(info)
    }

    /**
     * Waits for the first frame size and rate, which the display's mode is matched to (on TV). With "match the frame
     * rate" off in Settings the frame is never reported, so the display is left alone.
     */
    private suspend fun learnVideoFrame() {
        if (!preferences.preferences.first().playback.matchFrameRate) return
        val video = controller.diagnostics.mapNotNull { it.video?.takeIf { video -> video.frameRate != null } }.first()
        controls.local.update {
            it.copy(videoFrame = VideoFrame(checkNotNull(video.frameRate), video.widthPx, video.heightPx))
        }
    }

    /**
     * Saves at the moments that matter (pausing, an error, the end) and brings the controls back when playing stops.
     * Starting is noted, so a video that never played is not saved.
     */
    private suspend fun watchStatus() {
        var last: PlaybackStatus = PlaybackStatus.Idle
        controller.state
            .map { it.status }
            .distinctUntilChanged()
            .collect { status ->
                val wasPlaying = last == PlaybackStatus.Playing
                if (status == PlaybackStatus.Playing) saver.markStarted()
                if (stoppedPlaying(status, wasPlaying)) controls.local.update { it.copy(controlsVisible = true) }
                if (shouldSave(status, wasPlaying)) saver.save(status)
                last = status
            }
    }

    /** The screen left the foreground: nobody is watching, so pause, and save where they were. */
    fun onStopped() {
        controller.pause()
        viewModelScope.launch { saver.save() }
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
