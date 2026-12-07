package codes.afk.velvet.feature.player

import android.app.Activity
import android.view.KeyEvent
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.playback.PlaybackProgress
import codes.afk.velvet.core.playback.PlaybackStatus
import codes.afk.velvet.core.playback.PlayerState
import codes.afk.velvet.core.testing.report
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Back on the TV's player as the remote sends it on Android 9 (the Sony Bravia, Fire OS), over the screen and its
 * ViewModel: each press does one thing, in order, the open panel first, then the controls, then the player itself.
 * Never a press that does nothing.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi", sdk = [28])
internal class PlayerTvBackTest : PlayerViewModelTestBase() {
    @get:Rule val compose = createComposeRule()

    private var backOwner: OnBackPressedDispatcherOwner? = null
    private val left = mutableListOf<String>()

    @After
    fun leave() {
        store.clear()
    }

    private fun show(status: PlaybackStatus) {
        choose()
        val model = viewModel()
        val navigation = PlayerNavigation(onBack = { left += "back" }, onChooseAnother = { left += "another" })
        compose.setContent {
            backOwner = LocalContext.current as OnBackPressedDispatcherOwner
            VelvetTheme(FormFactor.Tv) { PlayerTv(request, navigation, viewModel = model) }
        }
        controller.report(PlayerState(status, durationMs = 4_000_000))
        compose.waitForIdle()
        compose.onNodeWithTag("player:play-pause").assertIsFocused()
    }

    private fun press(key: Key) {
        compose.onRoot().performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }

    /**
     * The remote's Back as Android 9 delivers it: down and up through the window to the screen, and only if the screen
     * lets both go by, to the activity, whose Back answers the route's handler (or an open panel's). A screen that eats
     * the key (focus moving out to a parent that can take it) is a press that does nothing.
     */
    private fun back() {
        compose.runOnUiThread {
            val activity = checkNotNull(backOwner) as Activity
            activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK))
            activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK))
        }
        compose.waitForIdle()
    }

    private fun assertControls(shown: Boolean) {
        val controls = compose.onNodeWithTag("player:controls")
        if (shown) controls.assertExists() else controls.assertDoesNotExist()
    }

    @Test
    fun backClosesTheSourcesThenHidesTheControlsThenLeaves() {
        show(PlaybackStatus.Paused)
        press(Key.DirectionRight)
        repeat(SOURCES_FROM_PLAY) { press(Key.DirectionRight) }
        compose.onNodeWithTag("player:open-sources").assertIsFocused()
        press(Key.DirectionCenter)
        compose.onNodeWithTag("panel").assertExists()

        back()
        compose.onNodeWithTag("panel").assertDoesNotExist()
        assertControls(shown = true)

        back()
        assertControls(shown = false)
        assertEquals(emptyList<String>(), left)

        back()
        assertEquals(listOf("back"), left)
    }

    @Test
    fun backClosesTheSubtitlesThenHidesTheControlsThenLeaves() {
        show(PlaybackStatus.Paused)
        press(Key.DirectionRight)
        press(Key.DirectionRight)
        compose.onNodeWithTag("player:open-subtitles").assertIsFocused()
        press(Key.DirectionCenter)
        compose.onNodeWithTag("player:panel").assertExists()

        back()
        compose.onNodeWithTag("player:panel").assertDoesNotExist()
        assertControls(shown = true)

        back()
        assertControls(shown = false)
        assertEquals(emptyList<String>(), left)

        back()
        assertEquals(listOf("back"), left)
    }

    @Test
    fun withTheControlsShownBackHidesThemAndThenLeaves() {
        show(PlaybackStatus.Playing)

        back()
        assertControls(shown = false)
        assertEquals(emptyList<String>(), left)

        back()
        assertEquals(listOf("back"), left)
    }

    @Test
    fun backWhileScrubbingLetsTheScrubGoThenHidesTheControlsThenLeaves() {
        show(PlaybackStatus.Playing)
        controller.report(PlaybackProgress(SCRUB_FROM_MS, SCRUB_FROM_MS, 4_000_000))
        press(Key.DirectionUp)
        compose.onNodeWithTag("player:scrub").assertIsFocused()
        press(Key.DirectionRight)

        back()
        assertControls(shown = true)
        compose.onNodeWithTag("player:scrub").assertIsFocused()
        assertTrue(controller.commands.none { it.startsWith("seek") })

        back()
        assertControls(shown = false)
        assertEquals(emptyList<String>(), left)

        back()
        assertEquals(listOf("back"), left)
    }

    @Test
    fun okOnTheSeekBarSeeksWhereItWasMovedTo() {
        show(PlaybackStatus.Playing)
        controller.report(PlaybackProgress(SCRUB_FROM_MS, SCRUB_FROM_MS, 4_000_000))
        press(Key.DirectionUp)
        press(Key.DirectionRight)
        press(Key.DirectionRight)

        press(Key.DirectionCenter)

        assertEquals(
            listOf("seekTo(${SCRUB_FROM_MS + 2 * SEEK_STEP_MS})"),
            controller.commands.filter { it.startsWith("seek") },
        )
        assertControls(shown = true)
    }

    private companion object {
        /** From the forward jump to Sources: subtitles, audio, info, sources. */
        const val SOURCES_FROM_PLAY = 4
        const val SCRUB_FROM_MS = 600_000L
    }
}
