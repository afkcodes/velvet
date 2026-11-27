package codes.afk.velvet.core.playback

import android.content.Context
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import codes.afk.velvet.core.common.Logger
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * [PlayerController] on Media3's ExoPlayer. The commands are thin: they hand work to the player and the state machine,
 * which rebuilds [state] from what the player reports.
 *
 * Owns a [MediaSession], so the remote's media keys, Bluetooth controls and the system's "Now playing" reach the player
 * while the player screen is open. There is no background service: the session lives and dies with this controller.
 *
 * [parts] are the ones [player] was built with ([ExoPlayers.create]): the stats read the buffer, the downloads, the
 * tracks' bitrates and the Dolby Vision conversion from them. [readAhead] fills the storage buffer ahead of the media
 * prepared, while this controller lives.
 */
@OptIn(UnstableApi::class)
internal class ExoPlayerController(
    private val context: Context,
    private val player: ExoPlayer,
    private val streamHeaders: StreamHeaders,
    private val clearKeyDrm: ClearKeyDrmProvider,
    scope: CoroutineScope,
    private val logger: Logger,
    private val tuning: PlaybackTuning = PlaybackTuning(),
    private val parts: EngineParts = EngineParts(),
    private val readAhead: ReadAhead? = null,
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
                dolbyVisionDecoders = { dolbyVisionDecoderNames },
                outputDevice = { PlaybackAudio.outputDevice(context) },
                parts = parts,
            )
            .also { it.listeners.forEach(player::addAnalyticsListener) }

    /** Where [PlayerSurface] lays the picture out; the stats say how large it is drawn. */
    internal val pictureLayout = PictureLayout()
    private val tracks = TrackSelection(player)
    private val machine = PlayerStateMachine(player, tracks, ownScope, logger).also { it.attach() }
    private val cueTracker = CueTracker().also(player::addListener)

    /**
     * Finds the picture's part of the frame ([pictureArea]). [PlayerSurface] gives it its source (a [SurfaceSampler] on
     * the surface showing the video) while it shows the video.
     */
    internal val pictureWatch =
        PictureAreaWatch(ownScope, { player.currentPosition }, { player.playbackState == Player.STATE_READY }, logger)
            .also(player::addListener)
    private var released = false

    init {
        readAhead?.open()
    }

    private var positionAtRelease = 0L

    override val state: StateFlow<PlayerState> = machine.state

    override val progress: StateFlow<PlaybackProgress> =
        every(PROGRESS_PERIOD_MS) { player.progress() }
            .stateIn(ownScope, SharingStarted.WhileSubscribed(), PlaybackProgress.Zero)

    override val diagnostics: StateFlow<PlaybackDiagnostics> =
        every(DIAGNOSTICS_PERIOD_MS) {
                collector.snapshot(player.readings(context, parts, pictureLayout, pictureWatch.area.value))
            }
            .stateIn(ownScope, SharingStarted.WhileSubscribed(), PlaybackDiagnostics.Empty)

    override val cues: StateFlow<SubtitleCues> = cueTracker.state

    override val pictureArea: StateFlow<PictureArea?> = pictureWatch.area

    /** When the video now prepared was prepared, on the player's clock: speed is measured again from there. */
    private var preparedAtMs = 0L
    /** Whether what was prepared last is a file (not an adaptive stream), whose downloads measure the connection. */
    private var playsFile = true

    // Told at every change of loading, the player's or the read-ahead's, for the window's edges, and each second, for
    // a window that fills mid-load. Loading counts only while the network is busy for the title
    // (EngineParts.networkBusy):
    // the read-ahead's downloads count, the player's reads from the storage buffer don't.
    override val sustainedSpeed: Flow<Long> = callbackFlow {
        val meter = SustainedSpeedMeter()
        val read = {
            val now = player.clock.elapsedRealtime()
            // Only a file measures the connection: the player pulls it as fast as the connection goes. An adaptive or
            // live stream downloads at its own pace (a live channel at its bitrate), which says nothing of the speed.
            val measures = playsFile && !player.isCurrentMediaItemLive
            val busy = measures && parts.networkBusy(player.isLoading)
            meter.update(preparedAtMs, now, parts.downloads.downloadedBytes, busy)?.let { trySend(it) }
        }
        val listener =
            object : Player.Listener {
                override fun onIsLoadingChanged(isLoading: Boolean) {
                    read()
                }
            }
        player.addListener(listener)
        launch { parts.readAhead.downloading.collect { read() } }
        launch {
            while (true) {
                read()
                delay(SPEED_TICK_MS)
            }
        }
        awaitClose { player.removeListener(listener) }
    }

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
        clearKeyDrm.scope = request.clearKey
        tracks.reset(request)
        preparedAtMs = player.clock.elapsedRealtime()
        playsFile = Util.inferContentTypeForUriAndMimeType(request.url.toUri(), null) == C.CONTENT_TYPE_OTHER
        collector.reset(request, atMs = preparedAtMs)
        cueTracker.reset()
        pictureWatch.onNewMedia()
        val item = MediaItems.of(request)
        if (ExoPlayers.canPlay(item)) {
            player.setMediaItem(item, request.startPositionMs)
            player.prepare()
            machine.onNewMedia()
            readAhead?.follow(ownScope, item.localConfiguration?.customCacheKey, request.url, machine.state)
        } else {
            // Never the link itself: it carries credentials.
            logger.warn(TAG, "prepare: the player has no module for this kind of link")
            player.clearMediaItems()
            readAhead?.stop()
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
        tuning.nightMode = adjustments.nightMode
        tuning.dialogueBoost = adjustments.dialogueBoost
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
        player.removeListener(pictureWatch)
        pictureWatch.release()
        collector.listeners.forEach(player::removeAnalyticsListener)
        readAhead?.close()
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
        const val SPEED_TICK_MS = 1_000L
    }
}

/** Reads a value now and every [periodMs] after, for as long as someone collects. */
private fun <T> every(periodMs: Long, read: () -> T): Flow<T> = flow {
    while (true) {
        emit(read())
        delay(periodMs)
    }
}

/**
 * What one snapshot of the stats reads off the player and the screen: the moment's buffer, tracks and counters, and the
 * picture's part of the frame ([area]).
 */
@OptIn(UnstableApi::class)
private fun ExoPlayer.readings(context: Context, parts: EngineParts, layout: PictureLayout, area: PictureArea?) =
    EngineReadings(
        bufferedMs = totalBufferedDuration,
        display = DisplayDiagnostics(currentDisplayMode(context), displayHdrFormats(context)),
        bufferedBytes = parts.allocator.totalBytesAllocated.toLong(),
        tracks = currentTracks,
        // The playback thread counts; this makes its counts visible here.
        videoCounters = videoDecoderCounters?.also { it.ensureUpdated() },
        videoSize = videoSize,
        layout = layout,
        pictureArea = area,
        nowMs = clock.elapsedRealtime(),
    )

private fun ExoPlayer.progress() =
    PlaybackProgress(
        positionMs = currentPosition,
        bufferedPositionMs = bufferedPosition,
        durationMs = duration.takeIf { it != C.TIME_UNSET },
    )
