package codes.afk.velvet.core.playback

import androidx.media3.common.Player

/** Turns the engine's playback state into [PlaybackStatus]. Pure, so every combination is testable. */
internal object StatusMapping {
    private const val PERCENT = 100L

    /**
     * @param hasPlayed whether playback has started since the media was prepared; tells "ready to start" from "paused".
     * @param bufferedAheadMs how much is buffered past the position; negative after a seek beyond the buffer.
     */
    fun status(
        playbackState: Int,
        isPlaying: Boolean,
        playWhenReady: Boolean,
        hasPlayed: Boolean,
        error: PlaybackError?,
        bufferedAheadMs: Long,
    ): PlaybackStatus =
        when {
            error != null -> PlaybackStatus.Error(error)
            playbackState == Player.STATE_BUFFERING ->
                PlaybackStatus.Buffering(bufferingPercent(bufferedAheadMs, hasPlayed))
            playbackState == Player.STATE_ENDED -> PlaybackStatus.Ended
            playbackState == Player.STATE_READY -> ready(isPlaying, playWhenReady, hasPlayed)
            else -> PlaybackStatus.Idle
        }

    private fun ready(isPlaying: Boolean, playWhenReady: Boolean, hasPlayed: Boolean): PlaybackStatus =
        when {
            isPlaying -> PlaybackStatus.Playing
            playWhenReady || hasPlayed -> PlaybackStatus.Paused
            else -> PlaybackStatus.Ready
        }

    // Progress toward the amount the load control waits for before (re)starting playback.
    private fun bufferingPercent(bufferedAheadMs: Long, hasPlayed: Boolean): Int {
        val neededMs = if (hasPlayed) BufferPolicy.REBUFFER_MS else BufferPolicy.START_BUFFER_MS
        return (bufferedAheadMs * PERCENT / neededMs).coerceIn(0L, PERCENT).toInt()
    }
}
