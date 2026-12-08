package codes.afk.velvet.feature.player

import android.app.Activity
import android.view.KeyEvent
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.isFocused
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
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Focus on the TV's player as the remote moves it, over the screen and its ViewModel, on Android 9 as the Sony runs it
 * (the owner: "the controls get highlighted when i only press middle button and cannot move around if dont press that
 * first"). While the controls are up a control has focus, never the screen behind them: from the start, after any key
 * shows them, after a seek, after a panel closes; and the arrows move between the controls at once, the way the screen
 * reads. Key events only.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class) // advanceTimeBy
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi", sdk = [28])
internal class PlayerTvFocusTest : PlayerViewModelTestBase() {
    @get:Rule val compose = createComposeRule()

    private var backOwner: OnBackPressedDispatcherOwner? = null

    @After
    fun leave() {
        store.clear()
    }

    /** The player as the app opens it: the controls up while the film gets ready. */
    private fun open() {
        choose()
        val model = viewModel()
        val navigation = PlayerNavigation(onBack = {}, onChooseAnother = {})
        compose.setContent {
            backOwner = LocalContext.current as OnBackPressedDispatcherOwner
            VelvetTheme(FormFactor.Tv) { PlayerTv(request, navigation, viewModel = model) }
        }
        compose.waitForIdle()
    }

    private fun showPlaying() {
        open()
        controller.report(PlayerState(PlaybackStatus.Playing, durationMs = LENGTH_MS))
        controller.report(PlaybackProgress(POSITION_MS, POSITION_MS, LENGTH_MS))
        compose.waitForIdle()
    }

    private fun press(key: Key) {
        compose.onRoot().performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }

