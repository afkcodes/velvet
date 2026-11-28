package codes.afk.velvet.feature.player

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.WindowInsets
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.WindowInsetsCompat
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.ScreenshotTest
import codes.afk.velvet.feature.player.preview.NoActions
import codes.afk.velvet.feature.player.preview.PhoneSamples
import codes.afk.velvet.feature.player.preview.SampleLevels
import codes.afk.velvet.feature.player.preview.phoneLive
import codes.afk.velvet.feature.player.ui.phone.PlayerPhoneScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * The sound's rows on a 1080 x 2400 phone turned on its side (the POCO: 873 x 393 dp at 2.75x), at the default font and
 * at 1.3 times it: the audio list scrolls, and scrolled to its end its last rows stand whole on the screen, clear of
 * the navigation bar when one is there (the player hides it; a device that shows it anyway must not cover them).
 */
@Config(qualifiers = "w873dp-h393dp-land-440dpi")
class PlayerSoundFitTest : ScreenshotTest() {
    private fun show(state: PlayerUiState, fontScale: Float, navigationBarPx: Int = 0) {
        val insets =
            WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, navigationBarPx))
                .build()
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.WindowInsets(insets)) {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                    VelvetTheme(FormFactor.Phone) { PlayerPhoneScreen(state, phoneLive(), NoActions, SampleLevels) }
                }
            }
        }
        compose.waitForIdle()
    }

    /** [tag] scrolled to and then seen whole: cut neither by the sheet nor by the screen's foot. */
    private fun assertWhole(tag: String) {
        val node = compose.onNodeWithTag(tag)
        node.performScrollTo()
        compose.waitForIdle()
        val seen = node.getBoundsInRoot()
        val whole = node.getUnclippedBoundsInRoot()
        val screen = compose.onAllNodes(isRoot()).onFirst().getBoundsInRoot()
        assertEquals("$tag is cut", whole, seen)
        assertTrue("$tag is empty", whole.bottom > whole.top)
        assertTrue("$tag runs under the foot: ${whole.bottom} of ${screen.bottom}", whole.bottom <= screen.bottom)
    }

    @Test
    fun `at the default font the switches and the line saying why are reachable whole`() {
        show(PhoneSamples.soundPassedThrough, fontScale = 1f)

        assertWhole("player:night-mode")
        assertWhole("player:dialogue-boost")
        assertWhole("player:sound-passed-through")
    }

    @Test
    fun `at 1_3 times the font the switches and the line saying why are reachable whole`() {
        show(PhoneSamples.soundPassedThrough, fontScale = 1.3f)

        assertWhole("player:night-mode")
        assertWhole("player:dialogue-boost")
        assertWhole("player:sound-passed-through")
    }

    @Test
    fun `with the switches on, at 1_3 times the font, dialogue boost is the last row and stands whole`() {
        show(PhoneSamples.soundOn, fontScale = 1.3f)

        assertWhole("player:dialogue-boost")
    }

    @Test
    fun `with a navigation bar shown, the end of the list scrolls clear of it`() {
        // The POCO's gesture bar: 66 px, 24 dp, at the foot in either orientation.
        show(PhoneSamples.soundOn, fontScale = 1.3f, navigationBarPx = NAVIGATION_BAR_PX)

        // Scrolled as far as it goes: the list ends in a spacer the bar's height, so its last row stands over the bar.
        val row = compose.onNodeWithTag("player:dialogue-boost")
        row.performScrollTo()
        repeat(3) { row.performTouchInput { swipeUp() } }
        compose.waitForIdle()
        val seen = row.getBoundsInRoot()
        val screen = compose.onAllNodes(isRoot()).onFirst().getBoundsInRoot()
        assertEquals(row.getUnclippedBoundsInRoot(), seen)
        assertTrue("${seen.bottom} of ${screen.bottom}", seen.bottom <= screen.bottom - NAVIGATION_BAR_DP)
    }

    private companion object {
        const val NAVIGATION_BAR_PX = 66
        val NAVIGATION_BAR_DP = 24.dp
    }
}
