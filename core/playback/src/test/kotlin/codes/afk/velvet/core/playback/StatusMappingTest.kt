package codes.afk.velvet.core.playback

import androidx.media3.common.Player
import org.junit.Assert.assertEquals
import org.junit.Test

class StatusMappingTest {
    private fun status(
        playbackState: Int,
        isPlaying: Boolean = false,
        playWhenReady: Boolean = false,
        hasPlayed: Boolean = false,
        error: PlaybackError? = null,
        bufferedAheadMs: Long = 0,
    ) = StatusMapping.status(playbackState, isPlaying, playWhenReady, hasPlayed, error, bufferedAheadMs)

    @Test
    fun `an idle player is idle`() {
        assertEquals(PlaybackStatus.Idle, status(Player.STATE_IDLE))
    }

    @Test
    fun `an error wins over everything and keeps its type`() {
        val error = PlaybackError.Network
        assertEquals(PlaybackStatus.Error(error), status(Player.STATE_IDLE, error = error))
        assertEquals(PlaybackStatus.Error(error), status(Player.STATE_READY, isPlaying = true, error = error))
    }

    @Test
    fun `prepared and not yet started is ready, and paused after it has played`() {
        assertEquals(PlaybackStatus.Ready, status(Player.STATE_READY))
        assertEquals(PlaybackStatus.Paused, status(Player.STATE_READY, hasPlayed = true))
    }

    @Test
    fun `playing is playing`() {
        val playing = status(Player.STATE_READY, isPlaying = true, playWhenReady = true, hasPlayed = true)
        assertEquals(PlaybackStatus.Playing, playing)
    }

    @Test
    fun `wanting to play but held by the system is paused`() {
        assertEquals(PlaybackStatus.Paused, status(Player.STATE_READY, playWhenReady = true))
    }

    @Test
    fun `ended is ended`() {
        assertEquals(PlaybackStatus.Ended, status(Player.STATE_ENDED, hasPlayed = true))
    }

    @Test
    fun `buffering reports progress toward the 2 second start buffer at first`() {
        assertEquals(PlaybackStatus.Buffering(0), status(Player.STATE_BUFFERING))
        assertEquals(PlaybackStatus.Buffering(50), status(Player.STATE_BUFFERING, bufferedAheadMs = 1_000))
        assertEquals(PlaybackStatus.Buffering(100), status(Player.STATE_BUFFERING, bufferedAheadMs = 2_000))
    }

    @Test
    fun `buffering after playback has begun counts toward the 5 second rebuffer target`() {
        assertEquals(
            PlaybackStatus.Buffering(40),
            status(Player.STATE_BUFFERING, hasPlayed = true, bufferedAheadMs = 2_000),
        )
    }

    @Test
    fun `buffering progress stays between 0 and 100`() {
        assertEquals(PlaybackStatus.Buffering(100), status(Player.STATE_BUFFERING, bufferedAheadMs = 60_000))
        assertEquals(PlaybackStatus.Buffering(0), status(Player.STATE_BUFFERING, bufferedAheadMs = -500))
    }
}
