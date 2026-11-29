package codes.afk.velvet.core.playback

import android.content.Context
import codes.afk.velvet.core.common.Logger
import codes.afk.velvet.core.model.PlaybackRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * The only way features talk to playback (AGENTS.md rule 5). State comes out as flows, commands go in as functions.
 *
 * Everything is for the main thread: call the commands from it and collect the flows on it; the engine's own looper is
 * the main looper. A controller plays one thing at a time; [prepare] replaces what was prepared. After [release] the
 * controller is dead, and its flows stop updating.
 */
public interface PlayerController {
    /** Where playback is, and the tracks of the current media. Changes only when something a screen shows changes. */
    public val state: StateFlow<PlayerState>

    /**
     * Position, buffered position and duration, a few times a second while someone collects. Use it for progress bars;
     * use [currentPositionMs] for anything that reads once.
     */
    public val progress: StateFlow<PlaybackProgress>

    /** Facts for the stats overlay, about once a second while someone collects. */
    public val diagnostics: StateFlow<PlaybackDiagnostics>

    /**
     * The download speed the connection sustains, in bits per second: one sample for every 10 seconds the player spends
     * loading (while its buffer is full the connection is idle, and that is not counted), leaving out each video's
     * first 3 seconds. Measured only while collected.
     */
    public val sustainedSpeed: Flow<Long>

    /**
     * The subtitles to draw right now, text and pictures, for the screen to lay out in Velvet's own style: the player's
     * surface shows only the video.
     */
    public val cues: StateFlow<SubtitleCues>

    /**
     * The part of the video's frame its picture fills, for a film encoded with black bars in its frame (a 2.39:1 film
     * stored at 16:9): measured from a handful of small copies of the frame on screen, early in each video and after a
     * seek, and settled once several agree. [PictureArea.Whole] when the frame has none. Null while it is not known:
     * before it settles, while no [PlayerSurface] shows the video, when the picture can't be copied (protected
     * content), or when the copies disagree. A new video starts unknown; a seek can only widen it. [PlayerSurface]'s
     * Fit fits this part to the screen.
     */
    public val pictureArea: StateFlow<PictureArea?>

    /** The playback position right now. Cheap: reads one number, so it can be called every frame or on a timer. */
    public fun currentPositionMs(): Long

    /** Opens [request] and prepares it from its start position. Does not start playing; call [play]. */
    public fun prepare(request: PlaybackRequest)

    public fun play()

    public fun pause()

    public fun seekTo(positionMs: Long)

    /** Seeks forward by [deltaMs], or back when it is negative, staying within the media. */
    public fun seekBy(deltaMs: Long)

    /** Plays the audio track [id] from the current [PlayerState.audioTracks]. Overrides the preferred languages. */
    public fun selectAudioTrack(id: TrackId)

    /** Shows the subtitle track [id] from the current [PlayerState.subtitleTracks], or none when [id] is null. */
    public fun selectSubtitleTrack(id: TrackId?)

    /** Applies [adjustments] now and to everything prepared after it. */
    public fun adjust(adjustments: PlaybackAdjustments)

    /** After a [PlaybackStatus.Error] that offers [Recovery.RETRY]: tries again from the position where it stopped. */
    public fun retry()

    /** Releases the decoders, the media session and the connection. Call it when leaving the player. */
    public fun release()
}

/**
 * How the viewer wants the film to play.
 *
 * @property speed times the normal rate (0.5 to 2); the sound keeps its pitch.
 * @property audioDelayMs how far the sound is held back against the picture (negative: played earlier), for speakers or
 *   a receiver that add their own delay.
 * @property subtitleDelayMs how much later each subtitle is shown (negative: earlier).
 * @property nightMode loud scenes evened out, for quiet listening: a compressor that brings explosions down and quiet
 *   lines up. Only sound Velvet decodes can be shaped, never sound passed through to a receiver
 *   ([PlayerState.audioPassthrough]).
 * @property dialogueBoost voices raised over music and effects (the centre channel, or the voice band of what left and
 *   right share). Likewise only for sound Velvet decodes.
 * @property handMultichannelToSystem a listening test only the profile build offers: decoded 5.1 and 7.1 go to the
 *   system as they are, its own downmix rendering them for the device (a Dolby device's, say), where Velvet would mix
 *   them to stereo or fold 7.1 into 5.1 itself. Everything else about the sound stays. A release never sets it.
 */
public data class PlaybackAdjustments(
    val speed: Float = 1f,
    val audioDelayMs: Int = 0,
    val subtitleDelayMs: Int = 0,
    val nightMode: Boolean = false,
    val dialogueBoost: Boolean = false,
    val handMultichannelToSystem: Boolean = false,
)

/** Makes the controller of a player screen. A seam so screens can be tested with a controller that plays nothing. */
public fun interface PlayerControllerFactory {
    /** A new controller whose coroutines run in [scope] (main dispatcher). */
    public fun create(scope: CoroutineScope): PlayerController
}

/**
 * How a player fills the storage buffer ahead of where it reads: the process's [storage] buffer, how many connections
 * at once each host is fetched over ([parallel]), and the warm-up that may be getting the media ready ([warmer]), which
 * stops when the player opens it.
 */
internal class StorageFill(
    val storage: MediaStorage,
    val parallel: ParallelDownloads,
    val warmer: StorageWarmer? = null,
)

/**
 * Creates Velvet's Media3 engine behind [PlayerController], reading through the process's storage buffer and filling it
 * ahead ([ReadAhead]) as [fill] says; without it, it reads only from the network. Its opens of a link go straight to
 * where the link last led, as the process remembers it ([redirects]).
 *
 * @param scope owns the controller's coroutines; its dispatcher must be the main one. The controller never outlives it.
 */
internal fun createPlayerController(
    context: Context,
    scope: CoroutineScope,
    logger: Logger,
    fill: StorageFill? = null,
    redirects: RedirectMemory = RedirectMemory(),
): PlayerController {
    val appContext = context.applicationContext
    val headers = StreamHeaders()
    val clearKeyDrm = ClearKeyDrmProvider()
    val tuning = PlaybackTuning()
    val parts = EngineParts(start = StartTrace(logger))
    val readAhead = fill?.let {
        ReadAhead(it.storage, ExoPlayers.upstream(headers, parts, redirects, logger), parts, it.parallel, logger)
    }
    return ExoPlayerController(
        appContext,
        ExoPlayers.create(appContext, headers, clearKeyDrm, logger, tuning, parts, fill?.storage, redirects),
        headers,
        clearKeyDrm,
        scope,
        logger,
        tuning,
        parts,
        readAhead,
        redirects,
        fill?.warmer,
        answerWithinMs = ExoPlayerController.NO_ANSWER_MS,
    )
}
