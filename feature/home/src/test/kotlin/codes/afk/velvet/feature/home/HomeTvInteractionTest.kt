package codes.afk.velvet.feature.home

import androidx.activity.OnBackPressedDispatcherOwner
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.core.ui.TopDestination
import codes.afk.velvet.feature.home.preview.HomeSamples
import codes.afk.velvet.feature.home.ui.tv.HomeTvScreen
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Home on TV driven with the remote: key events only, never touch. */
@OptIn(ExperimentalTestApi::class)
class HomeTvInteractionTest : TvScreenshotTest() {
    private val actions = RecordingActions()
    private val selected = mutableListOf<TopDestination>()

    private val firstCard = "Slow Current, S6 · E4 · 3 min left"
    private val secondCard = "The Night Desk, S2 · E3 · 31 min left"
    private val thirdCard = "Salt & Ember, S1 · E1 · 38 min left"
    private val firstPoster = "Harbour Lights"

    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    private var backOwner: OnBackPressedDispatcherOwner? = null

    private fun show(state: HomeUiState = HomeSamples.full, restoreKey: String? = null) {
        compose.setContent {
            backOwner = LocalContext.current as OnBackPressedDispatcherOwner
            VelvetTheme(FormFactor.Tv) {
                HomeTvScreen(
                    state,
                    persistentListOf(TopDestination.Home, TopDestination.Movies, TopDestination.Series),
                    actions,
                    { selected += it },
                    restoreKey,
                )
            }
        }
        compose.waitForIdle()
    }

    /** The focusable card with this description (the hero's logo may carry the same title as a picture). */
    private fun card(description: String) = compose.onNode(hasContentDescription(description) and hasClickAction())

    /** The system Back, as the remote's Back button reaches the app: through the activity's dispatcher. */
    private fun back() {
        compose.runOnUiThread { checkNotNull(backOwner).onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    private fun press(key: Key) {
        compose.onRoot().performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }

    @Test
    fun focusStartsOnTheFirstContinueWatchingCard() {
        show()
        card(firstCard).assertIsFocused()
        assertTrue("the hero is told about it", "continueFocused:tt300:6:4" in actions.calls)
    }

    @Test
    fun focusStartsOnTheFirstRowWhenThereIsNothingToContinue() {
        show(HomeSamples.fullWithTitleHero)
        card(firstPoster).assertIsFocused()
    }

    @Test
    fun focusStartsWhereItWasWhenTheScreenComesBack() {
        show(restoreKey = "cinemeta/movie/top/tt102")
        card("Northern Static").assertIsFocused()
    }

    @Test
    fun theHeroFollowsFocusAlongARow() {
        show()
        press(Key.DirectionRight)
        card(secondCard).assertIsFocused()
        assertEquals("continueFocused:tt301:2:3", actions.calls.last { it.startsWith("continueFocused") })
    }

    @Test
    fun aRowRemembersItsCardWhenFocusLeavesAndReturns() {
        show()
        press(Key.DirectionRight)
        press(Key.DirectionRight)
        press(Key.DirectionDown)
        card(thirdCard).assertIsNotFocused()
        press(Key.DirectionUp)
        card(thirdCard).assertIsFocused()
    }

    @Test
    fun upFromTheFirstRowReachesTheCurrentPageAndDownReturnsToTheSameCard() {
        show()
        press(Key.DirectionRight)
        card(secondCard).assertIsFocused()
        press(Key.DirectionUp)
        compose.onNodeWithTag("nav:Home").assertIsFocused()
        press(Key.DirectionRight)
        compose.onNodeWithTag("nav:Movies").assertIsFocused()
        press(Key.DirectionDown)
        card(secondCard).assertIsFocused()
    }

    @Test
    fun theNavigationAndTheRowsAreFreeOfTraps() {
        show()
        press(Key.DirectionLeft)
        card(firstCard).assertIsFocused()
        press(Key.DirectionUp)
        press(Key.DirectionLeft)
        compose.onNodeWithTag("nav:Home").assertIsFocused()
        press(Key.DirectionRight)
        press(Key.DirectionRight)
        press(Key.DirectionRight)
        compose.onNodeWithTag("nav:Series").assertIsFocused()
        press(Key.DirectionDown)
        press(Key.DirectionDown)
        card(firstPoster).assertIsFocused()
        // At the end of a row Right stays put: focus is never lost.
        repeat(10) { press(Key.DirectionRight) }
        card("Velvet Hour").assertIsFocused()
        press(Key.DirectionDown)
        card("Slow Current").assertIsNotFocused()
    }

    @Test
    fun okOpensAndHoldingOkDoesTheSecondAction() {
        show()
        press(Key.DirectionCenter)
        assertEquals("resume:series:tt300:6:4", actions.calls.last { it.startsWith("resume") })
        compose.onRoot().performKeyInput {
            keyDown(Key.DirectionCenter)
            advanceEventTime(LONG_PRESS_MILLIS)
            keyUp(Key.DirectionCenter)
        }
        compose.waitForIdle()
        assertEquals("open:series:tt300", actions.calls.last { it.startsWith("open") })
    }

    @Test
    fun theHeroSaysWhatOkAndHoldOkDo() {
        show()
        compose.onNodeWithText("Resume").assertExists()
        compose.onNodeWithText("Hold OK").assertExists()
        compose.onNodeWithText("Episodes and info").assertExists()
    }

    @Test
    fun choosingAPageOfTheNavigationIsReported() {
        show()
        press(Key.DirectionUp)
        press(Key.DirectionRight)
        press(Key.DirectionCenter)
        assertEquals(listOf(TopDestination.Movies), selected)
    }

    @Test
    fun theLastTitleOfARowAsksForMore() {
        show(HomeSamples.fullWithTitleHero)
        repeat(7) { press(Key.DirectionRight) }
        assertTrue(actions.calls.contains("loadMore:cinemeta/movie/top"))
    }

    @Test
    fun backFromALowerRowReturnsToTheFirstRow() {
        show()
        press(Key.DirectionDown)
        card(firstCard).assertIsNotFocused()
        back()
        card(firstCard).assertIsFocused()
    }

    @Test
    fun backOnAnotherTabReturnsToHome() {
        show(HomeSamples.full.copy(tab = HomeTab.Series))
        back()
        assertEquals(listOf(TopDestination.Home), selected)
    }

    private companion object {
        const val LONG_PRESS_MILLIS = 700L
    }
}
