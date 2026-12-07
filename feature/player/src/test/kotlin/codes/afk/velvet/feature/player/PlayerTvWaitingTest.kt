package codes.afk.velvet.feature.player

import android.app.Activity
import android.view.KeyEvent
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.playback.PlaybackStatus
import codes.afk.velvet.core.playback.PlayerState
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.core.testing.report
import codes.afk.velvet.feature.player.preview.NoActions
import codes.afk.velvet.feature.player.preview.PlayerSamples
import codes.afk.velvet.feature.player.preview.PreviewLive
import codes.afk.velvet.feature.player.ui.tv.PlayerTvScreen
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The TV always says the film is getting ready or buffering (the owner, on the Sony: "there is no loading indicator or
 * buffer indicator for tv?"). With the controls away the middle of the screen says it; with them up, Play wears a ring
 * that fills with the buffer, and "Getting ready" stays while the release is resolved.
 */
class PlayerTvWaitingTest : TvScreenshotTest() {
    private fun show(state: PlayerUiState) {
        compose.setContent { VelvetTheme(FormFactor.Tv) { PlayerTvScreen(state, PreviewLive(), NoActions) } }
        compose.waitForIdle()
    }

    private val gettingReady: String
        get() =
            ApplicationProvider.getApplicationContext<android.content.Context>().getString(R.string.player_preparing)

    @Test
    fun withTheControlsUpBufferingRingsPlay() {
        show(PlayerSamples.buffering)

        compose.onNodeWithTag("player:waiting").assertExists()
        compose.onNodeWithTag("player:play-pause").assertExists()
    }

    @Test
    fun withTheControlsUpTheStartRingsPlay() {
        show(PlayerSamples.playing.copy(playback = PlaybackUi.Starting(STARTED)))

        compose.onNodeWithTag("player:waiting").assertExists()
    }

    @Test
    fun withTheControlsUpGettingReadyRingsPlayAndKeepsItsNote() {
        show(PlayerSamples.playing.copy(playback = PlaybackUi.Preparing))

        compose.onNodeWithTag("player:waiting").assertExists()
        compose.onNodeWithText(gettingReady).assertExists()
    }

    @Test
    fun withTheControlsAwayTheMiddleSaysItIsBuffering() {
        show(PlayerSamples.bufferingHidden)

        compose.onNodeWithTag("player:buffering").assertExists()
        compose.onNodeWithTag("player:waiting").assertDoesNotExist()
    }

    @Test
    fun withTheControlsAwayTheMiddleSaysItIsGettingReady() {
        show(PlayerSamples.preparing)

        compose.onNodeWithText(gettingReady).assertExists()
    }

    @Test
    fun withTheControlsUpTheMiddleLeavesTheBufferToPlay() {
        show(PlayerSamples.buffering)

        compose.onNodeWithTag("player:buffering").assertDoesNotExist()
    }

    @Test
    fun nothingRingsPlayWhileTheFilmPlays() {
        show(PlayerSamples.playing)

        compose.onNodeWithTag("player:waiting").assertDoesNotExist()
    }

    @Test
    fun nothingRingsPlayWhileTheFilmIsPaused() {
        show(PlayerSamples.paused)

        compose.onNodeWithTag("player:waiting").assertDoesNotExist()
    }

    @Test
    fun theResumePromptWaitsOnTheViewerNotOnTheRelease() {
        show(PlayerSamples.resumed.copy(playback = PlaybackUi.Preparing, controlsVisible = true))

        compose.onNodeWithTag("player:waiting").assertDoesNotExist()
        compose.onNodeWithText(gettingReady).assertDoesNotExist()
    }

    private companion object {
        const val STARTED = 12
    }
}

/**
 * The same over the screen's ViewModel, as the remote drives it: a seek with the controls away brings them up, and Play
 * rings while the new place buffers.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi", sdk = [28])
internal class PlayerTvWaitingRouteTest : PlayerViewModelTestBase() {
    @get:Rule val compose = createComposeRule()

    private var backOwner: OnBackPressedDispatcherOwner? = null

    @After
    fun leave() {
        store.clear()
    }

    private fun show() {
        choose()
        val model = viewModel()
        compose.setContent {
            backOwner = LocalContext.current as OnBackPressedDispatcherOwner
            VelvetTheme(FormFactor.Tv) { PlayerTv(request, PlayerNavigation({}, {}), viewModel = model) }
        }
        controller.report(PlayerState(PlaybackStatus.Playing, durationMs = LENGTH_MS))
        compose.waitForIdle()
    }

    private fun press(key: Key) {
        compose.onRoot().performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }

    private fun back() {
        compose.runOnUiThread {
            val activity = checkNotNull(backOwner) as Activity
            activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK))
            activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK))
        }
        compose.waitForIdle()
    }

    @Test
    fun aSeekWithTheControlsAwayRingsPlayWhileTheNewPlaceBuffers() {
        show()
        back()
        compose.onNodeWithTag("player:controls").assertDoesNotExist()

        press(Key.DirectionRight)
        controller.report(PlayerState(PlaybackStatus.Buffering(BUFFERED), durationMs = LENGTH_MS))
        compose.waitForIdle()

        assertTrue(controller.commands.contains("seekBy($SEEK_STEP_MS)"))
        compose.onNodeWithTag("player:controls").assertExists()
        compose.onNodeWithTag("player:waiting").assertExists()
    }

    @Test
    fun aJumpWithTheControlsUpRingsPlayWhileTheNewPlaceBuffers() {
        show()
        press(Key.DirectionRight)
        press(Key.DirectionCenter)
        controller.report(PlayerState(PlaybackStatus.Buffering(BUFFERED), durationMs = LENGTH_MS))
        compose.waitForIdle()

        assertTrue(controller.commands.contains("seekBy($SEEK_STEP_MS)"))
        compose.onNodeWithTag("player:waiting").assertExists()
    }

    private companion object {
        const val LENGTH_MS = 4_000_000L
        const val BUFFERED = 30
    }
}
