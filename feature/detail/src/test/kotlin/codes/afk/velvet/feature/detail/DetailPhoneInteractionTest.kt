package codes.afk.velvet.feature.detail

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.component.SheetState
import codes.afk.velvet.core.testing.ScreenshotTest
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.feature.detail.preview.DetailSamples
import codes.afk.velvet.feature.detail.ui.phone.SOURCES_SHEET
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.robolectric.annotation.Config

/** A title's page on the phone, tapped: what each control asks for, and the sheets it raises. */
@Config(qualifiers = "w393dp-h873dp-440dpi")
class DetailPhoneInteractionTest : ScreenshotTest() {
    private val actions = RecordingDetailActions()
    private var sheet: SheetState? = null

    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    private fun show(state: DetailUiState, openSources: Boolean = false, seeAll: Boolean = false) {
        compose.setContent {
            DetailPhoneHost(state, actions, openSources = openSources, seeAll = seeAll, onSheet = { sheet = it })
        }
        compose.waitForIdle()
    }

    private fun settle() {
        compose.mainClock.advanceTimeBy(SETTLED_MILLIS)
        compose.waitForIdle()
    }

    @Test
    fun playStartsWhatPlayPlays() {
        show(DetailSamples.movie)
        compose.onNodeWithTag("btn:play").performClick()
        assertEquals(listOf("play"), actions.calls)
    }

    @Test
    fun whileLookingPlayTakesNoPress() {
        show(DetailSamples.stillLooking)
        compose.onNodeWithText("Still looking…").assertIsDisplayed()
        compose.onNodeWithTag("btn:play").performClick()
        assertEquals(emptyList<String>(), actions.calls)
    }

    @Test
    fun withNothingToPlayTryAgainAsksAgain() {
        show(DetailSamples.nothingToPlay)
        compose.onNodeWithText("Nothing to play").assertIsDisplayed()
        compose.onNodeWithTag("btn:retry").performClick()
        assertEquals(listOf("retry"), actions.calls)
    }

    @Test
    fun badgesKnownToBeNoneLeaveNoRowAndTheWordsStandLower() {
        var state by mutableStateOf<DetailUiState>(DetailSamples.nothingToPlay.copy(badgeRow = true))
        compose.setContent { DetailPhoneHost(state, actions) }
        compose.waitForIdle()
        val reserved = compose.onNodeWithTag("detail:words").getBoundsInRoot().top
        compose.onNodeWithTag("detail:badges").assertExists()

        compose.runOnIdle { state = DetailSamples.nothingToPlay }
        compose.waitForIdle()
        val none = compose.onNodeWithTag("detail:words").getBoundsInRoot().top
        compose.onNodeWithTag("detail:badges").assertDoesNotExist()
        assertEquals("the words stand a badges' row lower", BADGE_ROW_DP, (none - reserved).value, 1f)
    }

    @Test
    fun myListToggles() {
        show(DetailSamples.movie)
        compose.onNodeWithTag("btn:list").performClick()
        assertEquals(listOf("action ${TitleAction.ToggleMyList}"), actions.calls)
    }

    @Test
    fun sourcesRaiseTheSheetAndARowStartsItsReleaseAndLowersIt() {
        show(DetailSamples.movie)
        compose.onNodeWithTag("btn:sources").performClick()
        settle()
        assertTrue(checkNotNull(sheet).isShowing(SOURCES_SHEET))
        compose.onNodeWithText("The Long Shore · 6 found").assertIsDisplayed()
        compose.onNodeWithText("PLAY PICKS THIS").assertIsDisplayed()
        compose.onNodeWithTag("source:a/1").performClick()
        settle()
        assertFalse(checkNotNull(sheet).isOpen)
        assertEquals(listOf("source a/1", "sources closed"), actions.calls)
    }

    @Test
    fun aResolutionFiltersTheSources() {
        show(DetailSamples.movie)
        compose.onNodeWithTag("btn:sources").performClick()
        settle()
        compose.onNodeWithTag("segment:1").performClick()
        assertEquals(listOf("filter ${SourceFilter.Only(codes.afk.velvet.core.model.Resolution.Uhd)}"), actions.calls)
    }

