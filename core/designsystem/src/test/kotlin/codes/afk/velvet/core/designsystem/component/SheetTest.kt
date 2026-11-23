package codes.afk.velvet.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.frost.backdropSource
import codes.afk.velvet.core.designsystem.frost.rememberBackdrop
import codes.afk.velvet.core.designsystem.icon.RemixIcon
import codes.afk.velvet.core.designsystem.preview.PreviewSurface
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.PhoneScreenshotTest
import codes.afk.velvet.core.testing.allowWindowBlurs
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * The one sheet: up over the dim, its actions in one group under its head; gone with a pull past 110 dp, a tap on the
 * dim or an action, and back in place after a short slow pull.
 */
@Config(qualifiers = "w393dp-h873dp-440dpi")
class SheetTest : PhoneScreenshotTest() {
    private val sheet = SheetState()
    private var chosen = ""
    private var dismissed = 0

    private val actions =
        SheetContent(
            head = {
                SheetHead(
                    "Severance",
                    line = "S2, E3 · Who Is Alive? · 31 min left",
                    art = ColorPainter(Color(0xFF3A4A56)),
                    wide = true,
                    progress = .37f,
                )
            },
            actions =
                persistentListOf(
                    SheetAction(RemixIcon.Play, "Resume S2, E3", { chosen = "resume" }, primary = true),
                    SheetAction(RemixIcon.Info, "Go to Severance", { chosen = "title" }),
                    SheetAction(RemixIcon.Check, "In My List", { chosen = "list" }, value = "Remove"),
                    SheetAction(RemixIcon.Close, "Remove from Continue Watching", { chosen = "continue" }),
                ),
            onDismissed = { dismissed++ },
        )

    @Composable
    private fun Page() {
        val pages = rememberBackdrop()
        PreviewSurface(FormFactor.Phone) {
            Box(Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxSize().backdropSource(pages).padding(24.dp)) {
                    Box(Modifier.fillMaxWidth().height(320.dp).background(Color(0xFF8A5A2B)))
                    BasicText(
                        "The page under the sheet",
                        Modifier.padding(top = 16.dp),
                        style = VelvetTheme.typography.body,
                    )
                    Box(Modifier.fillMaxWidth().height(260.dp).padding(top = 16.dp).background(Color(0xFF2B4F8A)))
                }
                SheetHost(sheet, pages)
            }
        }
    }

    private fun open(content: SheetContent = actions) {
        allowWindowBlurs()
        compose.setContent { Page() }
        compose.runOnIdle { sheet.show(content) }
        compose.waitForIdle()
    }

    @Test
    fun anActionSheet() {
        open()
        compose.onNodeWithTag("sheet").assertIsDisplayed()
        capture("phone-sheet-actions")
    }

    @Test
    fun `a pull down past 110 dp lowers it, and says so once`() {
        open()
        compose.onNodeWithTag("sheet").performTouchInput { swipeDown(startY = top + 10f, endY = top + 600f) }
        compose.waitForIdle()

        assertFalse(sheet.isOpen)
        compose.onNodeWithTag("sheet").assertDoesNotExist()
        assertEquals(1, dismissed)
    }

    @Test
    fun `a short slow pull brings it back`() {
        open()
        val rest = compose.onNodeWithTag("sheet").getBoundsInRoot().top
        compose.onNodeWithTag("sheet").performTouchInput {
            swipeDown(startY = top + 10f, endY = top + 10f + 60.dp.toPx(), durationMillis = 1_500)
        }
        compose.waitForIdle()

        assertTrue(sheet.isOpen)
        assertEquals(rest, compose.onNodeWithTag("sheet").getBoundsInRoot().top)
    }

    @Test
    fun `a tap on the dim lowers it`() {
        open()
        compose.onNodeWithTag("sheet:scrim").performTouchInput {
            down(topCenter.copy(y = 40f))
            up()
        }
        compose.waitForIdle()

        assertFalse(sheet.isOpen)
    }

    @Test
    fun `an action runs and lowers the sheet`() {
        open()
        compose.onNodeWithTag("sheet:action:In My List").performClick()
        compose.waitForIdle()

        assertEquals("list", chosen)
        assertFalse(sheet.isOpen)
        assertEquals(1, dismissed)
    }

    @Test
    fun `a sheet goes past 110 dp or a flick faster than half a dp a millisecond`() {
        assertFalse(sheetGoes(100.dp, .3f))
        assertTrue(sheetGoes(111.dp, 0f))
        assertTrue(sheetGoes(20.dp, .6f))
    }
}
