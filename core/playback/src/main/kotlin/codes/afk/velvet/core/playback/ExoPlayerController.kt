package codes.afk.velvet.core.playback

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import codes.afk.velvet.core.common.Logger
import codes.afk.velvet.core.common.traced
import codes.afk.velvet.core.model.PlaybackRequest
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
 *
 * A start whose media sends no byte within [answerWithinMs] (its reads followed by [parts], so only the real engine's)
 * is taken as a refused link ([PlaybackError.SourceUnavailable]), which the player's link recovery mends, and where the
 * link last led is forgotten ([redirects]). A warm-up getting the media prepared ready stops ([warmer]): the player
 * reads what it stored.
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
    private val redirects: RedirectMemory? = null,
    private val warmer: StorageWarmer? = null,
    answerWithinMs: Long? = null,
    private val tracks: TrackSelection = TrackSelection(player),
) : PlayerController, TrackChoices by tracks {
    private val job = SupervisorJob(scope.coroutineContext[Job])
    private val ownScope = CoroutineScope(scope.coroutineContext + job)
    // Media3 refuses a second live session with the same id, so a controller that was never released can't take the
    // next one down with it. Its metadata is the title alone: no artwork, so the session never encodes a picture.
    internal val session =
        traced("player.session") {
            MediaSession.Builder(context, player).setId("velvet-${sessionCount.incrementAndGet()}").build()
        }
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

    /** What the storage buffer keeps the media prepared last under; null when it keeps nothing of it. */
    private var storageKey: String? = null

    /** Whether what was prepared last is a file (not an adaptive stream), whose downloads measure the connection. */
    private var playsFile = true
    private val machine = PlayerStateMachine(player, tracks, ownScope, logger, ::fileNow).also { it.attach() }
    private val cueTracker = CueTracker().also(player::addListener)

    /**
     * Finds the picture's part of the frame ([pictureArea]). [PlayerSurface] gives it its source (a [SurfaceSampler] on
     * the surface showing the video) while it shows the video.
     */
    internal val pictureWatch =
        PictureAreaWatch(ownScope, { player.currentPosition }, { player.playbackState == Player.STATE_READY }, logger)
            .also(player::addListener)
    private var released = false

    /** The link of the media prepared last, kept only to forget where it led when it answers nothing. */
    private var link: Uri? = null

    /** Waits for the first byte of the media prepared last, while it buffers with nothing else wrong. */
    private val answers = answerWithinMs?.let { withinMs ->
        val waiting = {
            player.playbackState == Player.STATE_BUFFERING && player.playerError == null && !parts.start.hasAnswer
        }
        AnswerWatch(ownScope, withinMs, waiting) {
            // Never the link itself: it carries credentials.
            logger.warn(TAG, "no answer from the link in ${withinMs / MS_PER_SECOND} s: taken as refused")
            link?.let { redirects?.forget(it) }
            player.stop()
            machine.onRefused(PlaybackError.SourceUnavailable(httpCode = null))
        }
    }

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

    private fun fileNow(): MediaFile? =
        if (playsFile && !player.isCurrentMediaItemLive) MediaFile(parts.cursor.fileBytes(storageKey)) else null

    /** The player a [PlayerSurface] draws; only this module sees it. */
    internal val mediaPlayer: ExoPlayer
        get() = player

    override fun currentPositionMs(): Long = if (released) positionAtRelease else player.currentPosition

    /** Traced as `player.prepare`: what the main thread does to hand the media to the player. */
    override fun prepare(request: PlaybackRequest): Unit =
        traced("player.prepare") {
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
            link = request.url.toUri()
            val item = MediaItems.of(request)
            val key = item.localConfiguration?.customCacheKey
            storageKey = key
            // A warm-up of this media stops now: the player reads what it stored, and fetches the rest itself.
            key?.let { warmer?.yieldTo(it) }
            if (ExoPlayers.canPlay(item)) {
                player.setMediaItem(item, request.startPositionMs)
                player.prepare()
                machine.onNewMedia()
                answers?.start()
                readAhead?.follow(ownScope, key, request.url, machine.state)
            } else {
                // Never the link itself: it carries credentials.
                logger.warn(TAG, "prepare: the player has no module for this kind of link")
                answers?.cancel()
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

    override fun retry() {
        player.prepare()
        machine.onRetry()
        answers?.start()
    }

    override fun discard() {
        answers?.cancel()
        player.pause()
        player.stop()
        player.clearMediaItems()
        readAhead?.discard(storageKey)
        storageKey = null
        machine.onNewMedia()
    }

    override fun release() {
        if (released) return
        positionAtRelease = player.currentPosition
        released = true
        answers?.cancel()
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

    companion object {
        /**
         * How long a start waits for its media's first byte before taking the link as refused: a debrid resolver asking
         * its service for a download link answers within a few seconds, while Media3 alone would wait 10 s to connect,
         * 20 s for each read and retry for half a minute more. The player's link recovery then opens the link again,
         * then asks the add-ons for a fresh one, then offers the next release.
         */
        const val NO_ANSWER_MS: Long = 8_000L

        private val sessionCount = AtomicInteger()
        private const val TAG = "PlayerController"
        private const val PROGRESS_PERIOD_MS = 250L
        private const val DIAGNOSTICS_PERIOD_MS = 1_000L
        private const val SPEED_TICK_MS = 1_000L
        private const val MS_PER_SECOND = 1_000L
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