    @Test
    fun theCloseButtonLowersTheSourcesAndSaysSo() {
        show(DetailSamples.movie)
        compose.onNodeWithTag("btn:sources").performClick()
        settle()
        compose.onNodeWithTag("sheet:close").performClick()
        settle()
        assertFalse(checkNotNull(sheet).isOpen)
        assertEquals(listOf("sources closed"), actions.calls)
    }

    @Test
    fun choosingAnotherOpensTheSourcesAtOnce() {
        show(DetailSamples.series, openSources = true)
        settle()
        assertTrue(checkNotNull(sheet).isShowing(SOURCES_SHEET))
    }

    @Test
    fun theMenuOffersWhatTheTitleAllowsAndDoesIt() {
        show(DetailSamples.series)
        compose.onNodeWithTag("btn:more").performClick()
        settle()
        compose.onNodeWithText("Start over").assertIsDisplayed()
        compose.onNodeWithText("Remove from Continue Watching").assertIsDisplayed()
        compose.onNodeWithTag("sheet:action:Mark this season watched").performClick()
        settle()
        assertFalse(checkNotNull(sheet).isOpen)
        val marked = TitleAction.MarkWatched(persistentListOf("tt9100:2:3"), season = 2)
        assertEquals(listOf("action $marked"), actions.calls)
    }

    @Test
    fun withNothingInTheMenuThereIsNoMoreButton() {
        show(DetailSamples.movie.copy(menu = persistentListOf()))
        compose.onNodeWithTag("btn:more").assertDoesNotExist()
    }

    @Test
    fun anEpisodePlaysAndASeasonIsChosen() {
        show(DetailSamples.series)
        compose.onNodeWithTag("detail:list").performScrollToKey("episodes")
        compose.onNodeWithTag("segment:1").performClick()
        compose.onNodeWithTag("detail:list").performScrollToKey("episode:tt9100:2:4")
        compose.onNodeWithTag("episode:tt9100:2:4").performClick()
        assertEquals(listOf("season 1", "episode tt9100:2:4"), actions.calls)
    }

    /** The page as the ViewModel would answer an episode's sources: the sheet's subject and list are that episode's. */
    private fun showAnsweringEpisodeSources(initial: DetailUiState.Loaded = DetailSamples.series) {
        var state by mutableStateOf<DetailUiState>(initial)
        actions.onEpisodeSourcesAsked = { videoId ->
            state = DetailSamples.episodeSources(videoId.substringAfterLast(':').toInt())
        }
        compose.setContent { DetailPhoneHost(state, actions, onSheet = { sheet = it }) }
        compose.waitForIdle()
        compose.onNodeWithTag("detail:list").performScrollToKey("episode:tt9100:2:4")
    }

    @Test
    fun anEpisodesSourcesButtonRaisesThatEpisodesSourcesAndARowStartsItsRelease() {
        showAnsweringEpisodeSources()
        compose.onNodeWithContentDescription("Sources for episode 4").performClick()
        settle()
        assertTrue(checkNotNull(sheet).isShowing(SOURCES_SHEET))
        compose.onNodeWithText("S2 · E4 · Deadline · 6 found").assertIsDisplayed()
        compose.onNodeWithText("PLAY PICKS THIS").assertIsDisplayed()
        compose.onNodeWithTag("source:a/1").performClick()
        settle()
        assertFalse(checkNotNull(sheet).isOpen)
        assertEquals(listOf("episode sources tt9100:2:4", "source a/1", "sources closed"), actions.calls)
    }

    @Test
    fun anEpisodesSourcesButtonIsDrawn36AcrossInA48TouchTargetCentredOnTheStill() {
        show(DetailSamples.series)
        compose.onNodeWithTag("detail:list").performScrollToKey("episode:tt9100:2:4")
        val target = compose.onNodeWithTag("episode:sources:tt9100:2:4").getBoundsInRoot()
        val row = compose.onNodeWithTag("episode:tt9100:2:4").getBoundsInRoot()
        assertEquals(48f, (target.right - target.left).value, 0.1f)
        assertEquals(48f, (target.bottom - target.top).value, 0.1f)
        // The still is 79 dp tall from the row's top: the target is centred on it, and ends 10 dp short of the row's
        // end.
        assertEquals(15.5f, (target.top - row.top).value, 0.25f)
        // The row ends 10 dp in; the 36 dp drawing, 6 dp inside the target, stands 16 dp from the end, as in the mock.
        assertEquals(0f, (row.right - target.right).value, 0.1f)
    }

