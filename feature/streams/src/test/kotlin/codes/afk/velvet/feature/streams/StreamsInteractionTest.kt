package codes.afk.velvet.feature.streams

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.PhoneScreenshotTest
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.feature.streams.preview.StreamsSamples
import codes.afk.velvet.feature.streams.ui.phone.StreamsPhoneScreen
import codes.afk.velvet.feature.streams.ui.tv.StreamsTvScreen
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** Records what the user did on the list. */
internal class RecordingActions : StreamsActions {
    val chosen = mutableListOf<String>()
    var retries = 0
    var backs = 0

    override fun onChoose(key: String) {
        chosen += key
    }

    override fun onRetry() {
        retries++
    }

    override fun onBack() {
        backs++
    }
}

/** The list on TV driven with the remote: key events only, never touch. */
@OptIn(ExperimentalTestApi::class)
class StreamsTvInteractionTest : TvScreenshotTest() {
    private val actions = RecordingActions()

    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    private fun show(state: StreamsUiState) {
        compose.setContent { VelvetTheme(FormFactor.Tv) { StreamsTvScreen(state, actions) } }
        compose.waitForIdle()
    }

    private fun press(key: Key) {
        compose.onRoot().performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }

    @Test
    fun focusStartsOnTheFirstRelease() {
        show(StreamsSamples.full)

        compose.onNodeWithTag("release:aiostreams/0").assertIsFocused()
    }

    @Test
    fun downWalksTheReleasesOfEverySection() {
        show(StreamsSamples.full)

        press(Key.DirectionDown)
        compose.onNodeWithTag("release:aiostreams/1").assertIsFocused()
        compose.onNodeWithTag("release:aiostreams/0").assertIsNotFocused()
        press(Key.DirectionDown)
        press(Key.DirectionDown)
        compose.onNodeWithTag("release:torrentio/0").assertIsFocused()
        press(Key.DirectionUp)
        compose.onNodeWithTag("release:aiostreams/2").assertIsFocused()
    }

    @Test
    fun okChoosesTheFocusedRelease() {
        show(StreamsSamples.full)

        press(Key.DirectionDown)
        press(Key.DirectionCenter)

        assertEquals(listOf("aiostreams/1"), actions.chosen)
    }

    @Test
    fun withNothingToChooseFocusIsOnTryAgain() {
        show(StreamsSamples.empty)

        compose.onNodeWithTag("streams:retry").assertIsFocused()
        press(Key.DirectionCenter)
        assertEquals(1, actions.retries)
    }
}

/** The list on the phone, by touch. */
class StreamsPhoneInteractionTest : PhoneScreenshotTest() {
    private val actions = RecordingActions()

    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    private fun show(state: StreamsUiState) {
        compose.setContent { VelvetTheme(FormFactor.Phone) { StreamsPhoneScreen(state, actions) } }
        compose.waitForIdle()
    }

    @Test
    fun tappingAReleaseChoosesIt() {
        show(StreamsSamples.full)

        compose.onNodeWithContentDescription("Play [TB+] AIOStreams 1080p").performClick()

        assertEquals(listOf("aiostreams/1"), actions.chosen)
    }

    @Test
    fun theBackButtonLeaves() {
        show(StreamsSamples.full)

        compose.onNodeWithTag("streams:back").performClick()

        assertEquals(1, actions.backs)
    }

    @Test
    fun tryAgainAsksTheAddOnsAgain() {
        show(StreamsSamples.failed)

        compose.onNodeWithTag("streams:retry").performClick()

        assertEquals(1, actions.retries)
    }
}
