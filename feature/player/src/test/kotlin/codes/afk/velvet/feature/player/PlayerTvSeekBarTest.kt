package codes.afk.velvet.feature.player

import android.app.Activity
import android.view.KeyEvent
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.feature.player.preview.MockSamples
import codes.afk.velvet.feature.player.preview.NoActions
import codes.afk.velvet.feature.player.preview.PlayerSamples
import codes.afk.velvet.feature.player.preview.PreviewLive
import codes.afk.velvet.feature.player.preview.TestCard
import codes.afk.velvet.feature.player.ui.tv.PlayerTvScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The TV's seek bar with the remote (the owner: "no option to reach to seekbar as well"): Up from the buttons reaches
 * it and Down goes back to the button it came from; Left and Right move where it would seek, faster the longer they are
 * held; OK seeks there; Back, or leaving the bar, lets the scrub go. Key events only.
 */
@OptIn(ExperimentalTestApi::class)
class PlayerTvSeekBarTest : TvScreenshotTest() {
    private val recorder = RecordingActions()
    private var backOwner: OnBackPressedDispatcherOwner? = null

    private fun show(
        state: PlayerUiState = PlayerSamples.playing,
        live: PreviewLive = PreviewLive(START_MS, START_MS, LENGTH_MS),
    ) {
        compose.setContent {
            backOwner = LocalContext.current as OnBackPressedDispatcherOwner
            VelvetTheme(FormFactor.Tv) { PlayerTvScreen(state, live, recorder.actions) }
        }
        compose.waitForIdle()
    }

    private fun press(key: Key) {
        compose.onRoot().performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }

