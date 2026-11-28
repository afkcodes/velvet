package codes.afk.velvet.feature.player

import androidx.activity.OnBackPressedDispatcherOwner
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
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
 * The phone's menus on the player's sheet as the app runs them, the screen over its ViewModel and the route's Back: a
 * button raises its sheet, More's row shows its sheet in More's place, a choice lowers it, a track chosen closes its
 * panel and so lowers it, and Back lowers the sheet and stays in the player.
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
    }
}