    @Test
    fun aLongPressOnAnEpisodeRaisesItsSourcesAndATapStillPlaysIt() {
        showAnsweringEpisodeSources()
        compose.onNodeWithTag("episode:tt9100:2:4").performTouchInput { longClick() }
        settle()
        assertTrue(checkNotNull(sheet).isShowing(SOURCES_SHEET))
        compose.onNodeWithText("S2 · E4 · Deadline · 6 found").assertIsDisplayed()
        assertEquals(listOf("episode sources tt9100:2:4"), actions.calls)

        compose.onNodeWithTag("sheet:close").performClick()
        settle()
        compose.onNodeWithTag("episode:tt9100:2:5").performClick()
        assertEquals(listOf("episode sources tt9100:2:4", "sources closed", "episode tt9100:2:5"), actions.calls)
    }

    @Test
    fun theSourcesButtonOfTheHeroStaysThePlayTargetsAndNamesItsEpisode() {
        show(DetailSamples.series)
        compose.onNodeWithTag("btn:sources").performClick()
        settle()
        compose.onNodeWithText("S2 · E3 · Who Is Calling? · 6 found").assertIsDisplayed()
        assertEquals(emptyList<String>(), actions.calls)
    }

    @Test
    fun anEpisodeNotOutHasNoSourcesButtonAndTakesNoLongPress() {
        val episodes = checkNotNull(DetailSamples.series.episodes)
        val unaired = episodes.episodes.map { if (it.number == 6) it.copy(isOut = false) else it }
        show(DetailSamples.series.copy(episodes = episodes.copy(episodes = unaired.toPersistentList())))
        compose.onNodeWithTag("detail:list").performScrollToKey("episode:tt9100:2:6")
        compose.onNodeWithContentDescription("Sources for episode 6").assertDoesNotExist()
        compose.onNodeWithTag("episode:tt9100:2:6").performTouchInput { longClick() }
        assertEquals(emptyList<String>(), actions.calls)
    }

    @Test
    fun aSeasonIsChosenFromTheSeasonsPickerWhereThereAreMoreThanFit() {
        val many = persistentListOf(1, 2, 3, 4).map { SeasonUi(it, "Season $it", episodes = 8) }
        val episodes = checkNotNull(DetailSamples.series.episodes).copy(seasons = many.toPersistentList(), season = 2)
        show(DetailSamples.series.copy(episodes = episodes))
        compose.onNodeWithTag("detail:list").performScrollToKey("episodes")
        compose.onNodeWithTag("segment:1").assertDoesNotExist()
        compose.onNodeWithTag("detail:seasons").performClick()
        settle()
        compose.onNodeWithTag("sheet:choice:Season 3").performClick()
        settle()
        assertEquals(listOf("season 3"), actions.calls)
        assertFalse(checkNotNull(sheet).isOpen)
    }

    @Test
    fun anEpisodeNoAddOnHasSaysSo() {
        show(DetailSamples.series.copy(starting = Starting.NothingToPlay("tt9100:2:4")))
        compose.onNodeWithTag("detail:list").performScrollToKey("episode:tt9100:2:4")
        compose.onNodeWithText("No add-on has this yet").assertIsDisplayed()
    }

    @Test
    fun seeAllShowsOnlyWhenTheAppHasThePage() {
        show(DetailSamples.movie)
        compose.onNodeWithTag("detail:list").performScrollToKey("more")
        compose.onNodeWithText("See all").assertDoesNotExist()
    }

    @Test
    fun seeAllOpensTheGenre() {
        show(DetailSamples.movie, seeAll = true)
        compose.onNodeWithTag("detail:list").performScrollToKey("more")
        compose.onNodeWithText("See all").performClick()
        assertEquals(listOf("see all Drama"), actions.calls)
    }

    @Test
    fun aPosterOfMoreOpensItsTitleAndBackLeaves() {
        show(DetailSamples.movie)
        compose.onNodeWithTag("detail:list").performScrollToKey("more")
        compose.onNodeWithText("Harbour Lights").performClick()
        compose.onNodeWithTag("btn:back").performClick()
        assertEquals(listOf("title tt200", "back"), actions.calls)
    }

    private companion object {
        const val SETTLED_MILLIS = 1_500L

        /** The badges' row: 9 dp above it and a line of their type, 19. */
        const val BADGE_ROW_DP = 28f
    }
}
