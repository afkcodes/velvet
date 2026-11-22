package codes.afk.velvet.feature.streams

import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.PhoneScreenshotTest
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.feature.streams.preview.NoActions
import codes.afk.velvet.feature.streams.preview.StreamsSamples
import codes.afk.velvet.feature.streams.ui.phone.StreamsPhoneScreen
import codes.afk.velvet.feature.streams.ui.tv.StreamsTvScreen
import org.junit.Before
import org.junit.Test

/** Every state of the stream list on the phone (412 x 915 dp). */
class StreamsPhoneScreenshotTest : PhoneScreenshotTest() {
    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    private fun show(state: StreamsUiState) {
        compose.setContent { VelvetTheme(FormFactor.Phone) { StreamsPhoneScreen(state, NoActions) } }
        compose.waitForIdle()
    }

    @Test
    fun loading() {
        show(StreamsSamples.loading)
        capture("phone-streams-loading")
    }

    @Test
    fun full() {
        show(StreamsSamples.full)
        capture("phone-streams-full")
    }

    @Test
    fun partialFailureWhileStillAsking() {
        show(StreamsSamples.partial)
        capture("phone-streams-partial")
    }

    @Test
    fun empty() {
        show(StreamsSamples.empty)
        capture("phone-streams-empty")
    }

    @Test
    fun failed() {
        show(StreamsSamples.failed)
        capture("phone-streams-failed")
    }
}

/** The stream list on TV (960 x 540 dp), its states and focus. */
class StreamsTvScreenshotTest : TvScreenshotTest() {
    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    private fun show(state: StreamsUiState) {
        compose.setContent { VelvetTheme(FormFactor.Tv) { StreamsTvScreen(state, NoActions) } }
        compose.waitForIdle()
    }

    @Test
    fun loading() {
        show(StreamsSamples.loading)
        capture("tv-streams-loading")
    }

    @Test
    fun fullWithFirstReleaseFocused() {
        show(StreamsSamples.full)
        capture("tv-streams-full")
    }

    @Test
    fun partialFailureWhileStillAsking() {
        show(StreamsSamples.partial)
        capture("tv-streams-partial")
    }

    @Test
    fun emptyWithTryAgainFocused() {
        show(StreamsSamples.empty)
        capture("tv-streams-empty")
    }
}
