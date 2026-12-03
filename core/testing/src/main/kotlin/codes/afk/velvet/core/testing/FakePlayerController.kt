package codes.afk.velvet.core.testing

import codes.afk.velvet.core.model.PlaybackRequest
import codes.afk.velvet.core.playback.PictureArea
import codes.afk.velvet.core.playback.PlaybackAdjustments
import codes.afk.velvet.core.playback.PlaybackDiagnostics
import codes.afk.velvet.core.playback.PlaybackProgress
import codes.afk.velvet.core.playback.PlaybackStatus
import codes.afk.velvet.core.playback.PlayerController
import codes.afk.velvet.core.playback.PlayerControllerFactory
import codes.afk.velvet.core.playback.PlayerState
import codes.afk.velvet.core.playback.SubtitleCues
import codes.afk.velvet.core.playback.TrackChoices
import codes.afk.velvet.core.playback.TrackId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * A [PlayerController] that plays nothing: a test sets [state], [progress], [diagnostics] and [cues] as the engine
 * would report them, and reads what the screen asked for from [commands] and [prepared]. The transport commands do what
 * the real ones do to the state a screen sees: play and pause change the status, seeking moves the position.
 */
public class FakePlayerController private constructor(private val tracks: RecordingTracks) :
    PlayerController, TrackChoices by tracks {
    public constructor() : this(RecordingTracks())

    private val stateFlow = MutableStateFlow(PlayerState())
    private val progressFlow = MutableStateFlow(PlaybackProgress(0, 0, null))
    private val diagnosticsFlow = MutableStateFlow(EMPTY_DIAGNOSTICS)
    private val cuesFlow = MutableStateFlow(SubtitleCues.None)

    /** What the screen asked for, in order: `play`, `pause`, `seekTo(1000)`, `seekBy(-10000)`, `retry`, ... */
    public val commands: MutableList<String>
        get() = tracks.commands

    /** Every request the screen prepared. */
    public val prepared: MutableList<PlaybackRequest> = mutableListOf()

    /** Every adjustment the screen made, whole (night mode and dialogue boost included), in order. */
    public val adjusted: MutableList<PlaybackAdjustments> = mutableListOf()

    /** Where playback is right now; [currentPositionMs] reads it and the seek commands move it. */
    public var positionMs: Long = 0

    /** True once the screen released the controller. */
    public var released: Boolean = false
        private set

    override val state: StateFlow<PlayerState> = stateFlow
    override val progress: StateFlow<PlaybackProgress> = progressFlow
    override val diagnostics: StateFlow<PlaybackDiagnostics> = diagnosticsFlow
    override val cues: StateFlow<SubtitleCues> = cuesFlow

    /** Nothing is drawn, so no picture is measured: its part of the frame stays unknown. */
    override val pictureArea: StateFlow<PictureArea?> = MutableStateFlow(null)

    /** The sustained-speed samples the engine reports; emit one as the engine would after ten seconds of loading. */
    public val speedSamples: MutableSharedFlow<Long> = MutableSharedFlow()

    override val sustainedSpeed: Flow<Long> = speedSamples

    /** What the engine reports as the state, progress, diagnostics and cues; set them to report something new. */
    public var playerState: PlayerState
        get() = stateFlow.value
        set(value) {
            stateFlow.value = value
        }

    public var progressNow: PlaybackProgress
        get() = progressFlow.value
        set(value) {
            positionMs = value.positionMs
            progressFlow.value = value
        }

    public var diagnosticsNow: PlaybackDiagnostics
        get() = diagnosticsFlow.value
        set(value) {
            diagnosticsFlow.value = value
        }

    public var cuesNow: SubtitleCues
        get() = cuesFlow.value
        set(value) {
            cuesFlow.value = value
        }

    override fun currentPositionMs(): Long = positionMs

    override fun prepare(request: PlaybackRequest) {
        prepared += request
        commands += "prepare"
        positionMs = request.startPositionMs
        report(PlaybackStatus.Buffering(0))
    }

    override fun play() {
        commands += "play"
        // Like the engine: playing is wanted from now on, but a player still loading keeps loading.
        if (
            stateFlow.value.status.let {
                it == PlaybackStatus.Paused || it == PlaybackStatus.Ready || it == PlaybackStatus.Ended
            }
        ) {
            report(PlaybackStatus.Playing)
        }
    }

    override fun pause() {
        commands += "pause"
        report(PlaybackStatus.Paused)
    }

    override fun seekTo(positionMs: Long) {
        commands += "seekTo($positionMs)"
        this.positionMs = positionMs.coerceAtLeast(0)
    }

    override fun seekBy(deltaMs: Long) {
        commands += "seekBy($deltaMs)"
        positionMs = (positionMs + deltaMs).coerceAtLeast(0)
    }

    override fun adjust(adjustments: PlaybackAdjustments) {
        commands += "adjust(${adjustments.speed}, ${adjustments.audioDelayMs}, ${adjustments.subtitleDelayMs})"
        adjusted += adjustments
    }

    override fun retry() {
        commands += "retry"
        report(PlaybackStatus.Buffering(0))
    }

    /** Like the engine: nothing is prepared after. */
    override fun discard() {
        commands += "discard"
        playerState = PlayerState()
    }

    override fun release() {
        commands += "release"
        released = true
    }

    private companion object {
        val EMPTY_DIAGNOSTICS = PlaybackDiagnostics()
    }
}

/** The tracks a screen chose, recorded among its other [commands]. */
private class RecordingTracks : TrackChoices {
    val commands: MutableList<String> = mutableListOf()

    override fun selectAudioTrack(id: TrackId) {
        commands += "selectAudioTrack(${id.groupIndex}, ${id.trackIndex})"
    }

    override fun selectSubtitleTrack(id: TrackId?) {
        commands += "selectSubtitleTrack(${id?.let { "${it.groupIndex}, ${it.trackIndex}" }})"
    }
}

/** Reports [status] with the current duration and tracks kept. */
public fun FakePlayerController.report(status: PlaybackStatus) {
    playerState = playerState.copy(status = status)
}

/** Reports a whole new state, as the engine does after its events. */
public fun FakePlayerController.report(state: PlayerState) {
    playerState = state
}

/** Reports the position, buffered position and duration the progress bar shows. */
public fun FakePlayerController.report(progress: PlaybackProgress) {
    progressNow = progress
}

public fun FakePlayerController.report(diagnostics: PlaybackDiagnostics) {
    diagnosticsNow = diagnostics
}

public fun FakePlayerController.report(cues: SubtitleCues) {
    cuesNow = cues
}

/** A [PlayerControllerFactory] that hands out [controller], and remembers the scope it was created in. */
public class FakePlayerControllerFactory(public val controller: FakePlayerController = FakePlayerController()) :
    PlayerControllerFactory {
    /** The scope of the last [create], whose dispatcher a screen's coroutines run on. */
    public var scope: CoroutineScope? = null
        private set

    override fun create(scope: CoroutineScope): PlayerController {
        this.scope = scope
        return controller
    }
}
