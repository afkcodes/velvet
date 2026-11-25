package codes.afk.velvet.core.playback

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import codes.afk.velvet.core.common.Logger
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

/**
 * [PlayerController] on Media3's ExoPlayer. The commands are thin: they hand work to the player and the state machine,
 * which rebuilds [state] from what the player reports.
 *
 * Owns a [MediaSession], so the remote's media keys, Bluetooth controls and the system's "Now playing" reach the player
 * while the player screen is open. There is no background service: the session lives and dies with this controller.
 */
@OptIn(UnstableApi::class)
internal class ExoPlayerController(
    context: Context,
    private val player: ExoPlayer,
    private val streamHeaders: StreamHeaders,
    scope: CoroutineScope,
    private val logger: Logger,
    private val tuning: PlaybackTuning = PlaybackTuning(),
) : PlayerController {
    private val job = SupervisorJob(scope.coroutineContext[Job])
    private val ownScope = CoroutineScope(scope.coroutineContext + job)
    // Media3 refuses a second live session with the same id, so a controller that was never released can't take the
    // next one down with it.
    internal val session =
        MediaSession.Builder(context, player).setId("velvet-${sessionCount.incrementAndGet()}").build()
    private val dolbyVisionDecoderNames by lazy {
        DolbyVisionFallback.decodersOf(HardwareFirstSelector).map { it.name }.toSet()
    }
    private val collector =
        DiagnosticsCollector(
                deviceChannels = { PlaybackAudio.deviceChannels(context) },
                dolbyVisionDecoders = { dolbyVisionDecoderNames },
            )
            .also { it.listeners.forEach(player::addAnalyticsListener) }
    private val tracks = TrackSelection(player)
    private val machine = PlayerStateMachine(player, tracks, ownScope, logger).also { it.attach() }
    private val cueTracker = CueTracker().also(player::addListener)
    private var released = false
    private var positionAtRelease = 0L

    override val state: StateFlow<PlayerState> = machine.state

    override val progress: StateFlow<PlaybackProgress> =
        every(PROGRESS_PERIOD_MS) { player.progress() }
            .stateIn(ownScope, SharingStarted.WhileSubscribed(), PlaybackProgress.Zero)

    override val diagnostics: StateFlow<PlaybackDiagnostics> =
        every(DIAGNOSTICS_PERIOD_MS) {
                collector.snapshot(
                    player.totalBufferedDuration,
                    currentDisplayMode(context),
                    displayHdrFormats(context),
                )
            }
            .stateIn(ownScope, SharingStarted.WhileSubscribed(), PlaybackDiagnostics.Empty)

    override val cues: StateFlow<SubtitleCues> = cueTracker.state

    /** The player a [PlayerSurface] draws; only this module sees it. */
    internal val mediaPlayer: ExoPlayer
        get() = player

    override fun currentPositionMs(): Long = if (released) positionAtRelease else player.currentPosition

    override fun prepare(request: PlaybackRequest) {
        logger.debug(
            TAG,
            "prepare: ${request.subtitles.size} external subtitles, ${request.requestHeaders.size} headers",
        )
        streamHeaders.use(request)
        tracks.reset(request)
        collector.reset()
        cueTracker.reset()
        val item = MediaItems.of(request)
        if (ExoPlayers.canPlay(item)) {
            player.setMediaItem(item, request.startPositionMs)
            player.prepare()
            machine.onNewMedia()
        } else {
            // Never the link itself: it carries credentials.
            logger.warn(TAG, "prepare: the player has no module for this kind of link")
            player.clearMediaItems()
            machine.onNewMedia()
            machine.onRefused(PlaybackError.UnsupportedFormat)
        }
    }

    override fun play() = player.play()

    override fun pause() = player.pause()

    override fun seekTo(positionMs: Long) = player.seekTo(positionMs.coerceAtLeast(0))

    override fun seekBy(deltaMs: Long) {
        val target = player.currentPosition + deltaMs
        val duration = player.duration
        player.seekTo(if (duration == C.TIME_UNSET) target.coerceAtLeast(0) else target.coerceIn(0, duration))
    }

    override fun adjust(adjustments: PlaybackAdjustments) {
        player.setPlaybackSpeed(adjustments.speed)
        tuning.setAudioDelayMs(adjustments.audioDelayMs)
        tuning.setSubtitleDelayMs(adjustments.subtitleDelayMs)
    }

    override fun selectAudioTrack(id: TrackId) = tracks.selectAudio(id)

    override fun selectSubtitleTrack(id: TrackId?) = tracks.selectSubtitle(id)

    override fun retry() {
        player.prepare()
        machine.onRetry()
    }

    override fun release() {
        if (released) return
        positionAtRelease = player.currentPosition
        released = true
        machine.detach()
        player.removeListener(cueTracker)
        cueTracker.reset()
        collector.listeners.forEach(player::removeAnalyticsListener)
        job.cancel()
        // The session goes first: it holds the player until it is released.
        session.release()
        player.release()
    }

    private companion object {
        val sessionCount = AtomicInteger()
        const val TAG = "PlayerController"
        const val PROGRESS_PERIOD_MS = 250L
        const val DIAGNOSTICS_PERIOD_MS = 1_000L
    }
}

/** Reads a value now and every [periodMs] after, for as long as someone collects. */
private fun <T> every(periodMs: Long, read: () -> T): Flow<T> = flow {
    while (true) {
        emit(read())
        delay(periodMs)
    }
}

private fun ExoPlayer.progress() =
    PlaybackProgress(
        positionMs = currentPosition,
        bufferedPositionMs = bufferedPosition,
        durationMs = duration.takeIf { it != C.TIME_UNSET },
    )
