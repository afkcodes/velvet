package codes.afk.velvet.feature.detail

import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.theme.Accent
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.Paper
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.model.Resolution
import codes.afk.velvet.core.testing.PhoneScreenshotTest
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.core.ui.sources.SourceFilter
import codes.afk.velvet.core.ui.sources.SourcesContent
import codes.afk.velvet.feature.detail.preview.DetailSamples
import codes.afk.velvet.feature.detail.ui.tv.DetailTvScreen
import kotlinx.collections.immutable.toPersistentList
import org.junit.Before
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * The title page and its sources on TV (960 x 540 dp) as the approved mocks draw them (`tv-series`, `tv-sources`), on
 * Ink with Scarlet, Charcoal with Amber and Paper with Azure, focus where each opens: Resume (or Play), and the release
 * Play picks in the panel.
 */
class DetailTvHanjiScreenshotTest : TvScreenshotTest() {
    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    private fun show(state: DetailUiState, paper: Paper, accent: Accent, openSources: Boolean = false) {
        compose.setContent {
            VelvetTheme(FormFactor.Tv, paper, accent) {
                DetailTvScreen(
                    state,
                    RecordingDetailActions(),
                    openSources = openSources,
                    baker = BakedHere,
                    tint = SeriesTint,
                )
            }
        }
        compose.mainClock.advanceTimeBy(SETTLED_MILLIS)
        compose.waitForIdle()
    }

    @Test
    fun seriesOnInkWithScarlet() {
        show(DetailSamples.series, Paper.Ink, Accent.Scarlet)
        capture("tv-hanji-series-ink-scarlet")
    }

    @Test
    fun seriesOnPaperWithAzure() {
        show(DetailSamples.series, Paper.Paper, Accent.Azure)
        capture("tv-hanji-series-paper-azure")
    }

    @Test
    fun movieOnCharcoalWithAmber() {
        show(DetailSamples.movie, Paper.Charcoal, Accent.Amber)
        capture("tv-hanji-movie-charcoal-amber")
    }

    @Test
    fun sourcesOnInkWithScarlet() {
        show(DetailSamples.series, Paper.Ink, Accent.Scarlet, openSources = true)
        capture("tv-hanji-sources-ink-scarlet")
    }

    @Test
    fun sourcesOnPaperWithAzure() {
        show(DetailSamples.series, Paper.Paper, Accent.Azure, openSources = true)
        capture("tv-hanji-sources-paper-azure")
    }

    @Test
    fun theMenuOnInkWithScarlet() {
        show(DetailSamples.series, Paper.Ink, Accent.Scarlet)
        compose.onNodeWithTag("btn:more").performClick()
        compose.mainClock.advanceTimeBy(SETTLED_MILLIS)
        compose.waitForIdle()
        capture("tv-hanji-menu-ink-scarlet")
    }

    private companion object {
        const val SETTLED_MILLIS = 1_500L
    }
}

/**
 * The title page and its Sources sheet on the phone (412 x 915 dp), as the approved mocks draw them (`phone-title`,
 * `phone-title-amber`, `phone-sources-sheet`), on Ink with Scarlet and with Amber, and on Paper with Azure.
 */
class DetailPhoneHanjiScreenshotTest : PhoneScreenshotTest() {
    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    private fun show(state: DetailUiState, paper: Paper, accent: Accent, openSources: Boolean = false) {
        compose.setContent {
            DetailPhoneHost(state, RecordingDetailActions(), openSources = openSources, paper = paper, accent = accent)
        }
        compose.mainClock.advanceTimeBy(SETTLED_MILLIS)
        compose.waitForIdle()
    }

    /** The window: the override of the insets composes the screen in a second root inside it. */
    private fun window() = compose.onAllNodes(isRoot()).onFirst()

    @Test
    fun movieOnInkWithScarlet() {
        show(DetailSamples.movieResuming, Paper.Ink, Accent.Scarlet)
        capture("phone-hanji-title-ink-scarlet", window())
    }

    @Test
    fun movieOnInkWithAmber() {
        show(DetailSamples.movieResuming, Paper.Ink, Accent.Amber)
        capture("phone-hanji-title-ink-amber", window())
    }

    @Test
    fun movieOnPaperWithAzure() {
        show(DetailSamples.movieResuming, Paper.Paper, Accent.Azure)
        capture("phone-hanji-title-paper-azure", window())
    }

    /**
     * At 200 %, from Play down: Start over takes its own line under what is left, and Play picks reflows, the count
     * under its words.
     */
    @Test
    @Config(fontScale = 2f)
    fun movieOnInkAtFont200() {
        showFromPlay(DetailSamples.movieResuming, Paper.Ink, Accent.Scarlet)
        capture("phone-hanji-title-ink-scarlet-font-200", window())
    }

    @Test
    @Config(fontScale = 2f)
    fun movieOnPaperAtFont200() {
        showFromPlay(DetailSamples.movieResuming, Paper.Paper, Accent.Azure)
        capture("phone-hanji-title-paper-azure-font-200", window())
    }

    private fun showFromPlay(state: DetailUiState, paper: Paper, accent: Accent) {
        show(state, paper, accent)
        compose.onNodeWithTag("detail:list").performScrollToKey("actions")
        compose.mainClock.advanceTimeBy(SETTLED_MILLIS)
        compose.waitForIdle()
    }

    @Test
    fun theStoryAndTheFactsOnInk() {
        show(DetailSamples.movieResuming, Paper.Ink, Accent.Scarlet)
        compose.onNodeWithTag("detail:list").performScrollToKey("facts")
        compose.mainClock.advanceTimeBy(SETTLED_MILLIS)
        compose.waitForIdle()
        capture("phone-hanji-title-facts-ink-scarlet", window())
    }

    @Test
    fun seriesEpisodesOnCharcoalWithAmber() {
        show(DetailSamples.series, Paper.Charcoal, Accent.Amber)
        compose.onNodeWithTag("detail:list").performScrollToKey("episodes")
        compose.mainClock.advanceTimeBy(SETTLED_MILLIS)
        compose.waitForIdle()
        capture("phone-hanji-title-episodes-charcoal-amber", window())
    }

    /** The Sources sheet with 4K chosen, as the mock shows it. */
    private val fourK: DetailUiState.Loaded
        get() {
            val found = DetailSamples.found
            val filters = found.filters.map { it.copy(selected = it.filter == SourceFilter.Only(Resolution.Uhd)) }
            val rows = found.rows.filter { "4K" in it.badges }
            val shown = found.copy(filters = filters.toPersistentList(), rows = rows.toPersistentList())
            return DetailSamples.movieResuming.copy(sources = DetailSamples.movieResuming.sources.copy(content = shown))
        }

    @Test
    fun sourcesSheetOnInkWithScarlet() {
        show(fourK, Paper.Ink, Accent.Scarlet, openSources = true)
        capture("phone-hanji-sources-ink-scarlet", window())
    }

    @Test
    fun sourcesSheetOnPaperWithAzure() {
        show(DetailSamples.movieResuming, Paper.Paper, Accent.Azure, openSources = true)
        capture("phone-hanji-sources-paper-azure", window())
    }

    @Test
    fun sourcesLookingOnInk() {
        val looking =
            DetailSamples.movieResuming.copy(
                sources = DetailSamples.movieResuming.sources.copy(content = SourcesContent.Searching)
            )
        show(looking, Paper.Ink, Accent.Scarlet)
        capture("phone-hanji-title-looking-ink-scarlet", window())
    }

    private companion object {
        const val SETTLED_MILLIS = 1_500L
    }
}
