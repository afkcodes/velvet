package codes.afk.velvet.feature.player

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.onNodeWithTag
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.ScreenshotTest
import codes.afk.velvet.feature.player.preview.NoActions
import codes.afk.velvet.feature.player.preview.PhoneSamples
import codes.afk.velvet.feature.player.preview.SampleLevels
import codes.afk.velvet.feature.player.preview.phoneLive
import codes.afk.velvet.feature.player.ui.phone.PlayerPhoneScreen
import org.junit.Assert.assertEquals
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * The controls dimmed under a sheet hold their frost (the owner, 2026-11-28), on the POCO in landscape: a sheet's rise
 * takes the film's frame once for them, one sheet taking another's place keeps it, and as the sheet goes down the live
 * film comes back under it before it lets go. The sheet's own glass keeps reading the live film throughout.
 */
@Config(qualifiers = "w873dp-h393dp-land-440dpi")
class PlayerHeldFrostTest : ScreenshotTest() {
    private var state by mutableStateOf(PhoneSamples.playing)

    /** Live copies of the film on screen, and held ones, and how many times a held one has been taken. */
    private var liveStills = 0
    private var heldStills = 0
    private var heldTaken = 0

    private val film =
        object : PlayerLive by phoneLive() {
            @Composable
            override fun Still(wanted: Boolean, modifier: Modifier) {
                DisposableEffect(Unit) {
                    liveStills++
                    onDispose { liveStills-- }
                }
                Spacer(modifier)
            }

            @Composable
            override fun HeldStill(modifier: Modifier) {
                DisposableEffect(Unit) {
                    heldStills++
                    heldTaken++
                    onDispose { heldStills-- }
                }
                Spacer(modifier)
            }
        }

    private fun show() {
        compose.setContent { VelvetTheme(FormFactor.Phone) { PlayerPhoneScreen(state, film, NoActions, SampleLevels) } }
        compose.waitForIdle()
    }

    private fun to(next: PlayerUiState) {
        state = next
        compose.waitForIdle()
    }

    @Test
    fun `with no sheet the controls follow the film`() {
        show()

        assertEquals(1, liveStills)
        assertEquals(0, heldStills)
    }

    @Test
    fun `a sheet holds the controls' frost, taken once, and the live film is the sheet's alone`() {
        show()
        to(PhoneSamples.more)

        compose.onNodeWithTag("sheet").assertExists()
        assertEquals("one held frame for the controls", 1, heldStills)
        assertEquals("the film's own copy, for the sheet, and no other", 1, liveStills)
    }

    @Test
    fun `one sheet taking another's place keeps the frost held`() {
        show()
        to(PhoneSamples.more)
        to(PhoneSamples.sleep)
        to(PhoneSamples.audioDelay)

        assertEquals(1, heldStills)
        assertEquals("never let go and taken again between them", 1, heldTaken)
        assertEquals(1, liveStills)
    }

    @Test
    fun `as the sheet goes down the live film comes back under the held frame, which then lets go`() {
        show()
        to(PhoneSamples.more)

        compose.mainClock.autoAdvance = false
        state = PhoneSamples.playing
        // The panel closes and the sheet is told to go; then its first frames down.
        compose.waitForIdle()
        repeat(FIRST_FRAMES) { compose.mainClock.advanceTimeByFrame() }
        assertEquals("the controls' live film is back as the sheet starts down", 2, liveStills)
        assertEquals("the held frame fades over it", 1, heldStills)

        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertEquals(0, heldStills)
        assertEquals(1, liveStills)
        compose.onNodeWithTag("sheet").assertDoesNotExist()
    }

    private companion object {
        /** The sheet's first frames down: well before it is. */
        const val FIRST_FRAMES = 4
    }
}
