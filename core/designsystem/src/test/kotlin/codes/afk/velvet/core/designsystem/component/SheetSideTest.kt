package codes.afk.velvet.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.WindowInsets
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.WindowInsetsCompat
import codes.afk.velvet.core.designsystem.frost.GlassStyle
import codes.afk.velvet.core.designsystem.frost.backdropSource
import codes.afk.velvet.core.designsystem.frost.rememberBackdrop
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.preview.PreviewSurface
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.testing.ScreenshotTest
import codes.afk.velvet.core.testing.allowWindowBlurs
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * The sheet as a panel at the window's end ([SheetPlacement.Side], the player's menus in landscape), on the POCO turned
 * on its side: its place and size, the system's insets on either side, how it goes (a pull towards its edge, a tap
 * beside it) and its way back.
 */
@Config(qualifiers = "w873dp-h393dp-land-440dpi")
class SheetSideTest : ScreenshotTest() {
    private val sheet = SheetState(GlassStyle.SheetOverFilm)
    private var dismissed = 0
    private var back = 0

    private val more =
        SheetContent(
            head = { SheetTitle("More") },
            body = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    SheetActionGroup(
                        persistentListOf(
                            SheetAction(VelvetGlyph.Timer, "Sleep timer", {}, value = "Off"),
                            SheetAction(VelvetGlyph.Clock, "Audio delay", {}, value = "0 ms"),
                            SheetAction(VelvetGlyph.Captions, "Subtitle delay", {}, value = "+120 ms"),
                            SheetAction(VelvetGlyph.Stats, "Stats for nerds", {}),
                            SheetAction(VelvetGlyph.Info, "About this release", {}),
                            SheetAction(VelvetGlyph.Layers, "Choose another release", {}),
                        )
                    )
                    Spacer(Modifier.height(sheetFoot()).testTag("foot"))
                }
            },
            onDismissed = { dismissed++ },
        )

    private val toMore = SheetBack("Back") { back++ }

    /** The sleep timer, opened from More in its place; with a [section] of its own, a name in its body. */
    private fun sleep(section: Boolean = false) =
        SheetContent(
            head = { SheetTitle("Sleep timer", back = toMore) },
            body = {
                Column {
                    if (section) SheetTitle("A section's name")
                    SheetChoices(
                        persistentListOf(
                            SheetChoice("Off", {}, selected = true),
                            SheetChoice("End of episode", {}),
                            SheetChoice("15 min", {}),
                            SheetChoice("30 min", {}),
                            SheetChoice("60 min", {}),
                        )
                    )
                }
            },
            back = toMore,
            onDismissed = { dismissed++ },
        )

    private fun open(
        content: SheetContent = more,
        insets: WindowInsetsCompat = WindowInsetsCompat.Builder().build(),
        direction: LayoutDirection = LayoutDirection.Ltr,
    ) {
        allowWindowBlurs()
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.WindowInsets(insets)) {
                CompositionLocalProvider(LocalLayoutDirection provides direction) {
                    val film = rememberBackdrop(shared = true)
                    PreviewSurface(FormFactor.Phone) {
                        Box(Modifier.fillMaxSize()) {
                            Box(Modifier.fillMaxSize().backdropSource(film).background(Brush.linearGradient(Film)))
                            SheetHost(sheet, film, placement = SheetPlacement.Side)
                        }
                    }
                }
            }
        }
        compose.runOnIdle { sheet.show(content) }
        compose.waitForIdle()
    }

    private fun window(): DpRect = compose.onAllNodes(isRoot()).onFirst().getBoundsInRoot()

    /** The panel's words: inside its padding, where its tag is. */
    private fun panel(): DpRect = compose.onNodeWithTag("sheet").getBoundsInRoot()

    @Test
    fun thePanelOverTheFilm() {
        open(sleep())
        capture("phone-sheet-side", compose.onAllNodes(isRoot()).onFirst())
    }

    @Test
    fun `it floats 8 dp in from the window's end, top and foot, 360 dp wide, the dim over all of the window`() {
        open()

        val window = window()
        val panel = panel()
        val inset = SheetDims.Inset.value
        assertEquals(window.right.value - inset, panel.right.value, .5f)
        assertEquals(SheetWidth.Side.value, (panel.right - panel.left).value, .5f)
        assertEquals(inset + SheetDims.PaddingTop.value, (panel.top - window.top).value, .5f)
        assertEquals(window.bottom.value - inset, panel.bottom.value, .5f)
        assertEquals(window, compose.onNodeWithTag("sheet:scrim").getBoundsInRoot())
    }

    @Test
    fun `its words keep clear of a camera cutout at its end, as wide as ever`() {
        open(insets = cutout(Insets.of(0, 0, CUTOUT_PX, 0)))
        val cutout = CUTOUT_PX / DENSITY
        assertEquals(window().right.value - cutout - SheetDims.Inset.value, panel().right.value, .5f)
        assertEquals(SheetWidth.Side.value, (panel().right - panel().left).value, .5f)
    }

    @Test
    fun `a camera cutout at the other side, the phone turned the other way, moves nothing`() {
        open(insets = cutout(Insets.of(CUTOUT_PX, 0, 0, 0)))
        assertEquals(window().right.value - SheetDims.Inset.value, panel().right.value, .5f)
    }

    @Test
    fun `its head stands under the bars at the top, and its last row comes to rest over those at the foot`() {
        val insets =
            WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, BAR_PX, 0, 0))
                .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, BAR_PX))
                .build()
        open(insets = insets)
        val bar = BAR_PX / DENSITY
        assertEquals(bar + SheetDims.Inset.value + SheetDims.PaddingTop.value, (panel().top - window().top).value, .5f)

        compose.onNodeWithTag("foot").performScrollTo()
        val last = compose.onNodeWithTag("sheet:action:Choose another release").getBoundsInRoot()
        assertEquals(window().bottom.value - bar - SheetDims.FootGap.value, last.bottom.value, 1f)
    }

    @Test
    fun `a pull towards its edge past 110 dp puts it away, and says so once`() {
        open()
        compose.onNodeWithTag("sheet").performTouchInput { swipeRight(startX = left + 10f, endX = left + 500f) }
        compose.waitForIdle()

        assertFalse(sheet.isOpen)
        compose.onNodeWithTag("sheet").assertDoesNotExist()
        assertEquals(1, dismissed)
    }

    @Test
    fun `a short slow pull brings it back where it stood`() {
        open()
        val rest = panel().left
        compose.onNodeWithTag("sheet").performTouchInput {
            swipeRight(startX = left + 10f, endX = left + 10f + 60.dp.toPx(), durationMillis = 1_500)
        }
        compose.waitForIdle()

        assertTrue(sheet.isOpen)
        assertEquals(rest, panel().left)
    }

    @Test
    fun `a tap on the film beside it puts it away`() {
        open()
        compose.onNodeWithTag("sheet:scrim").performTouchInput { click(centerLeft.copy(x = 100f)) }
        compose.waitForIdle()

        assertFalse(sheet.isOpen)
        assertEquals(1, dismissed)
    }

    @Test
    fun `laid out right to left it stands at the left, and a pull leftwards puts it away`() {
        open(direction = LayoutDirection.Rtl)
        assertEquals(window().left.value + SheetDims.Inset.value, panel().left.value, .5f)

        compose.onNodeWithTag("sheet").performTouchInput { swipeLeft(startX = right - 10f, endX = right - 500f) }
        compose.waitForIdle()
        assertFalse(sheet.isOpen)
    }

    @Test
    fun `a sheet shown in another's place has its way back before its name, in its head alone`() {
        open(sleep(section = true))

        compose.onAllNodesWithTag("sheet:back").assertCountEquals(1)
        compose.onNodeWithTag("sheet:back").assertIsDisplayed().performClick()
        compose.waitForIdle()

        assertEquals(1, back)
        assertTrue("going back is the caller's, not a dismissal", sheet.isOpen)
        assertEquals(0, dismissed)
    }

    @Test
    fun `a sheet opened by itself has no way back`() {
        open()
        compose.onNodeWithTag("sheet:back").assertDoesNotExist()
    }

    private fun cutout(insets: Insets): WindowInsetsCompat =
        WindowInsetsCompat.Builder().setInsets(WindowInsetsCompat.Type.displayCutout(), insets).build()

    private companion object {
        const val DENSITY = 2.75f
        const val CUTOUT_PX = 88
        const val BAR_PX = 66

        /** A bright made-up film, warm at the top and blue at the foot, for the frost to carry. */
        val Film = listOf(Color(0xFFFFF4D6), Color(0xFFFFB38A), Color(0xFF6FB6E0))
    }
}
