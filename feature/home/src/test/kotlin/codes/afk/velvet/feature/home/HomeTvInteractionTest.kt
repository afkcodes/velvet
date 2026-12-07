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
                    persistentListOf(
                        TopDestination.Search,
                        TopDestination.Home,
                        TopDestination.Movies,
                        TopDestination.Series,
                        TopDestination.Library,
                        TopDestination.Settings,
                    ),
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
    fun focusStartsOnPlay() {
        show()
        compose.onNodeWithTag("home:play").assertIsFocused()
    }

    @Test
    fun focusStartsOnPlayWhenThereIsNothingToContinueToo() {
        show(HomeSamples.fullWithTitleHero)
        compose.onNodeWithTag("home:play").assertIsFocused()
    }

    @Test
    fun focusStartsWhereItWasWhenTheScreenComesBack() {
        show(restoreKey = "cinemeta/movie/top/tt102")
        card("Northern Static").assertIsFocused()
    }

    @Test
    fun downFromPlayReachesTheFirstCardAndTheHeroIsAboutIt() {
        show()
        press(Key.DirectionDown)
        card(firstCard).assertIsFocused()
        assertTrue("the hero is told about it", "continueFocused:tt300:6:4" in actions.calls)
    }

    @Test
    fun theHeroFollowsFocusAlongARow() {
        show()
        press(Key.DirectionDown)
        press(Key.DirectionRight)
        card(secondCard).assertIsFocused()
        assertEquals("continueFocused:tt301:2:3", actions.calls.last { it.startsWith("continueFocused") })
    }

    @Test
    fun aRowRemembersItsCardWhenFocusLeavesAndReturns() {
        show()
        press(Key.DirectionDown)
        press(Key.DirectionRight)
        press(Key.DirectionRight)
        card(thirdCard).assertIsFocused()
        press(Key.DirectionUp)
        compose.onNodeWithTag("home:play").assertIsFocused()
        press(Key.DirectionDown)
        card(thirdCard).assertIsFocused()
    }

    @Test
    fun upFromPlayReachesTheCurrentPageAndDownReturnsToPlay() {
        show()
        press(Key.DirectionUp)
        compose.onNodeWithTag("nav:Home").assertIsFocused()
        press(Key.DirectionRight)
        compose.onNodeWithTag("nav:Movies").assertIsFocused()
        press(Key.DirectionDown)
        compose.onNodeWithTag("home:play").assertIsFocused()
    }

    @Test
    fun withNoCatalogsFocusStartsOnAddCinemetaAndReachesSettingsWithoutTraps() {
        show(HomeSamples.noCatalogs)
        compose.onNodeWithTag("home:add-cinemeta").assertIsFocused()
        press(Key.DirectionUp)
        compose.onNodeWithTag("nav:Home").assertIsFocused()
        // Along the top bar to Settings, its last entry; Right at the end stays put.
        repeat(8) { press(Key.DirectionRight) }
        compose.onNodeWithTag("nav:Settings").assertIsFocused()
        press(Key.DirectionCenter)
        assertEquals(listOf(TopDestination.Settings), selected)
        // And back down to the offer: focus is never lost.
        press(Key.DirectionDown)
        compose.onNodeWithTag("home:add-cinemeta").assertIsFocused()
        press(Key.DirectionCenter)
        assertEquals("addCinemeta", actions.calls.last())
    }

    @Test
    fun theBarTheHeroAndTheRowsAreFreeOfTraps() {
        show()
        press(Key.DirectionRight)
        compose.onNodeWithTag("home:details").assertIsFocused()
        press(Key.DirectionLeft)
        compose.onNodeWithTag("home:play").assertIsFocused()
        press(Key.DirectionUp)
        compose.onNodeWithTag("nav:Home").assertIsFocused()
        repeat(4) { press(Key.DirectionRight) }
        compose.onNodeWithTag("nav:Search").assertIsFocused()
        press(Key.DirectionDown)
        compose.onNodeWithTag("home:play").assertIsFocused()
        press(Key.DirectionDown)
        press(Key.DirectionDown)
        card(firstPoster).assertIsFocused()
        // At the end of a row Right stays put: focus is never lost.
        repeat(10) { press(Key.DirectionRight) }
        card("Velvet Hour").assertIsFocused()
        press(Key.DirectionDown)
        card("Slow Current, S6 · E4 · 3 min left").assertIsNotFocused()
    }

    @Test
    fun okOnPlayResumesAndOkOnACardResumesWhileHoldingOkOpensTheTitle() {
        show()
        press(Key.DirectionCenter)
        assertEquals("resume:series:tt300:6:4", actions.calls.last())
        press(Key.DirectionDown)
        press(Key.DirectionCenter)
        assertEquals("resume:series:tt300:6:4", actions.calls.last())
        compose.onRoot().performKeyInput {
            keyDown(Key.DirectionCenter)
            advanceEventTime(LONG_PRESS_MILLIS)
            keyUp(Key.DirectionCenter)
        }
        compose.waitForIdle()
        assertEquals("open:series:tt300", actions.calls.last { it.startsWith("open") })
    }

    @Test
    fun theResumeHeroSaysWhatItResumesAndHowMuchIsLeft() {
        show()
        compose.onNodeWithText("Resume S6 · E4").assertExists()
        compose.onNodeWithText("3 min left").assertExists()
    }

    @Test
    fun choosingAPageOfTheTopBarIsReported() {
        show()
        press(Key.DirectionUp)
        press(Key.DirectionRight)
        press(Key.DirectionCenter)
        assertEquals(listOf(TopDestination.Movies), selected)
    }

    @Test
    fun theLastTitleOfARowAsksForMore() {
        show(HomeSamples.fullWithTitleHero)
        press(Key.DirectionDown)
        repeat(7) { press(Key.DirectionRight) }
        assertTrue(actions.calls.contains("loadMore:cinemeta/movie/top"))
    }

    @Test
    fun backFromALowerRowReturnsToTheFirstRow() {
        show()
        press(Key.DirectionDown)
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
