package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioSink
import codes.afk.velvet.core.common.Logger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** The media's length, or null while unknown (and for live streams). */
private val Player.durationMs: Long?
    get() = duration.takeIf { it != C.TIME_UNSET }

/**
 * Turns the player's events into [PlayerState]. One state is rebuilt from the player after every batch of events, so it
 * can't drift from what the player reports. Runs on the main thread, where the player's events arrive. [file] reads the
 * file prepared now.
 */
@OptIn(UnstableApi::class)
internal class PlayerStateMachine(
    private val player: ExoPlayer,
    private val tracks: TrackSelection,
    private val scope: CoroutineScope,
    private val logger: Logger,
    private val file: () -> MediaFile? = { null },
) : Player.Listener {
    private val mutableState = MutableStateFlow(PlayerState())
    private var options = TrackOptions.Empty
    private var chapters: List<Chapter> = emptyList()
    private var unplayableAudio: List<String> = emptyList()
    private var hasPlayed = false
    private var error: PlaybackError? = null
    private var bufferingTicker: Job? = null
    private val audioOutput = AudioOutputWatch { refresh() }
    private val noPicture =
        FirstFrameWatchdog(player, scope, logger) {
            // Stopping keeps the position and lets a retry prepare again; the sound must not play behind the error.
            player.stop()
            error = PlaybackError.UnsupportedFormat
            refresh()
        }

    val state: StateFlow<PlayerState>
        get() = mutableState

    fun attach() {
        player.addListener(this)
        player.addAnalyticsListener(audioOutput)
    }

    fun detach() {
        player.removeListener(this)
        player.removeAnalyticsListener(audioOutput)
        bufferingTicker?.cancel()
        noPicture.cancel()
        mutableState.value = PlayerState()
    }

    /** New media was handed to the player: forget how the last one went. */
    fun onNewMedia() {
        hasPlayed = false
        options = TrackOptions.Empty
        chapters = emptyList()
        unplayableAudio = emptyList()
        audioOutput.reset()
        onRetry()
    }

    /** The media was refused before the player saw it, for [error]: the screen says why at once. */
    fun onRefused(error: PlaybackError) {
        this.error = error
        refresh()
    }

    /** The same media is being prepared again after an error. */
    fun onRetry() {
        error = null
        noPicture.reset()
        refresh()
    }

    override fun onRenderedFirstFrame() {
        noPicture.onFirstFrame()
        refresh()
    }

    override fun onEvents(player: Player, events: Player.Events) {
        if (events.contains(Player.EVENT_IS_PLAYING_CHANGED) && player.isPlaying) hasPlayed = true
        if (events.contains(Player.EVENT_TRACKS_CHANGED)) readTracks()
        // The chapters come with the tracks, and those at or past the end go once the length is known.
        if (events.containsAny(Player.EVENT_TRACKS_CHANGED, Player.EVENT_TIMELINE_CHANGED)) {
            chapters = chaptersOf(player.currentTracks, player.durationMs)
        }
        refresh()
    }

    private fun readTracks() {
        options = tracks.options()
        val unplayable = player.currentTracks.unplayableAudio()
        if (unplayable.isNotEmpty() && unplayable != unplayableAudio) {
            logger.warn(TAG, "no audio track can play here: ${unplayable.joinToString()}")
        }
        unplayableAudio = unplayable
        tracks.applyDefaults(options)
    }

    override fun onPlayerError(error: PlaybackException) {
        // The error code name is a constant such as ERROR_CODE_IO_BAD_HTTP_STATUS; the message may carry the link.
        logger.warn(TAG, "playback failed: ${error.errorCodeName}")
        this.error = PlaybackErrors.map(error)
        refresh()
    }

    private fun refresh() {
        val status =
            StatusMapping.status(
                playbackState = player.playbackState,
                isPlaying = player.isPlaying,
                playWhenReady = player.playWhenReady,
                hasPlayed = hasPlayed,
                error = error,
                bufferedAheadMs = player.bufferedPosition - player.currentPosition,
            )
        mutableState.value =
            PlayerState(
                status = status,
                durationMs = player.durationMs,
                audioTracks = options.audio,
                subtitleTracks = options.subtitles,
                chapters = chapters,
                unplayableAudio = unplayableAudio,
                videoAspectRatio = player.videoSize.displayAspect(),
                audioPassthrough = audioOutput.passthrough,
                file = file(),
            )
        keepBufferingProgressMoving(status)
        noPicture.check(hasError = error != null)
    }

    // The player sends no event while the buffer fills, so the percentage is polled for as long as it is shown.
    private fun keepBufferingProgressMoving(status: PlaybackStatus) {
        if (status !is PlaybackStatus.Buffering) {
            bufferingTicker?.cancel()
            bufferingTicker = null
        } else if (bufferingTicker == null) {
            bufferingTicker = scope.launch {
                while (true) {
                    delay(BUFFERING_REFRESH_MS)
                    refresh()
                }
            }
        }
    }

    private companion object {
        const val TAG = "PlayerController"
        const val BUFFERING_REFRESH_MS = 250L
    }
}

/**
 * Whether the sound goes out as a bitstream ([passesThrough]), learned each time the audio output opens: at the start,
 * and again when another track or a device change opens it anew. [onChange] is told when that changes.
 */
@OptIn(UnstableApi::class)
internal class AudioOutputWatch(private val onChange: () -> Unit) : AnalyticsListener {
    var passthrough: Boolean = false
        private set

    /** New media: unknown again until its output opens, and taken as decoded meanwhile. */
    fun reset() {
        passthrough = false
    }

    override fun onAudioTrackInitialized(
        eventTime: AnalyticsListener.EventTime,
        audioTrackConfig: AudioSink.AudioTrackConfig,
    ) {
        val now = passesThrough(audioTrackConfig.encoding)
        if (now == passthrough) return
        passthrough = now
        onChange()
    }
}
