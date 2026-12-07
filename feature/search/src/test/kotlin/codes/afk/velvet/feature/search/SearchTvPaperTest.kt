package codes.afk.velvet.feature.search

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.theme.Accent
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.Paper
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.core.ui.TopDestination
import codes.afk.velvet.feature.search.ui.tv.SearchTvScreen
import kotlinx.collections.immutable.persistentListOf
import org.junit.Before
import org.junit.Test

/**
 * Search on TV on the warm white paper with Azure, and on Ink with Teal: every word reads, and focus is the accent's
 * ring on the lighter surface (a key grows with it; a row never does).
 */
@OptIn(ExperimentalTestApi::class)
class SearchTvPaperTest : TvScreenshotTest() {
    private val bar = persistentListOf(TopDestination.Home, TopDestination.Library, TopDestination.Search)

    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    private fun show(state: SearchUiState, paper: Paper, accent: Accent) {
        compose.setContent {
            VelvetTheme(FormFactor.Tv, paper, accent) { SearchTvScreen(state, bar, RecordingActions(), {}) }
        }
        compose.waitForIdle()
    }

    private fun right(times: Int) {
        repeat(times) { compose.onNodeWithTag("screen:search").performKeyInput { pressKey(Key.DirectionRight) } }
        compose.waitForIdle()
    }

    @Test
    fun foundOnPaper() {
        show(SearchSamples.foundWithSeries, Paper.Paper, Accent.Azure)
        capture("tv-search-found-paper-azure")
    }

    @Test
    fun nothingFoundOnPaper() {
        show(SearchSamples.empty, Paper.Paper, Accent.Azure)
        capture("tv-search-empty-paper-azure")
    }

    @Test
    fun recentInFocusOnPaper() {
        show(SearchSamples.recent, Paper.Paper, Accent.Azure)
        right(RESULTS)
        capture("tv-search-recent-focused-paper-azure")
    }

    @Test
    fun recentInFocusWithTeal() {
        show(SearchSamples.recent, Paper.Ink, Accent.Teal)
        right(RESULTS)
        capture("tv-search-recent-focused-teal")
    }

    private companion object {
        /** Right from the first letter this many times reaches the results. */
        const val RESULTS = 6
    }
}
