package codes.afk.velvet.feature.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import codes.afk.velvet.core.designsystem.component.LocalSheet
import codes.afk.velvet.core.designsystem.component.SheetHost
import codes.afk.velvet.core.designsystem.component.SheetState
import codes.afk.velvet.core.designsystem.component.rememberSheetState
import codes.afk.velvet.core.designsystem.frost.backdropSource
import codes.afk.velvet.core.designsystem.frost.rememberBackdrop
import codes.afk.velvet.core.designsystem.theme.Accent
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.Paper
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.PocoScreenshotTest
import codes.afk.velvet.feature.settings.addons.AddonsActions
import codes.afk.velvet.feature.settings.addons.AddonsUiState
import codes.afk.velvet.feature.settings.addons.ui.phone.AddonsPhoneScreen
import codes.afk.velvet.feature.settings.ui.phone.CHOICE_SHEET
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * Settings › Add-ons on the phone, pushed over Settings from its Add-ons row: every add-on as Settings listed it, Add
 * an add-on, the empty state, and touch, at the POCO's size under the app's one sheet.
 */
class AddonsPhoneTest : PocoScreenshotTest() {
    private val calls = mutableListOf<String>()
    private val actions =
        object : AddonsActions {
            override fun onOpenAddon(key: String) {
                calls += "addon:$key"
            }

            override fun onAddAddon() {
                calls += "add"
            }

            override fun onRemoveAddon(key: String) {
                calls += "remove:$key"
            }

            override fun onMoveAddon(key: String, up: Boolean) {
                calls += "move:$key:${if (up) "up" else "down"}"
            }

            override fun onProblemShown() {
                calls += "problemShown"
            }
        }
    private lateinit var sheet: SheetState

    private fun show(
        state: AddonsUiState,
        name: String? = null,
        paper: Paper = Paper.Ink,
        accent: Accent = Accent.Scarlet,
    ) {
        showOnPoco {
            VelvetTheme(FormFactor.Phone, paper, accent) {
                sheet = rememberSheetState()
                val pages = rememberBackdrop()
                CompositionLocalProvider(LocalSheet provides sheet) {
                    Box(Modifier.fillMaxSize()) {
                        AddonsPhoneScreen(state, actions, { calls += "back" }, Modifier.backdropSource(pages))
                        SheetHost(sheet, pages)
                    }
                }
            }
        }
        if (name != null) captureWindow(name)
    }

    @Test fun inkScarlet() = show(Listed, "phone-addons")

    @Test fun onCharcoal() = show(Listed, "phone-addons-charcoal-moss", Paper.Charcoal, Accent.Moss)

    @Test fun inTrouble() = show(Trouble, "phone-addons-trouble")

    @Test fun none() = show(AddonsUiState(persistentListOf()), "phone-addons-empty")

    @Test fun couldNotChange() = show(Listed.copy(couldNotChange = true), "phone-addons-could-not-change")

    @Test @Config(fontScale = 2f) fun largeType() = show(Trouble, "phone-addons-font-200")

    @Test
    @Config(fontScale = 2f)
    fun noneInLargeType() = show(AddonsUiState(persistentListOf()), "phone-addons-empty-font-200")

    /** Holding an add-on raises its order and removal as the app's one sheet. */
    @Test
    fun heldMenu() {
        show(Listed)
        compose.onNodeWithTag("settings:addon/k2").performTouchInput { longClick() }
        compose.waitForIdle()
        assertTrue(sheet.isShowing(CHOICE_SHEET))
        captureWindow("phone-addons-menu")
    }

    @Test
    fun `every add-on is listed with what it offers and its status, then Add an add-on`() {
        show(Trouble)

        compose.onNodeWithText("Cinemeta").assertIsDisplayed()
        compose.onNodeWithText("Streams · your home server").assertIsDisplayed()
        compose.onNodeWithText("Catalogs and details · Streams").assertIsDisplayed()
        compose.onNodeWithTag("settings:addon/k3").assertIsDisplayed()
        compose.onNodeWithText("Needs setup").assertIsDisplayed()
        compose.onNodeWithTag("settings:add").assertIsDisplayed()
    }

    @Test
    fun `an add-on's row opens its page`() {
        show(Listed)

        compose.onNodeWithTag("settings:addon/k2").performClick()

        assertEquals(listOf("addon:k2"), calls)
        compose.onNodeWithTag("settings:dialog").assertDoesNotExist()
    }

    @Test
    fun `an add-on can be moved or removed by holding it, and a new one is added`() {
        show(Listed)

        compose.onNodeWithTag("settings:addon/k2").performTouchInput { longClick() }
        compose.onNodeWithTag("sheet:action:Move up").performClick()
        compose.onNodeWithTag("settings:addon/k1").performTouchInput { longClick() }
        compose.onNodeWithTag("sheet:action:Remove").performClick()
        compose.onNodeWithTag("settings:add").performClick()

        assertEquals(listOf("move:k2:up", "remove:k1", "add"), calls)
    }

    @Test
    fun `the ends of the list cannot move further`() {
        show(Listed)

        compose.onNodeWithTag("settings:addon/k1").performTouchInput { longClick() }

        compose.onNodeWithTag("sheet:action:Move up").assertDoesNotExist()
        compose.onNodeWithTag("sheet:action:Move down").assertIsDisplayed()
    }

    @Test
    fun `with none, the empty state's one way on adds an add-on`() {
        show(AddonsUiState(persistentListOf()))

        compose.onNodeWithTag("addons:empty").assertIsDisplayed()
        compose.onNodeWithText("No add-ons yet").assertIsDisplayed()
        compose.onNodeWithTag("addons:add").performClick()

        assertEquals(listOf("add"), calls)
    }

    @Test
    fun `until the list is read it is neither listed nor said to be empty`() {
        show(AddonsUiState())

        compose.onNodeWithText("Add-ons").assertIsDisplayed()
        compose.onNodeWithTag("addons:empty").assertDoesNotExist()
        compose.onNodeWithTag("settings:add").assertDoesNotExist()
    }

    @Test
    fun `Back leaves the page`() {
        show(Listed)

        compose.onNodeWithContentDescription("Back").performClick()

        assertEquals(listOf("back"), calls)
    }

    @Test
    fun `a change that failed is told once and then cleared`() {
        show(Listed.copy(couldNotChange = true))
        compose.onNodeWithTag("addons:problem").assertIsDisplayed()
        compose.mainClock.advanceTimeBy(4_500)
        compose.waitForIdle()

        assertEquals(listOf("problemShown"), calls)
    }

    private companion object {
        val Listed = AddonsUiState(SettingsSamples.default.addons)
        val Trouble = AddonsUiState(SettingsSamples.trouble.addons)
    }
}
