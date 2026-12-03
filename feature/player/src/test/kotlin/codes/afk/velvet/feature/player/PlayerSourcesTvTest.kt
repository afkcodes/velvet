package codes.afk.velvet.feature.player

import androidx.activity.OnBackPressedDispatcherOwner
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import codes.afk.velvet.core.data.StreamResults
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.model.key
import codes.afk.velvet.core.playback.PlaybackError
import codes.afk.velvet.core.playback.PlaybackStatus
import codes.afk.velvet.core.testing.report
import codes.afk.velvet.core.testing.streamResults
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.consumeAsFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The sources on TV as the app runs them, the screen over its ViewModel and the route's Back: key events only. Focus
 * opens on the release playing, stays in the panel, and goes back to the button that opened it.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
internal class PlayerSourcesTvTest : PlaceholderTestBase() {
    @get:Rule val compose = createComposeRule()

    private var backOwner: OnBackPressedDispatcherOwner? = null
    private val left = mutableListOf<String>()
    private lateinit var model: PlayerViewModel

    @After
    fun over() {
        store.clear()
    }

    private fun show(vararg offered: Stream = arrayOf(first, second, third)) {
        film(*offered)
        model = viewModel()
        val navigation = PlayerNavigation(onBack = { left += "back" }, onChooseAnother = { left += "another" })
        compose.setContent {
            backOwner = LocalContext.current as OnBackPressedDispatcherOwner
            VelvetTheme(FormFactor.Tv) { PlayerTv(request, navigation, viewModel = model) }
        }
        filmPlays()
        compose.waitForIdle()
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

    private fun focusOn(tag: String) {
        compose.onNodeWithTag(tag).requestFocus()
        compose.waitForIdle()
    }

    private fun openSources() {
        focusOn("player:open-sources")
        press(Key.DirectionCenter)
    }

    @Test
    fun theButtonIsReachedFromPlayWithTheArrows() {
        show()
        compose.onNodeWithTag("player:play-pause").assertIsFocused()

        repeat(5) { press(Key.DirectionRight) }

        compose.onNodeWithTag("player:open-sources").assertIsFocused()
    }

    @Test
    fun theyOpenOnTheOnePlayingAndBackClosesThemOntoTheirButton() {
        show()
        openSources()
        compose.onNodeWithTag("source:playing").assertIsFocused()
        compose.onNodeWithText("PLAYING NOW", useUnmergedTree = true).assertExists()

        back()

        assertEquals(PlayerPanel.None, model.state.value.panel)
        compose.onNodeWithTag("panel").assertDoesNotExist()
        compose.onNodeWithTag("player:open-sources").assertIsFocused()
        assertEquals(emptyList<String>(), left)
    }

    @Test
    fun theArrowsNeverLeaveThePanel() {
        show()
        openSources()

        press(Key.DirectionLeft)
        press(Key.DirectionLeft)
        compose.onNodeWithTag("source:playing").assertIsFocused()
        repeat(5) { press(Key.DirectionDown) }

        compose.onNodeWithTag("source:${torrentio.key.value}/2").assertIsFocused()
    }

    @Test
    fun okOnAnotherPlaysItAndFocusGoesBackToTheButton() {
        show()
        openSources()

        press(Key.DirectionDown)
        press(Key.DirectionCenter)

        assertEquals(listOf("A", "B"), opened)
        assertEquals(10.minutes.inWholeMilliseconds, controller.prepared.last().startPositionMs)
        compose.onNodeWithTag("panel").assertDoesNotExist()
        compose.onNodeWithTag("player:open-sources").assertIsFocused()
    }

    @Test
    fun okOnTheOnePlayingOnlyClosesThePanel() {
        show()
        openSources()

        press(Key.DirectionCenter)

        assertEquals(listOf("A"), opened)
        compose.onNodeWithTag("player:open-sources").assertIsFocused()
    }

    @Test
    fun whileTheAddOnsAreAskedThePanelKeepsFocusAndItGoesToTheOnePlayingAsTheyAnswer() {
        val answers = Channel<StreamResults>(Channel.UNLIMITED)
        show()
        streams.respond("tt1", answers.consumeAsFlow())
        openSources()
        compose.onNodeWithTag("sources:searching").assertIsFocused()
        press(Key.DirectionDown)
        press(Key.DirectionLeft)
        compose.onNodeWithTag("sources:searching").assertIsFocused()

        answers.trySend(streamResults(torrentio, first, second))
        compose.waitForIdle()

        compose.onNodeWithTag("source:playing").assertIsFocused()
    }

    @Test
    fun whenNobodyHasItFocusIsOnTryAgainWhichAsksAgain() {
        show()
        streams.respond("tt1", streamResults(torrentio))
        openSources()
        compose.onNodeWithTag("btn:retry").assertIsFocused()

        streams.respond("tt1", streamResults(torrentio, first, second))
        press(Key.DirectionCenter)

        compose.onNodeWithTag("source:playing").assertIsFocused()
    }

    @Test
    fun upFromTheReleasesReachesTheResolutions() {
        val uhd = second.copy(name = "[RD+] Torrentio\n4k", description = "Dune.2021.2160p.B\n💾 8 GB")
        show(first, uhd)
        openSources()

        // Up goes to the nearest of them, Left from there to the first.
        press(Key.DirectionUp)
        repeat(2) { press(Key.DirectionLeft) }
        compose.onNodeWithTag("segment:0").assertIsFocused()
        press(Key.DirectionRight)
        press(Key.DirectionCenter)

        compose.onNodeWithTag("segment:1").assertIsFocused()
        compose.onNodeWithTag("source:playing").assertDoesNotExist()
    }

    @Test
    fun aFailuresChooseAnotherOpensThemAndBackReturnsToIt() {
        show()
        controller.report(PlaybackStatus.Error(PlaybackError.CorruptMedia))
        compose.waitForIdle()
        compose.onNodeWithTag("player:another").assertIsFocused()

        press(Key.DirectionCenter)
        compose.onNodeWithTag("source:playing").assertIsFocused()
        back()

        compose.onNodeWithTag("player:another").assertIsFocused()
        assertEquals(emptyList<String>(), left)
    }

    @Test
    fun onceAReleaseChosenAfterAFailurePlaysFocusIsOnTheButtons() {
        show()
        controller.report(PlaybackStatus.Error(PlaybackError.CorruptMedia))
        compose.waitForIdle()

        press(Key.DirectionCenter)
        press(Key.DirectionDown)
        press(Key.DirectionCenter)
        filmPlays()
        compose.waitForIdle()

        assertEquals(listOf("A", "B"), opened)
        compose.onNodeWithTag("player:open-sources").assertIsFocused()
    }
}
