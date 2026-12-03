package codes.afk.velvet.feature.player

import codes.afk.velvet.core.playback.MediaFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which releases the player opens by itself after a placeholder clip, and how many. */
internal class PlayerPlaceholderTriesTest : PlaceholderTestBase() {
    @Test
    fun `only releases that make no service fetch anything are opened by itself`() = runPlayerTest {
        film(first, release("D", sign = "[RD download]"), release("U", sign = "Unsigned"), second)
        player()

        opensClip()
        opensClip()

        assertEquals(listOf("A", "B"), opened)
    }

    @Test
    fun `at most four are tried by itself, never one twice, and then the card says why`() = runPlayerTest {
        film(*('A'..'H').map { release("$it") }.toTypedArray())
        val model = player()

        repeat(5) { opensClip() }

        assertEquals(listOf("A", "B", "C", "D", "E"), opened)
        val state = model.state.value
        assertEquals(PlaybackUi.Failed(FailureKind.OnlyPlaceholders), state.playback)
        assertTrue(state.controlsVisible)
        assertNull(state.failure)
        assertEquals(
            "The sources Velvet tried only had placeholder clips.",
            failureMessage(FailureKind.OnlyPlaceholders, "RealDebrid", hasNext = false),
        )
    }

    @Test
    fun `four are tried at most when a file's size is known only after its length`() = runPlayerTest {
        series(*('A'..'H').map { "$it" }.toTypedArray())
        player(seriesRequest())

        repeat(6) {
            opens(30_000, MediaFile(null))
            opensClip()
        }

        assertEquals(5, opened.size)
    }
}
