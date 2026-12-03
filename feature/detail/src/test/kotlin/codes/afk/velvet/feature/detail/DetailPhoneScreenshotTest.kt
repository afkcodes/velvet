package codes.afk.velvet.feature.detail

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.frost.bakeRoomGrain
import codes.afk.velvet.core.testing.ScreenshotTest
import codes.afk.velvet.core.testing.allowWindowBlurs
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.core.ui.sources.SourcesContent
import codes.afk.velvet.feature.detail.preview.DetailSamples
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import org.junit.Before
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * Every state of a title's page on the phone at the size the Title mock is drawn for (the POCO: 393 x 873 dp at 2.75x),
 * in the app's frame, under the tab bar and with the POCO's insets. Glass is live, as on the POCO.
 */
@Config(qualifiers = "w393dp-h873dp-440dpi")
class DetailPhoneScreenshotTest : ScreenshotTest() {
    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
        allowWindowBlurs()
        bakeRoomGrain(ApplicationProvider.getApplicationContext<Context>().resources.displayMetrics.density)
    }

    private fun show(state: DetailUiState, cover: String? = null, openSources: Boolean = false) {
        compose.setContent {
            DetailPhoneHost(state, RecordingDetailActions(), cover = cover, openSources = openSources)
        }
        compose.waitForIdle()
    }

    private fun settle() {
        compose.mainClock.advanceTimeBy(SETTLED_MILLIS)
        compose.waitForIdle()
    }

    /** The window: the override of the insets composes the screen in a second root inside it. */
    private fun window() = compose.onAllNodes(isRoot()).onFirst()

    @Test
    fun movie() {
        show(DetailSamples.movie)
        capture("phone-title-movie", window())
    }

    @Test @Config(fontScale = 1.3f) fun topAtFont130() = atLargeFont("phone-title-font-130", null)

    @Test @Config(fontScale = 2f) fun topAtFont200() = atLargeFont("phone-title-font-200", null)

    @Test
    @Config(fontScale = 1.3f)
    fun moreAtFont130() = atLargeFont("phone-title-more-font-130", "more", DetailSamples.movie)

    @Test
    @Config(fontScale = 2f)
    fun moreAtFont200() = atLargeFont("phone-title-more-font-200", "more", DetailSamples.movie)

    @Test @Config(fontScale = 2f) fun episodesAtFont200() = atLargeFont("phone-title-episodes-font-200", "episodes")

    /** A page as a larger system font lays it, at the top or scrolled to the section under [key]. */
    private fun atLargeFont(name: String, key: String?, state: DetailUiState = DetailSamples.series) {
        show(state)
        if (key != null) compose.onNodeWithTag("detail:list").performScrollToKey(key)
        settle()
        capture(name, window())
    }

    @Test
    fun series() {
        show(DetailSamples.series)
        capture("phone-title-series", window())
    }

    /** A logo that cannot be loaded (metahub's 404): the title's name stands in its place, the blur under it. */
    @Test
    fun missingLogo() {
        show(DetailSamples.missingLogo)
        capture("phone-title-missing-logo", window())
    }

    @Test
    fun seriesEpisodes() {
        show(DetailSamples.series)
        compose.onNodeWithTag("detail:list").performScrollToKey("episodes")
        settle()
        capture("phone-title-series-episodes", window())
    }

    /** Four seasons do not fit beside "Episodes": they are the seasons' picker, "Season 4 ⌄". */
    @Test
    fun seriesManySeasons() {
        showManySeasons()
        capture("phone-title-series-many-seasons", window())
    }

    /** The seasons' picker raises the sheet: every season, what each holds, the one shown ticked. */
    @Test
    fun seriesSeasonsSheet() {
        showManySeasons()
        compose.onNodeWithTag("detail:seasons").performClick()
        settle()
        capture("phone-title-seasons-sheet", window())
    }

    /** An episode's sources, as its button or a long press raises them: the sheet's words say which episode. */
    private fun episodeSheet(name: String, content: SourcesContent) {
        show(DetailSamples.episodeSources(number = 4, content = content), openSources = true)
        settle()
        capture(name, window())
    }

    @Test fun episodeSourcesFound() = episodeSheet("phone-title-episode-sources", DetailSamples.found)

    @Test fun episodeSourcesLooking() = episodeSheet("phone-title-episode-sources-looking", SourcesContent.Searching)

    @Test
    fun episodeSourcesNone() =
        episodeSheet("phone-title-episode-sources-none", SourcesContent.NoneFound(persistentListOf()))

    @Test
    fun episodeSourcesFailed() =
        episodeSheet(
            "phone-title-episode-sources-failed",
            SourcesContent.Failed(persistentListOf("No answer from Torrentio")),
        )

    /** At twice the type size the words give up their room to the button, and nothing clips or overlaps. */
    @Test
    @Config(qualifiers = "w393dp-h873dp-440dpi", fontScale = 2f)
    fun seriesEpisodesAtLargeType() {
        show(DetailSamples.series)
        compose.onNodeWithTag("detail:list").performScrollToKey("episodes")
        settle()
        capture("phone-title-series-episodes-large-type", window())
    }

    private fun showManySeasons() {
        val many = (1..4).map { SeasonUi(it, "Season $it", episodes = 6 + it) }.toPersistentList()
        val episodes = checkNotNull(DetailSamples.series.episodes).copy(seasons = many, season = 4)
        show(DetailSamples.series.copy(episodes = episodes))
        compose.onNodeWithTag("detail:list").performScrollToKey("episodes")
        settle()
    }

    @Test
    fun movieMore() {
        show(DetailSamples.movie)
        compose.onNodeWithTag("detail:list").performScrollToKey("more")
        settle()
        capture("phone-title-movie-more", window())
    }

    @Test
    fun sources() {
        show(DetailSamples.movie)
        compose.onNodeWithTag("btn:sources").performClick()
        settle()
        capture("phone-title-sources", window())
    }

    /** On a slow connection: what it carries first, and the releases that need more say they may stall. */
    @Test
    fun sourcesOnASlowConnection() {
        show(DetailSamples.slowConnection)
        compose.onNodeWithTag("btn:sources").performClick()
        settle()
        compose.onNodeWithText("May stall: needs about 68 Mb/s, this connection gives about 25").assertIsDisplayed()
        capture("phone-title-sources-may-stall", window())
    }

    @Test
    fun menu() {
        show(DetailSamples.series)
        compose.onNodeWithTag("btn:more").performClick()
        settle()
        capture("phone-title-menu", window())
    }

    @Test
    fun stillLooking() {
        show(DetailSamples.stillLooking)
        capture("phone-title-still-looking", window())
    }

    @Test
    fun nothingToPlay() {
        show(DetailSamples.nothingToPlay)
        capture("phone-title-nothing-to-play", window())
    }

    @Test
    fun nothingToPlaySources() {
        show(DetailSamples.nothingToPlay)
        compose.onNodeWithTag("btn:sources").performClick()
        settle()
        capture("phone-title-sources-none", window())
    }

    @Test
    fun loadingWithTheCardsPicture() {
        show(DetailUiState.Loading, cover = DetailSamples.COVER)
        capture("phone-title-loading", window())
    }

    @Test
    fun failed() {
        show(DetailUiState.Failed)
        capture("phone-title-failed", window())
    }

    private companion object {
        /** The sheet's spring and the strip's fade have settled well within this. */
        const val SETTLED_MILLIS = 1_500L
    }
}
