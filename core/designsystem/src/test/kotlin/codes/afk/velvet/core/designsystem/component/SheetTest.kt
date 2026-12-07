package codes.afk.velvet.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.frost.backdropSource
import codes.afk.velvet.core.designsystem.frost.rememberBackdrop
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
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
                    SheetAction(VelvetGlyph.Play, "Resume S2, E3", { chosen = "resume" }, primary = true),
                    SheetAction(VelvetGlyph.Info, "Go to Severance", { chosen = "title" }),
                    SheetAction(VelvetGlyph.Check, "In My List", { chosen = "list" }, value = "Remove"),
                    SheetAction(VelvetGlyph.Close, "Remove from Continue Watching", { chosen = "continue" }),
                ),
            onDismissed = { dismissed++ },
        )

    /** `m-quality.html`: a setting's name and what it does, then its choices. */
    private val choices =
        SheetContent(
            head = {
                SheetTitle(
                    "Preferred quality",
                    line =
                        "Play picks the best release up to this, ready-to-play first. You can always choose another " +
                            "from Sources.",
                )
            },
            body = {
                SheetChoices(
                    persistentListOf(
                        SheetChoice(
                            "Best available",
                            { chosen = "Best available" },
                            meaning = "The best the add-ons have, 4K included",
                            tag = "Default",
                        ),
                        SheetChoice(
                            "4K",
                            { chosen = "4K" },
                            meaning = "Up to 4K, with Dolby Vision and HDR when your screen shows them",
                            selected = true,
                        ),
                        SheetChoice(
                            "1080p",
                            { chosen = "1080p" },
                            meaning = "Never more than 1080p: smaller files, faster starts",
                        ),
                        SheetChoice("720p", { chosen = "720p" }, meaning = "For slow or metered connections"),
                    )
                )
            },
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
    fun `a choice raised from a sheet that is up takes its place, and gives it back when it goes`() {
        open(SheetContent(body = { BasicText("Sources") }, tag = "sources", onDismissed = { dismissed++ }))
        compose.runOnIdle { sheet.showOver(choices) }
        compose.waitForIdle()
        assertFalse(sheet.isShowing("sources"))

        compose.onNodeWithTag("sheet:choice:1080p").performClick()
        compose.waitForIdle()

        assertEquals("1080p", chosen)
        assertTrue("the sheet under is back", sheet.isShowing("sources"))
        assertEquals("the sheet under never went", 0, dismissed)
        compose.onNodeWithTag("sheet").assertIsDisplayed()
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

    /** How tall the sheet is: from its edge, 8 dp over what is on it (where its tag is), to its foot. */
    private fun shownHeight(): Dp {
        val shown = compose.onNodeWithTag("sheet").getBoundsInRoot()
        return shown.bottom - shown.top + SheetDims.PaddingTop
    }

    @Test
    fun `a sheet is as tall as what is on it`() {
        open(SheetContent(body = { Box(Modifier.fillMaxWidth().height(100.dp)) }))

        // Its top padding, the grab and the body.
        assertEquals(112f, shownHeight().value, .5f)
    }

    @Test
    fun `a body taller than three quarters of the window stops there, and its list scrolls`() {
        open(
            SheetContent(
                body = {
                    LazyColumn(Modifier.testTag("rows")) {
                        items(40, key = { it }) { Box(Modifier.fillMaxWidth().height(60.dp).testTag("row:$it")) }
                    }
                }
            )
        )

        val window = compose.onRoot().getBoundsInRoot()
        assertEquals((window.bottom - window.top).value * .75f, shownHeight().value, .5f)
        compose.onNodeWithTag("rows").performScrollToIndex(39)
        compose.onNodeWithTag("row:39").assertIsDisplayed()
    }

    @Test
    fun `a sheet from the foot floats 8 dp in from the window's sides and foot, the dim over all of the window`() {
        open()

        val window = compose.onRoot().getBoundsInRoot()
        val shown = compose.onNodeWithTag("sheet").getBoundsInRoot()
        assertEquals((window.left + SheetDims.Inset).value, shown.left.value, .5f)
        assertEquals((window.right - SheetDims.Inset).value, shown.right.value, .5f)
        assertEquals((window.bottom - SheetDims.Inset).value, shown.bottom.value, .5f)
        assertEquals(window, compose.onNodeWithTag("sheet:scrim").getBoundsInRoot())
    }

    @Test
    fun `a sheet with a way back goes back on Back and stays up, and one without it goes`() {
        var back = 0
        open(SheetContent(head = { SheetTitle("Sleep timer") }, back = SheetBack("Back") { back++ }))
        compose.runOnIdle { sheet.back() }
        compose.waitForIdle()
        assertEquals(1, back)
        assertTrue(sheet.isOpen)

        compose.runOnIdle { sheet.show(actions) }
        compose.runOnIdle { sheet.back() }
        compose.waitForIdle()
        assertFalse(sheet.isOpen)
    }

    @Test
    fun `an action of a body's group runs and leaves the sheet up for what it shows next`() {
        open(
            SheetContent(
                body = {
                    SheetActionGroup(
                        persistentListOf(SheetAction(VelvetGlyph.Timer, "Sleep timer", { chosen = "sleep" }))
                    )
                },
                onDismissed = { dismissed++ },
            )
        )
        compose.onNodeWithTag("sheet:action:Sleep timer").performClick()
        compose.waitForIdle()

        assertEquals("sleep", chosen)
        assertTrue(sheet.isOpen)
        assertEquals(0, dismissed)
    }

    @Test
    fun `a choice of a body's group is chosen and lowers the sheet`() {
        open(
            SheetContent(
                body = {
                    Column {
                        SheetChoiceGroup(persistentListOf(SheetChoice("Off", { chosen = "off" }, selected = true)))
                        SheetChoiceGroup(persistentListOf(SheetChoice("English", { chosen = "English" })))
                    }
                }
            )
        )
        compose.onNodeWithTag("sheet:choice:English").performClick()
        compose.waitForIdle()

        assertEquals("English", chosen)
        assertFalse(sheet.isOpen)
    }

    @Test
    fun aSettingsChoices() {
        open(choices)
        capture("phone-sheet-choices")
    }

    @Test
    fun `a choice is picked and the sheet goes`() {
        open(choices)
        compose.onNodeWithTag("sheet:choice:1080p").performClick()
        compose.waitForIdle()

        assertEquals("1080p", chosen)
        assertFalse(sheet.isOpen)
    }

    @Test
    fun `a sheet goes past 110 dp or a flick faster than half a dp a millisecond`() {
        assertFalse(sheetGoes(100.dp, .3f))
        assertTrue(sheetGoes(111.dp, 0f))
        assertTrue(sheetGoes(20.dp, .6f))
    }
}
