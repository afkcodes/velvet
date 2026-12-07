package codes.afk.velvet.feature.player

import androidx.activity.OnBackPressedDispatcherOwner
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The phone's menus as the app runs them, the screen over its ViewModel and the route's Back: a button opens its panel
 * (at the right in landscape, the sheet from the foot upright), More's row shows its panel in More's place with the way
 * back to More, a choice, a tap on the film, a pull towards the edge or Back puts it away and the controls come back,
 * and Back never leaves the player while a menu is up.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w873dp-h393dp-land-440dpi")
internal class PlayerPhoneSheetRouteTest : PlayerViewModelTestBase() {
    @get:Rule val compose = createComposeRule()

    private var backOwner: OnBackPressedDispatcherOwner? = null
    private val left = mutableListOf<String>()
    private lateinit var model: PlayerViewModel

    @After
    fun leave() {
        store.clear()
    }

    private fun open() {
        choose()
        model = viewModel()
        val navigation = PlayerNavigation(onBack = { left += "back" }, onChooseAnother = { left += "another" })
        compose.setContent {
            backOwner = LocalContext.current as OnBackPressedDispatcherOwner
            VelvetTheme(FormFactor.Phone) { PlayerPhone(request, navigation, viewModel = model) }
        }
        reportTracks()
        compose.waitForIdle()
    }

    private fun tap(tag: String) {
        compose.onNodeWithTag(tag).performClick()
        compose.waitForIdle()
    }

    /** The system Back, as the gesture reaches the app: through the activity's dispatcher. */
    private fun back() {
        compose.runOnUiThread { checkNotNull(backOwner).onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    @Test
    fun backLowersTheSheetAndStaysInThePlayer() {
        open()
        tap("player:open-speed")
        compose.onNodeWithTag("sheet:choice:1×").assertIsSelected()

        back()

        compose.onNodeWithTag("sheet").assertDoesNotExist()
        compose.onNodeWithTag("player:controls").assertExists()
        assertEquals(PlayerPanel.None, model.state.value.panel)
        assertEquals(emptyList<String>(), left)
    }

    @Test
    fun moresRowShowsItsSheetInMoresPlaceAndAChoiceLowersIt() {
        open()
        tap("player:open-menu")
        tap("sheet:action:Sleep timer")

        assertEquals(PlayerPanel.Sleep, model.state.value.panel)
        compose.onNodeWithTag("sheet:choice:End of episode").assertIsDisplayed()

        // The sheet takes no touch for a moment after what it shows changes: a finger waits that long.
        compose.mainClock.advanceTimeBy(SETTLE_MS)
        tap("sheet:choice:30 min")

        assertEquals(SleepChoice.Minutes30, model.state.value.tuning.sleep)
        assertEquals(PlayerPanel.None, model.state.value.panel)
        compose.onNodeWithTag("sheet").assertDoesNotExist()
    }

    @Test
    fun theSleepTimerOpenedFromMoreGoesBackToMoreByItsArrowAndByBackAndThenBackPutsMoreAway() {
        open()
        tap("player:open-menu")
        tap("sheet:action:Sleep timer")
        compose.mainClock.advanceTimeBy(SETTLE_MS)

        tap("sheet:back")
        assertEquals(PlayerPanel.Menu, model.state.value.panel)
        compose.onNodeWithTag("sheet:action:Sleep timer").assertIsDisplayed()
        compose.onNodeWithTag("sheet:back").assertDoesNotExist()

        compose.mainClock.advanceTimeBy(SETTLE_MS)
        tap("sheet:action:Sleep timer")
        back()
        assertEquals(PlayerPanel.Menu, model.state.value.panel)
        compose.onNodeWithTag("sheet").assertIsDisplayed()

        back()
        assertEquals(PlayerPanel.None, model.state.value.panel)
        compose.onNodeWithTag("sheet").assertDoesNotExist()
        assertEquals(emptyList<String>(), left)
    }

    @Test
    fun aTapOnTheFilmBesideThePanelPutsItAwayAndTheControlsComeBack() {
        open()
        tap("player:open-speed")
        compose.onNodeWithTag("player:controls").assertDoesNotExist()

        compose.onNodeWithTag("sheet:scrim").performTouchInput { click(Offset(width * .2f, height * .5f)) }
        compose.waitForIdle()

        assertEquals(PlayerPanel.None, model.state.value.panel)
        compose.onNodeWithTag("sheet").assertDoesNotExist()
        compose.onNodeWithTag("player:controls").assertExists()
    }

    @Test
    fun aPullTowardsTheEdgePutsThePanelAway() {
        open()
        tap("player:open-speed")
        compose.mainClock.advanceTimeBy(SETTLE_MS)

        compose.onNodeWithTag("sheet").performTouchInput { swipeRight(startX = left + 10f, endX = right) }
        compose.waitForIdle()

        assertEquals(PlayerPanel.None, model.state.value.panel)
        compose.onNodeWithTag("sheet").assertDoesNotExist()
    }

    @Test
    fun fromTheMomentAPanelOpensTheControlsAreOutOfTheAccessibilityTreeAndTheyComeBackAsItGoes() {
        open()
        compose.onNodeWithTag("player:play-pause", useUnmergedTree = true).assertExists()

        // Frame by frame, before the controls have faded: a screen reader (the merged tree) already finds only the
        // panel.
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("player:open-speed").performClick()
        repeat(FRAMES_INTO_THE_FADE) { compose.mainClock.advanceTimeByFrame() }
        compose.onAllNodesWithTag("player:play-pause").assertCountEquals(0)
        compose.onAllNodesWithTag("player:open-speed").assertCountEquals(0)
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.onNodeWithTag("sheet:choice:1×", useUnmergedTree = true).assertExists()

        back()
        compose.onNodeWithTag("player:play-pause", useUnmergedTree = true).assertExists()
    }

    @Test
    @Config(qualifiers = "w393dp-h873dp-port-440dpi")
    fun uprightTheMenuIsTheSheetFromTheFootTheWholeWidthAndTheControlsAreAway() {
        open()
        tap("player:open-menu")

        val screen = compose.onRoot().getBoundsInRoot()
        val sheet = compose.onNodeWithTag("sheet").getBoundsInRoot()
        // Hanji's sheet floats 8 dp in from the window's sides and foot (ADR 0020).
        assertEquals(screen.left.value + SHEET_INSET, sheet.left.value, 0.5f)
        assertEquals(screen.right.value - SHEET_INSET, sheet.right.value, 0.5f)
        assertEquals(screen.bottom.value - SHEET_INSET, sheet.bottom.value, 0.5f)
        compose.onAllNodesWithTag("player:play-pause").assertCountEquals(0)

        back()
        compose.onNodeWithTag("sheet").assertDoesNotExist()
        compose.onNodeWithTag("player:play-pause", useUnmergedTree = true).assertExists()
    }

    @Test
    fun aTrackChosenClosesItsPanelAndTheSheetGoesWithIt() {
        open()
        tap("player:open-audio")

        tap("sheet:choice:French · AC-3 5.1")

        assertEquals("selectAudioTrack(1, 1)", controller.commands.last())
        assertEquals(PlayerPanel.None, model.state.value.panel)
        compose.onNodeWithTag("sheet").assertDoesNotExist()
    }

    private companion object {
        /** Longer than the sheet's wait before it takes touches again. */
        const val SETTLE_MS = 400L

        /** How far Hanji's sheet floats in from the window's edges. */
        const val SHEET_INSET = 8f

        /** A few frames: the state has reached the screen, and the controls are still fading. */
        const val FRAMES_INTO_THE_FADE = 4
    }
}
