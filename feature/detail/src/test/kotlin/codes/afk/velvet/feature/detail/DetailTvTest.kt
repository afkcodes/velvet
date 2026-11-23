package codes.afk.velvet.feature.detail

import androidx.activity.OnBackPressedDispatcherOwner
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.feature.detail.preview.DetailSamples
import codes.afk.velvet.feature.detail.ui.tv.DetailTvScreen
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** A title's page on TV, driven with the remote only (arrows, OK, Back), and its screenshots. */
@OptIn(ExperimentalTestApi::class)
class DetailTvTest : TvScreenshotTest() {
    private val actions = RecordingDetailActions()
    private var backOwner: OnBackPressedDispatcherOwner? = null

    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    private fun show(state: DetailUiState = DetailSamples.series, openSources: Boolean = false) {
        compose.setContent {
            backOwner = LocalContext.current as OnBackPressedDispatcherOwner
            VelvetTheme(FormFactor.Tv) { DetailTvScreen(state, actions, openSources = openSources) }
        }
        settle()
    }

    private fun settle() {
        compose.mainClock.advanceTimeBy(SETTLED_MILLIS)
        compose.waitForIdle()
    }

    /** An episode's card: the surface that takes focus, which says the episode's title. */
    private fun episode(title: String) = compose.onNode(hasContentDescription(title) and hasClickAction())

    private fun press(key: Key) {
        compose.onRoot().performKeyInput { pressKey(key) }
        settle()
    }

    /** The system Back, as the remote's Back button reaches the app: through the activity's dispatcher. */
    private fun back() {
        compose.runOnUiThread { checkNotNull(backOwner).onBackPressedDispatcher.onBackPressed() }
        settle()
    }

    @Test
    fun focusStartsOnPlay() {
        show()
        compose.onNodeWithTag("btn:play").assertIsFocused()
    }

    @Test
    fun okOnPlayPlays() {
        show()
        press(Key.DirectionCenter)
        assertEquals(listOf("play"), actions.calls)
    }

    @Test
    fun sourcesOpenOnThePickAndBackClosesThemOntoTheirButton() {
        show()
        press(Key.DirectionLeft)
        compose.onNodeWithTag("btn:sources").assertIsFocused()
        press(Key.DirectionCenter)
        compose.onNodeWithTag("source:a/0").assertIsFocused()
        back()
        compose.onNodeWithTag("panel").assertDoesNotExist()
        compose.onNodeWithTag("btn:sources").assertIsFocused()
        assertEquals(listOf("sources closed"), actions.calls)
    }

    @Test
    fun focusStaysInTheOpenPanel() {
        show()
        press(Key.DirectionLeft)
        press(Key.DirectionCenter)
        press(Key.DirectionLeft)
        press(Key.DirectionLeft)
        compose.onNodeWithTag("source:a/0").assertIsFocused()
    }

    @Test
    fun okOnAReleaseStartsItAndClosesThePanel() {
        show()
        press(Key.DirectionLeft)
        press(Key.DirectionCenter)
        press(Key.DirectionDown)
        press(Key.DirectionCenter)
        compose.onNodeWithTag("panel").assertDoesNotExist()
        assertEquals(listOf("source a/1", "sources closed"), actions.calls)
    }

    @Test
    fun choosingAnotherOpensTheSourcesWithFocusInThem() {
        show(openSources = true)
        compose.onNodeWithTag("source:a/0").assertIsFocused()
    }

    @Test
    fun theMenuOpensFromItsButtonAndDoesWhatIsChosen() {
        show()
        press(Key.DirectionRight)
        press(Key.DirectionRight)
        compose.onNodeWithTag("btn:more").assertIsFocused()
        press(Key.DirectionCenter)
        compose.onNodeWithTag("menu:Start over").assertIsFocused()
        press(Key.DirectionCenter)
        compose.onNodeWithTag("panel").assertDoesNotExist()
        compose.onNodeWithTag("btn:more").assertIsFocused()
        assertEquals(listOf("action ${TitleAction.StartOver("tt9100:2:3")}"), actions.calls)
    }

    @Test
    fun downFromPlayReachesTheEpisodesAndTheRowRemembersItsPlace() {
        show()
        press(Key.DirectionDown)
        // The seasons first, then the stills.
        compose.onNodeWithTag("segment:1").assertIsFocused()
        press(Key.DirectionDown)
        press(Key.DirectionRight)
        press(Key.DirectionRight)
        episode("Who Is Calling?").assertIsFocused()
        press(Key.DirectionUp)
        compose.onNodeWithTag("segment:1").assertIsFocused()
        press(Key.DirectionDown)
        episode("Who Is Calling?").assertIsFocused()
        press(Key.DirectionCenter)
        assertEquals(listOf("episode tt9100:2:3"), actions.calls)
    }

    @Test
    fun failedOffersTryAgainFocused() {
        show(DetailUiState.Failed)
        compose.onNodeWithTag("btn:retry").assertIsFocused()
        press(Key.DirectionCenter)
        assertEquals(listOf("retry"), actions.calls)
    }

    @Test
    fun seriesScreenshot() {
        show()
        capture("tv-title-series")
    }

    @Test
    fun movieScreenshot() {
        show(DetailSamples.movie)
        capture("tv-title-movie")
    }

    @Test
    fun sourcesScreenshot() {
        show(openSources = true)
        capture("tv-title-sources")
    }

    private companion object {
        const val SETTLED_MILLIS = 1_500L
    }
}
