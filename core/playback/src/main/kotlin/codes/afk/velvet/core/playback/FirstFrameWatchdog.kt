package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import codes.afk.velvet.core.common.Logger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * A picture that never comes is an error, not an endless wait. A video decoder that accepts a stream it can't really
 * play (a Dolby Vision profile it lacks) holds the player in the buffering state with a full buffer, or in the ready
 * state with nothing drawn, and the player reports no error at all. So when the viewer wants to play, a video track is
 * selected, the screen has a surface, the data needed to start is in (so it isn't a slow connection) and still no frame
 * has been drawn after [TIMEOUT_MS], [onNoPicture] is called. Pausing, buffering for data, audio-only media, a closed
 * surface and a first frame all stop the clock; resuming restarts it.
 *
 * Call [check] after every change to the player; the timeout runs on [scope], so a test moves it with a fake clock.
 */
@OptIn(UnstableApi::class)
internal class FirstFrameWatchdog(
    private val player: ExoPlayer,
    private val scope: CoroutineScope,
    private val logger: Logger,
    private val onNoPicture: () -> Unit,
) {
    private var renderedFirstFrame = false
    private var timeout: Job? = null

    /** The media was prepared (again): wait for a picture anew. */
    fun reset() {
        renderedFirstFrame = false
    }

    fun onFirstFrame() {
        renderedFirstFrame = true
    }

    fun cancel() {
        timeout?.cancel()
        timeout = null
    }

    /** Starts the clock when the player is waiting for a picture and stops it when it is not. */
    fun check(hasError: Boolean) {
        if (hasError || !waitingForPicture()) {
            cancel()
        } else if (timeout == null) {
            timeout = scope.launch {
                delay(TIMEOUT_MS)
                if (waitingForPicture()) fail()
            }
        }
    }

    private fun waitingForPicture(): Boolean =
        !renderedFirstFrame &&
            player.playWhenReady &&
            player.surfaceSize != Size.ZERO &&
            player.currentTracks.isTypeSelected(C.TRACK_TYPE_VIDEO) &&
            when (player.playbackState) {
                Player.STATE_READY -> true
                Player.STATE_BUFFERING ->
                    player.bufferedPosition - player.currentPosition >= BufferPolicy.START_BUFFER_MS
                else -> false
            }

    private fun fail() {
        // Never the link or the title: only that it happened.
        logger.warn(TAG, "no picture after ${TIMEOUT_MS / MS_PER_SECOND} s of playing: giving up")
        timeout = null
        onNoPicture()
    }

    private companion object {
        const val TAG = "PlayerController"
        const val MS_PER_SECOND = 1_000L

        /**
         * Hardware decoders show the first frame within about a second of getting data (a slow Fire TV Stick with a 4K
         * stream, a couple of seconds at worst). 6 s is three times that worst case, short enough that a viewer isn't
         * left looking at a spinner and long enough to never fail a picture that was only slow.
         */
        const val TIMEOUT_MS = 6_000L
    }
}
