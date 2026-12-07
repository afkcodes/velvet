package codes.afk.velvet.feature.detail

import androidx.activity.OnBackPressedDispatcherOwner
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.model.Resolution
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.core.ui.label
import codes.afk.velvet.core.ui.sources.SourceFilter
import codes.afk.velvet.core.ui.sources.SourceFilterUi
import codes.afk.velvet.core.ui.sources.SourcesContent
import codes.afk.velvet.feature.detail.preview.DetailSamples
import codes.afk.velvet.feature.detail.ui.tv.DetailTvScreen
import kotlinx.collections.immutable.toPersistentList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
            VelvetTheme(FormFactor.Tv) {
                DetailTvScreen(state, actions, openSources = openSources, baker = BakedHere, tint = SeriesTint)
            }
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
    fun openedBeforeAnAddOnAnsweredThePanelKeepsFocusAndItGoesToThePickAsTheyAnswer() {
        val looking = DetailSamples.series.sources.copy(content = SourcesContent.Searching)
        var state by mutableStateOf<DetailUiState>(DetailSamples.series.copy(sources = looking))
        compose.setContent {
            backOwner = LocalContext.current as OnBackPressedDispatcherOwner
            VelvetTheme(FormFactor.Tv) {
                DetailTvScreen(state, actions, openSources = true, baker = BakedHere, tint = SeriesTint)
            }
        }
        settle()
        compose.onNodeWithTag("sources:searching").assertIsFocused()

        state = DetailSamples.series
        settle()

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
        // The seasons first, on the one shown (Season 2), then the stills.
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

    /** Holds OK down past the long-press time, as the remote does, then lets go. */
    private fun longPressOk() {
        compose.onRoot().performKeyInput {
            keyDown(Key.DirectionCenter)
            advanceEventTime(LONG_PRESS_MILLIS)
            keyUp(Key.DirectionCenter)
        }
        settle()
    }

    private fun showAnsweringEpisodeSources() {
        var state by mutableStateOf<DetailUiState>(DetailSamples.series)
        actions.onEpisodeSourcesAsked = { videoId ->
            state = DetailSamples.episodeSources(videoId.substringAfterLast(':').toInt())
        }
        compose.setContent {
            backOwner = LocalContext.current as OnBackPressedDispatcherOwner
            VelvetTheme(FormFactor.Tv) { DetailTvScreen(state, actions, baker = BakedHere, tint = SeriesTint) }
        }
        settle()
    }

    private fun focusEpisode(title: String) {
        press(Key.DirectionDown)
        press(Key.DirectionDown)
        while (!runCatching { episode(title).assertIsFocused() }.isSuccess) press(Key.DirectionRight)
    }

    @Test
    fun aLongPressOfOkOnAnEpisodeOpensItsSourcesAndBackReturnsToIt() {
        showAnsweringEpisodeSources()
        focusEpisode("Deadline")
        longPressOk()
        compose.onNodeWithTag("source:a/0").assertIsFocused()
        compose.onNodeWithText("S2 · E4 · Deadline · 6 found").assertIsDisplayed()
        assertEquals(listOf("episode sources tt9100:2:4"), actions.calls)

        back()

        compose.onNodeWithTag("panel").assertDoesNotExist()
        episode("Deadline").assertIsFocused()
        assertEquals(listOf("episode sources tt9100:2:4", "sources closed"), actions.calls)
    }

    @Test
    fun aShortOkOnAnEpisodeStillPlaysItBestRelease() {
        showAnsweringEpisodeSources()
        focusEpisode("Deadline")
        press(Key.DirectionCenter)
        assertEquals(listOf("episode tt9100:2:4"), actions.calls)
    }

    @Test
    fun okOnAReleaseOfAnEpisodeStartsItAndFocusStaysOnTheEpisodeAfterBack() {
        showAnsweringEpisodeSources()
        focusEpisode("Deadline")
        longPressOk()
        press(Key.DirectionDown)
        press(Key.DirectionCenter)
        compose.onNodeWithTag("panel").assertDoesNotExist()
        assertEquals(listOf("episode sources tt9100:2:4", "source a/1", "sources closed"), actions.calls)
        episode("Deadline").assertIsFocused()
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

    /** On a slow connection: the releases that need more than it carries say they may stall, in the panel too. */
    @Test
    fun sourcesOnASlowConnectionScreenshot() {
        show(DetailSamples.slowConnection, openSources = true)
        compose.onNodeWithText("May stall: needs about 68 Mb/s, this connection gives about 25").assertIsDisplayed()
        capture("tv-title-sources-may-stall")
    }

    @Test
    fun aLogoThatCannotBeLoadedGivesWayToTheTitlesName() {
        show(DetailSamples.missingLogo)
        compose.onNode(hasText("The Long Shore") and hasAnyAncestor(hasTestTag("detail:words"))).assertIsDisplayed()
        capture("tv-title-missing-logo")
    }

    /**
     * A title offered in all five resolutions, as many as Torrentio has for some: more filters than the panel is wide.
     */
    private val everyResolution: DetailUiState
        get() {
            val counts = listOf(3, 128, 96, 41, 7)
            val filters =
                listOf(SourceFilterUi(SourceFilter.All, "All", counts.sum(), selected = true)) +
                    Resolution.entries.zip(counts) { resolution, count ->
                        SourceFilterUi(SourceFilter.Only(resolution), resolution.label, count, selected = false)
                    }
            val found = DetailSamples.found.copy(found = counts.sum(), filters = filters.toPersistentList())
            return DetailSamples.series.copy(sources = DetailSamples.series.sources.copy(content = found))
        }

    private fun filter(index: Int) =
        compose.onNode(hasTestTag("segment:$index") and hasAnyAncestor(hasTestTag("sources:filters")))

    /** Up from the releases to the filters, then Right to the last, 480p. */
    private fun focusTheLastFilter() {
        show(everyResolution, openSources = true)
        press(Key.DirectionUp)
        repeat(Resolution.entries.size) { press(Key.DirectionRight) }
    }

    @Test
    fun withEveryResolutionTheFiltersScrollToTheLastWholeAndOkChoosesIt() {
        focusTheLastFilter()
        val last = filter(Resolution.entries.size)
        last.assertIsFocused().assertIsDisplayed()
        // Scrolled into view whole, not squeezed into what the panel has left (a pill is never narrower than tall), and
        // with room beyond it for its light before the panel's edge.
        val bounds = last.getUnclippedBoundsInRoot()
        val row = compose.onNodeWithTag("sources:filters").getBoundsInRoot()
        assertTrue("$bounds", bounds.width >= bounds.height)
        assertTrue("$bounds in $row", row.right - bounds.right >= 16.dp)
        press(Key.DirectionCenter)
        assertEquals(listOf("filter ${SourceFilter.Only(Resolution.Sd)}"), actions.calls)
    }

    @Test
    fun everyResolutionSourcesScreenshot() {
        focusTheLastFilter()
        capture("tv-title-sources-every-resolution")
    }

    private companion object {
        const val SETTLED_MILLIS = 1_500L
        const val LONG_PRESS_MILLIS = 700L
    }
}
