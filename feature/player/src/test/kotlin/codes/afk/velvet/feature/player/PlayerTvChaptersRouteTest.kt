package codes.afk.velvet.feature.player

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
import codes.afk.velvet.core.playback.Chapter
import codes.afk.velvet.core.playback.PlaybackStatus
import codes.afk.velvet.core.playback.PlayerState
import codes.afk.velvet.core.testing.report
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The chapters' list on TV as the app runs it, the screen over its ViewModel and the route's Back: the remote opens the
 * list from its button, focus lands on the chapter playing, and Back closes the list and nothing more.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
internal class PlayerTvChaptersRouteTest : PlayerViewModelTestBase() {
    @get:Rule val compose = createComposeRule()

    private var backOwner: OnBackPressedDispatcherOwner? = null
    private val left = mutableListOf<String>()

    @After
    fun leave() {
        store.clear()
    }

    private fun press(key: Key) {
        compose.onRoot().performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }

    /** The system Back, as the remote's Back button reaches the app: through the activity's dispatcher. */
    private fun back() {
        compose.runOnUiThread { checkNotNull(backOwner).onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    @Test
    fun theListOpensOnTheChapterPlayingAndBackClosesItAndStaysInThePlayer() {
        choose()
        val model = viewModel()
        val navigation = PlayerNavigation(onBack = { left += "back" }, onChooseAnother = { left += "another" })
        compose.setContent {
            backOwner = LocalContext.current as OnBackPressedDispatcherOwner
            VelvetTheme(FormFactor.Tv) { PlayerTv(request, navigation, viewModel = model) }
        }
        controller.positionMs = 700_000
        controller.report(
            PlayerState(
                PlaybackStatus.Playing,
                durationMs = 4_000_000,
                chapters = listOf(Chapter(0, "Previously"), Chapter(600_000, "The Heist"), Chapter(3_000_000)),
            )
        )
        compose.waitForIdle()
        compose.onNodeWithTag("player:play-pause").assertIsFocused()

        press(Key.DirectionRight)
        press(Key.DirectionRight)
        press(Key.DirectionCenter)
        compose.onNodeWithTag("panel:chapter-1").assertIsFocused()

        back()

        compose.onNodeWithTag("player:panel").assertDoesNotExist()
        compose.onNodeWithTag("player:controls").assertExists()
        assertEquals(emptyList<String>(), left)
    }
}