    /** The remote's Back as the window delivers it: to the screen, then (when it lets it go) to the activity. */
    private fun back() {
        compose.runOnUiThread {
            val activity = checkNotNull(backOwner) as Activity
            activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK))
            activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK))
        }
        compose.waitForIdle()
    }

    private val bar
        get() = compose.onNodeWithTag("player:scrub")

    /** What the screen asked of the transport, the touches that keep the controls up left out. */
    private val asked: List<String>
        get() = recorder.calls.filterNot { it == "interaction" }

    private fun onTheBar() {
        show()
        press(Key.DirectionUp)
        bar.assertIsFocused()
    }

    @Test
    fun upFromPlayReachesTheSeekBarAndDownGoesBackToPlay() {
        show()
        compose.onNodeWithTag("player:play-pause").assertIsFocused()

        press(Key.DirectionUp)
        bar.assertIsFocused()
        press(Key.DirectionDown)

        compose.onNodeWithTag("player:play-pause").assertIsFocused()
    }

    @Test
    fun upFromSourcesReachesTheSeekBarAndDownGoesBackToSources() {
        show()
        compose.onNodeWithTag("player:open-sources").requestFocus()
        compose.waitForIdle()

        press(Key.DirectionUp)
        bar.assertIsFocused()
        press(Key.DirectionDown)

        compose.onNodeWithTag("player:open-sources").assertIsFocused()
    }

    @Test
    fun upFromTheSeekBarWithNothingOverItKeepsFocusThere() {
        onTheBar()

        press(Key.DirectionUp)

        bar.assertIsFocused()
    }

    @Test
    fun leftAndRightMoveWhereItWouldSeekAndNeverFocus() {
        onTheBar()

        press(Key.DirectionRight)
        press(Key.DirectionLeft)
        press(Key.DirectionLeft)

        bar.assertIsFocused()
        assertEquals(listOf("scrubStart"), asked)
    }

    @Test
    fun rightThenOkSeeksTenSecondsOn() {
        onTheBar()

        press(Key.DirectionRight)
        press(Key.DirectionCenter)

        assertEquals(listOf("scrubStart", "scrubEnd(${START_MS + SEEK_STEP_MS})"), asked)
        bar.assertIsFocused()
    }

    @Test
    fun leftTwiceThenOkSeeksTwentySecondsBack() {
        onTheBar()

        press(Key.DirectionLeft)
        press(Key.DirectionLeft)
        press(Key.DirectionCenter)

        assertEquals(listOf("scrubStart", "scrubEnd(${START_MS - 2 * SEEK_STEP_MS})"), asked)
    }

    @Test
    fun holdingRightScrubsFasterTheLongerItIsHeld() {
        onTheBar()

        compose.onRoot().performKeyInput {
            keyDown(Key.DirectionRight)
            advanceEventTime(HELD_MS)
            keyUp(Key.DirectionRight)
        }
        compose.waitForIdle()
        press(Key.DirectionCenter)

        // The press and every repeat after the platform's 500 ms, one every 50 ms, at no less than 10 s each.
        val steady = (1 + (HELD_MS - REPEAT_AFTER_MS) / REPEAT_EVERY_MS) * SEEK_STEP_MS
        val target = asked.last().removePrefix("scrubEnd(").removeSuffix(")").toLong()
        assertTrue("$asked", target - START_MS > 2 * steady)
    }

    @Test
    fun aScrubStopsAtTheEndsOfTheFilm() {
        show(live = PreviewLive(NEAR_THE_END_MS, NEAR_THE_END_MS, LENGTH_MS))
        press(Key.DirectionUp)

        repeat(PRESSES_PAST_THE_END) { press(Key.DirectionRight) }
        press(Key.DirectionCenter)

        assertEquals("scrubEnd($LENGTH_MS)", asked.last())
    }

    @Test
    fun okWithNoScrubPlaysOrPauses() {
        onTheBar()

        press(Key.DirectionCenter)

        assertEquals(listOf("togglePlayPause"), asked)
    }

    @Test
    fun backLetsTheScrubGoAndKeepsFocusOnTheBar() {
        onTheBar()
        press(Key.DirectionRight)

        back()

        assertEquals(listOf("scrubStart", "scrubCancel"), asked)
        bar.assertIsFocused()
        press(Key.DirectionCenter)
        assertEquals("togglePlayPause", asked.last())
    }

    @Test
    fun leavingTheBarLetsTheScrubGo() {
        onTheBar()
        press(Key.DirectionRight)

        press(Key.DirectionDown)

        assertEquals(listOf("scrubStart", "scrubCancel"), asked)
        compose.onNodeWithTag("player:play-pause").assertIsFocused()
    }

    @Test
    fun theStepDownOfferIsUpFromTheSeekBarAndDownComesBack() {
        show(PlayerSamples.stepDownOffer)

        press(Key.DirectionUp)
        bar.assertIsFocused()
        press(Key.DirectionUp)
        compose.onNodeWithTag("player:step-down").assertIsFocused()
        press(Key.DirectionDown)

        compose.onNodeWithTag("player:step-down").assertIsNotFocused()
    }

    @Test
    fun withTheControlsAwayLeftAndRightStillSeekTenSeconds() {
        show(PlayerSamples.withSubtitles)

        press(Key.DirectionRight)

        assertEquals(listOf("seekBy($SEEK_STEP_MS)"), asked)
        assertFalse(asked.contains("scrubStart"))
    }

    private companion object {
        const val START_MS = 20 * 60_000L
        const val LENGTH_MS = 3 * 60 * 60_000L
        const val NEAR_THE_END_MS = LENGTH_MS - 25_000L
        const val PRESSES_PAST_THE_END = 4
        const val HELD_MS = 3_000L
        const val REPEAT_AFTER_MS = 500L
        const val REPEAT_EVERY_MS = 50L
    }
}

/**
 * The seek bar in focus on the TV mock's film (Dune: Prophecy, 38:12 of 65:00, twelve chapters): its line thicker and
 * its thumb grown in the exact accent; then moved on with Right, the time and the chapter's chip saying where it would
 * seek, the film still where it was.
 */
@OptIn(ExperimentalTestApi::class)
class PlayerTvSeekBarScreenshotTest : TvScreenshotTest() {
    private fun show(card: TestCard? = null) {
        compose.setContent {
            VelvetTheme(FormFactor.Tv) { PlayerTvScreen(MockSamples.tv, MockSamples.tvLive(card), NoActions) }
        }
        compose.waitForIdle()
        compose.onRoot().performKeyInput { pressKey(Key.DirectionUp) }
        compose.waitForIdle()
    }

    @Test
    fun theSeekBarInFocus() {
        show()
        capture("tv-player-seek-focused")
    }

    @Test
    fun theSeekBarInFocusOverAWhiteFrame() {
        show(TestCard.White)
        capture("tv-player-seek-focused-white")
    }

    @Test
    fun scrubbingIntoTheNextChapter() {
        show()
        repeat(TWO_AND_A_HALF_MINUTES) { compose.onRoot().performKeyInput { pressKey(Key.DirectionRight) } }
        compose.waitForIdle()
        capture("tv-player-seek-scrubbing")
    }

    private companion object {
        /** Fifteen presses of 10 s: from 38:12 to 40:42, over the start of the eighth chapter (40:18). */
        const val TWO_AND_A_HALF_MINUTES = 15
    }
}