    /** The remote's Back as Android 9 delivers it: to the screen, then (when it lets it go) to the activity. */
    private fun back() {
        compose.runOnUiThread {
            val activity = checkNotNull(backOwner) as Activity
            activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK))
            activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK))
        }
        compose.waitForIdle()
    }

    /** The film plays on untouched until the controls go by themselves. */
    private fun waitForTheControlsToGo() {
        main.dispatcher.scheduler.advanceTimeBy(CONTROLS_HIDE_MILLIS + 1)
        main.dispatcher.scheduler.runCurrent()
        compose.waitForIdle()
        compose.onNodeWithTag("player:controls").assertDoesNotExist()
    }

    /** [tag] has focus, and nothing else: not the screen behind the controls. */
    private fun focusIsOn(tag: String) {
        val focused = compose.onAllNodes(isFocused()).fetchSemanticsNodes()
        assertEquals(listOf(tag), focused.map { it.config.getOrNull(SemanticsProperties.TestTag) })
    }

    private val seeks: List<String>
        get() = controller.commands.filter { it.startsWith("seek") }

    @Test
    fun atTheStartPlayHasFocusWithoutAKeyAndKeepsItAsTheFilmStarts() {
        open()
        focusIsOn("player:play-pause")

        controller.report(PlayerState(PlaybackStatus.Buffering(BUFFERED_PERCENT), durationMs = LENGTH_MS))
        compose.waitForIdle()
        focusIsOn("player:play-pause")

        controller.report(PlayerState(PlaybackStatus.Playing, durationMs = LENGTH_MS))
        repeat(TICKS) { controller.report(PlaybackProgress(POSITION_MS + it * TICK_MS, POSITION_MS, LENGTH_MS)) }
        compose.waitForIdle()
        focusIsOn("player:play-pause")
    }

    @Test
    fun rightAndLeftMoveAlongTheBottomRowAtOnce() {
        showPlaying()

        val row =
            listOf(
                "player:play-pause",
                "player:seek-forward",
                "player:open-subtitles",
                "player:open-audio",
                "player:info",
                "player:open-sources",
            )
        row.drop(1).forEach {
            press(Key.DirectionRight)
            focusIsOn(it)
        }
        // The row ends there: Right stays.
        press(Key.DirectionRight)
        focusIsOn("player:open-sources")
        row.reversed().drop(1).forEach {
            press(Key.DirectionLeft)
            focusIsOn(it)
        }
        press(Key.DirectionLeft)
        focusIsOn("player:seek-back")
    }

    @Test
    fun upGoesToTheSeekBarAndDownBackToTheButtonItLeft() {
        showPlaying()
        press(Key.DirectionRight)
        press(Key.DirectionRight)
        focusIsOn("player:open-subtitles")

        press(Key.DirectionUp)
        focusIsOn("player:scrub")
        press(Key.DirectionDown)

        focusIsOn("player:open-subtitles")
    }

    @Test
    fun hiddenDownShowsTheControlsWithPlayFocused() {
        showPlaying()
        waitForTheControlsToGo()

        press(Key.DirectionDown)

        focusIsOn("player:play-pause")
        press(Key.DirectionRight)
        focusIsOn("player:seek-forward")
    }

    @Test
    fun hiddenUpShowsTheControlsWithPlayFocused() {
        showPlaying()
        waitForTheControlsToGo()

        press(Key.DirectionUp)

        focusIsOn("player:play-pause")
        press(Key.DirectionUp)
        focusIsOn("player:scrub")
    }

    @Test
    fun hiddenOkPausesAndShowsTheControlsWithPlayFocused() {
        showPlaying()
        waitForTheControlsToGo()

        press(Key.DirectionCenter)

        assertTrue(controller.commands.contains("pause"))
        focusIsOn("player:play-pause")
        press(Key.DirectionLeft)
        focusIsOn("player:seek-back")
    }

    @Test
    fun hiddenRightSeeksAndShowsTheControlsWithPlayFocused() {
        showPlaying()
        waitForTheControlsToGo()

        press(Key.DirectionRight)

        assertEquals(listOf("seekBy($SEEK_STEP_MS)"), seeks)
        focusIsOn("player:play-pause")
        press(Key.DirectionRight)
        focusIsOn("player:seek-forward")
    }

    @Test
    fun hiddenLeftSeeksAndShowsTheControlsWithPlayFocused() {
        showPlaying()
        waitForTheControlsToGo()

        press(Key.DirectionLeft)

        assertEquals(listOf("seekBy(-$SEEK_STEP_MS)"), seeks)
        focusIsOn("player:play-pause")
    }

    @Test
    fun backHidesTheControlsAndAKeyBringsThemBackFocused() {
        showPlaying()
        press(Key.DirectionRight)
        focusIsOn("player:seek-forward")

        back()
        compose.onNodeWithTag("player:controls").assertDoesNotExist()
        press(Key.DirectionDown)

        focusIsOn("player:play-pause")
    }

    @Test
    fun okOnAFocusedPlayPausesAndPlays() {
        showPlaying()
        focusIsOn("player:play-pause")
        val before = controller.commands.size

        press(Key.DirectionCenter)
        controller.report(PlayerState(PlaybackStatus.Paused, durationMs = LENGTH_MS))
        compose.waitForIdle()
        focusIsOn("player:play-pause")
        press(Key.DirectionCenter)

        assertEquals(listOf("pause", "play"), controller.commands.drop(before))
        focusIsOn("player:play-pause")
    }

    /**
     * OK with the controls hidden pauses, and the controls come up on Play while the button is still down: its release
     * is the same press, never a click of Play's that would play the film again.
     */
    @Test
    fun okWithTheControlsHiddenIsOnePressWhenFocusReachesPlayBeforeItsRelease() {
        showPlaying()
        waitForTheControlsToGo()
        val before = controller.commands.size

        compose.onRoot().performKeyInput { keyDown(Key.DirectionCenter) }
        compose.waitForIdle()
        focusIsOn("player:play-pause")
        compose.onRoot().performKeyInput { keyUp(Key.DirectionCenter) }
        compose.waitForIdle()

        assertEquals(listOf("pause"), controller.commands.drop(before))
        focusIsOn("player:play-pause")
    }

    /** Right held with the controls hidden seeks once and brings them up on Play; its repeats never walk the row. */
    @Test
    fun rightHeldWithTheControlsHiddenSeeksOnceAndStaysOnPlay() {
        showPlaying()
        waitForTheControlsToGo()

        compose.onRoot().performKeyInput { keyDown(Key.DirectionRight) }
        compose.waitForIdle()
        compose.onRoot().performKeyInput {
            advanceEventTime(HELD_MS)
            keyUp(Key.DirectionRight)
        }
        compose.waitForIdle()

        assertEquals(listOf("seekBy($SEEK_STEP_MS)"), seeks)
        focusIsOn("player:play-pause")
    }

    @Test
    fun theSubtitlesClosedWithBackGiveFocusBackToTheirButton() {
        showPlaying()
        press(Key.DirectionRight)
        press(Key.DirectionRight)
        press(Key.DirectionCenter)
        compose.onNodeWithTag("player:panel").assertExists()

        back()

        compose.onNodeWithTag("player:panel").assertDoesNotExist()
        focusIsOn("player:open-subtitles")
    }

    @Test
    fun theAudioClosedWithBackGivesFocusBackToItsButton() {
        showPlaying()
        repeat(AUDIO_FROM_PLAY) { press(Key.DirectionRight) }
        press(Key.DirectionCenter)
        compose.onNodeWithTag("player:panel").assertExists()

        back()

        focusIsOn("player:open-audio")
        press(Key.DirectionLeft)
        focusIsOn("player:open-subtitles")
    }

    @Test
    fun theSourcesClosedWithBackGiveFocusBackToTheirButton() {
        showPlaying()
        repeat(SOURCES_FROM_PLAY) { press(Key.DirectionRight) }
        press(Key.DirectionCenter)
        compose.onNodeWithTag("panel").assertExists()

        back()

        compose.onNodeWithTag("panel").assertDoesNotExist()
        focusIsOn("player:open-sources")
    }

    private companion object {
        const val LENGTH_MS = 4_000_000L
        const val POSITION_MS = 600_000L
        const val TICKS = 8
        const val BUFFERED_PERCENT = 40
        const val TICK_MS = 250L

        /** Long enough for the platform's repeats: the first after 500 ms, then one every 50 ms. */
        const val HELD_MS = 1_000L

        /** From Play to Audio: forward, subtitles, audio. */
        const val AUDIO_FROM_PLAY = 3

        /** From Play to Sources: forward, subtitles, audio, info, sources. */
        const val SOURCES_FROM_PLAY = 5
    }
}
