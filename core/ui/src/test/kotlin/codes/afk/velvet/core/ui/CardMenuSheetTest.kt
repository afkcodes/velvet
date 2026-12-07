package codes.afk.velvet.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.component.LocalSheet
import codes.afk.velvet.core.designsystem.component.SheetHost
import codes.afk.velvet.core.designsystem.component.SheetState
import codes.afk.velvet.core.designsystem.component.rememberSheetState
import codes.afk.velvet.core.designsystem.frost.backdropSource
import codes.afk.velvet.core.designsystem.frost.rememberBackdrop
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.model.CardMenu
import codes.afk.velvet.core.testing.PocoScreenshotTest
import codes.afk.velvet.core.testing.installFakeArtwork
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * The long-press menu as the sheet, on the POCO: raised while the menu is open, its head and rows as `m-sheet.html`
 * draws them; a row chosen is the action and nothing more, any other way down is a dismissal, and a menu that closes
 * takes the sheet down.
 */
class CardMenuSheetTest : PocoScreenshotTest() {
    private var menu: CardMenu? by mutableStateOf(null)
    private val calls = mutableListOf<String>()
    private lateinit var sheet: SheetState

    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    private fun open(shown: CardMenu) {
        menu = shown
        showOnPoco {
            VelvetTheme(FormFactor.Phone) {
                sheet = rememberSheetState()
                val pages = rememberBackdrop()
                CompositionLocalProvider(LocalSheet provides sheet) {
                    Box(Modifier.fillMaxSize().background(VelvetColors.page)) {
                        Page(Modifier.backdropSource(pages))
                        CardMenuSheet(
                            menu,
                            onAction = { calls += "action:${it::class.simpleName}" },
                            onDismiss = {
                                calls += "dismiss"
                                menu = null
                            },
                        )
                        SheetHost(sheet, pages)
                    }
                }
            }
        }
    }

    @Test
    fun anEpisodeUnderWay() {
        open(CardMenuSamples.episodeUnderWay)
        compose.onNodeWithTag("sheet").assertExists()
        captureWindow("phone-card-menu")
    }

    @Test
    fun aFilmNotBegun() {
        open(CardMenuSamples.filmNotBegun)
        captureWindow("phone-card-menu-poster")
    }

    @Test
    fun `choosing a row is that action alone, and the sheet goes`() {
        open(CardMenuSamples.episodeUnderWay)

        compose.onNodeWithTag("sheet:action:Play the next episode").performClick()
        compose.waitForIdle()

        assertEquals(listOf("action:PlayNext"), calls)
        assertFalse(sheet.isOpen)
    }

    @Test
    fun `a tap on the dim dismisses the menu`() {
        open(CardMenuSamples.filmNotBegun)

        compose.onNodeWithTag("sheet:scrim").performTouchInput {
            down(topCenter.copy(y = 40f))
            up()
        }
        compose.waitForIdle()

        assertEquals(listOf("dismiss"), calls)
        assertFalse(sheet.isOpen)
    }

    @Test
    fun `a menu that closes takes the sheet down, and one that opens raises it`() {
        open(CardMenuSamples.filmNotBegun)
        assertTrue(sheet.isShowing(CARD_MENU_SHEET))

        menu = null
        compose.waitForIdle()
        assertFalse(sheet.isOpen)

        menu = CardMenuSamples.episodeUnderWay
        compose.waitForIdle()
        assertTrue(sheet.isShowing(CARD_MENU_SHEET))
        compose.onNodeWithTag("sheet:action:Resume S2 · E3").assertExists()
        assertTrue(calls.isEmpty())
    }

    @Test
    fun `the head names the title and says where the viewer stopped`() {
        open(CardMenuSamples.episodeUnderWay)

        compose.onNodeWithText("Severance").assertExists()
        compose.onNodeWithText("S2 · E3 · Who Is Alive? · 31 min left").assertExists()
    }
}

/** Something to stand under the sheet: blocks of colour where a page's art and rows would be. */
@androidx.compose.runtime.Composable
private fun Page(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(16.dp)) {
        Box(Modifier.fillMaxWidth().height(420.dp).background(Color(0xFF8A5A2B)))
        Box(Modifier.fillMaxWidth().padding(top = 16.dp).height(200.dp).background(Color(0xFF2B4F8A)))
    }
}
