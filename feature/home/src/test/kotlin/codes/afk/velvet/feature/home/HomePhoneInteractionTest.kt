package codes.afk.velvet.feature.home

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.PhoneScreenshotTest
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.feature.home.preview.HomeSamples
import codes.afk.velvet.feature.home.ui.phone.HomePhoneScreen
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** Home on the phone, by touch: what a tap does, and that every target is big enough for a thumb. */
class HomePhoneInteractionTest : PhoneScreenshotTest() {
    private val actions = RecordingActions()

    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    private fun show(state: HomeUiState) {
        compose.setContent { VelvetTheme(FormFactor.Phone) { HomePhoneScreen(state, actions) } }
        compose.waitForIdle()
    }

    /** What the viewer did, without the pages the pager reported as shown. */
    private val taps: List<String>
        get() = actions.calls.filterNot { it.startsWith("heroShown:") }

    @Test
    fun playResumesTheEpisodeTheHeroIsAbout() {
        show(HomeSamples.full)
        compose.onNodeWithTag("home:play").performClick()
        assertEquals(listOf("resume:series:tt300:6:4"), taps)
    }

    @Test
    fun playPlaysATitleTheArtOpensItAndPlusAddsItToTheWatchlist() {
        show(HomeSamples.fullWithTitleHero)
        compose.onNodeWithTag("home:play").performClick()
        compose.onNodeWithTag("home:hero:tt100").performClick()
        compose.onNodeWithTag("home:details").performClick()
        compose.onNodeWithTag("home:watchlist").performClick()
        assertEquals(
            listOf("play:movie:tt100", "open:movie:tt100", "open:movie:tt100", "watchlist:movie:tt100"),
            taps,
        )
    }

    @Test
    fun aTappedCardOpensItsTitleAndAContinueCardResumes() {
        show(HomeSamples.full)
        compose.onNodeWithTag("home:list").performScrollToIndex(2)
        compose.onNode(hasContentDescription("Harbour Lights") and hasClickAction()).assertIsDisplayed().performClick()
        compose.onNode(hasContentDescription("The Night Desk, S2, E3 · 31 min left")).performClick()
        assertEquals(listOf("open:movie:tt100", "resume:series:tt301:2:3"), taps)
    }

    @Test
    fun swipingTheHeroShowsTheNextTitleAndSeeAllOpensARow() {
        show(HomeSamples.full)
        compose.onNodeWithTag("home:hero:tt300").assertExists()
        compose.onNodeWithTag("home:hero").performTouchInput { swipeLeft() }
        compose.waitForIdle()
        compose.onNodeWithTag("home:hero:tt100").assertExists()
        compose.onNodeWithTag("home:list").performScrollToNode(hasText("See all"))
        compose.onNodeWithText("See all").performClick()
        assertEquals(listOf("seeAll:cinemeta/movie/top"), taps)
    }

    @Test
    fun thePageThePagerRestsOnIsReportedOnceItSettles() {
        show(HomeSamples.phone)
        assertEquals(listOf("heroShown:movie:tt100"), actions.calls)
        compose.onNodeWithTag("home:hero").performTouchInput { swipeLeft() }
        compose.waitForIdle()
        assertEquals(listOf("heroShown:movie:tt100", "heroShown:series:tt200"), actions.calls)
    }

    @Test
    fun theTopRowOpensSettings() {
        show(HomeSamples.phone)
        compose.onNodeWithTag("home:settings").assertHeightIsAtLeast(MIN_TARGET).performClick()
        assertEquals(listOf("settings"), taps)
    }

    @Test
    fun theHeroButtonsAreAtLeast48DpTall() {
        show(HomeSamples.fullWithTitleHero)
        compose.onNodeWithTag("home:play").assertHeightIsAtLeast(MIN_TARGET)
        compose.onNodeWithTag("home:details").assertHeightIsAtLeast(MIN_TARGET).assertWidthIsAtLeast(MIN_TARGET)
        compose.onNodeWithTag("home:watchlist").assertHeightIsAtLeast(MIN_TARGET).assertWidthIsAtLeast(MIN_TARGET)
    }

    @Test
    fun withNoAddOnsThereIsAWayToAddOne() {
        show(HomeSamples.noAddons)
        compose.onNodeWithTag("home:add").assertHeightIsAtLeast(MIN_TARGET).performClick()
        assertEquals(listOf("addAddon"), taps)
    }

    private companion object {
        val MIN_TARGET = 48.dp
    }
}
