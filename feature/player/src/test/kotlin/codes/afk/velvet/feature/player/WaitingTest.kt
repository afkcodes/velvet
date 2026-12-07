package codes.afk.velvet.feature.player

import codes.afk.velvet.feature.player.preview.PlayerSamples
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What the film waits for, as the TV and the phone say it, from the screen's state. */
class WaitingTest {
    private val playing = PlayerSamples.playing

    @Test
    fun `resolving the release is getting ready, with nothing to measure`() {
        val waiting = playing.copy(playback = PlaybackUi.Preparing).waiting

        assertEquals(Waiting.Release, waiting)
        assertNull(waiting?.done)
    }

    @Test
    fun `the start and a stall both wait on the buffer, and say how full it is`() {
        assertEquals(Waiting.Buffer(12), playing.copy(playback = PlaybackUi.Starting(12)).waiting)
        assertEquals(Waiting.Buffer(42), playing.copy(playback = PlaybackUi.Buffering(42)).waiting)
        assertEquals(.42f, Waiting.Buffer(42).done)
    }

    @Test
    fun `a buffer with nothing in it yet has nothing to measure`() {
        assertNull(Waiting.Buffer(0).done)
    }

    @Test
    fun `the resume prompt waits on the viewer, not on the release`() {
        assertNull(PlayerSamples.resumed.copy(playback = PlaybackUi.Preparing).waiting)
        assertEquals(Waiting.Buffer(30), PlayerSamples.resumed.copy(playback = PlaybackUi.Starting(30)).waiting)
    }

    @Test
    fun `nothing waits while the film plays, is paused, has ended or failed`() {
        listOf(
                PlaybackUi.Playing,
                PlaybackUi.Paused,
                PlaybackUi.Ended,
                PlaybackUi.NoStream,
                PlaybackUi.Failed(FailureKind.Network),
            )
            .forEach { assertNull("$it", playing.copy(playback = it).waiting) }
    }
}
