package codes.afk.velvet.core.designsystem.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.LocalSheet
import codes.afk.velvet.core.designsystem.component.SectionHeader
import codes.afk.velvet.core.designsystem.component.SheetBack
import codes.afk.velvet.core.designsystem.component.SheetContent
import codes.afk.velvet.core.designsystem.component.SheetHost
import codes.afk.velvet.core.designsystem.component.SheetState
import codes.afk.velvet.core.designsystem.component.SheetTitle
import codes.afk.velvet.core.designsystem.hanji.PICKER_SHEET
import codes.afk.velvet.core.designsystem.hanji.PickerSheet
import codes.afk.velvet.core.designsystem.hanji.SegmentedChoice
import codes.afk.velvet.core.designsystem.hanji.SegmentsSize
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.Edge
import codes.afk.velvet.core.testing.PocoScreenshotTest
import codes.afk.velvet.core.testing.tapAt
import codes.afk.velvet.core.testing.tapJustInsideTheTarget
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * The small controls of the phone's design system answer a thumb in 48 dp each way, drawn as they were: a tap 1 dp
 * inside the edge of the 48 dp square centred on a control, which is outside what it draws, does what the control does;
 * and where two meet, the tap on a control's side of the line between them is that control's and no other's.
 */
class TouchTargetsTest : PocoScreenshotTest() {
    private val calls = mutableListOf<String>()
    private val sheet = SheetState()

    private fun show(content: @Composable () -> Unit) {
        showOnPoco {
            VelvetTheme(FormFactor.Phone) {
                CompositionLocalProvider(LocalSheet provides sheet) {
                    Box(Modifier.fillMaxSize().background(VelvetColors.page).padding(start = 40.dp, top = 120.dp)) {
                        content()
                        SheetHost(sheet, null)
                    }
                }
            }
        }
    }

    private fun node(tag: String): SemanticsNodeInteraction = compose.onNodeWithTag(tag)

    private fun assertAnswersAcrossItsHeight(tag: String, call: String = tag) {
        compose.tapJustInsideTheTarget(node(tag), Edge.Top)
        compose.tapJustInsideTheTarget(node(tag), Edge.Bottom)
        assertEquals(listOf(call, call), calls)
    }

    /** Taps [by] dp past the bottom of [upper], on the line it shares with [lower] when [by] is half the gap. */
    private fun tapOnLine(upper: String, lower: String, towards: String) {
        val a = node(upper).getBoundsInRoot()
        val b = node(lower).getBoundsInRoot()
        val line = (a.bottom + b.top) / 2
        val x = (a.left + a.right) / 2
        compose.tapAt(x, if (towards == upper) line - 1.dp else line + 1.dp)
    }

    /** Hanji's chip is drawn 32 tall and laid out 48 (`touchTarget`): its bounds are the target, 1 dp in answers. */
    @Test
    fun aChipDrawn32TallAnswersIn48() {
        show { Chip("Recent", { calls += "chip" }, Modifier.testTag("chip"), icon = VelvetGlyph.Search) }
        val target = node("chip").getBoundsInRoot()
        assertEquals(48f, (target.bottom - target.top).value, 0.1f)
        val x = (target.left + target.right) / 2
        compose.tapAt(x, target.top + 1.dp)
        compose.tapAt(x, target.bottom - 1.dp)
        assertEquals(listOf("chip", "chip"), calls)
    }

    /** A chip is laid out 48 tall: two stacked with nothing between them meet, and each takes its side of the line. */
    @Test
    fun twoChipsOneAboveTheOtherSplitTheLineBetweenThem() {
        show {
            Column {
                Chip("First", { calls += "first" }, Modifier.testTag("first"), icon = VelvetGlyph.Search)
                Chip("Second", { calls += "second" }, Modifier.testTag("second"), icon = VelvetGlyph.Search)
            }
        }
        tapOnLine("first", "second", towards = "first")
        tapOnLine("first", "second", towards = "second")
        assertEquals(listOf("first", "second"), calls)
    }

    @Test
    fun aPhonePillDrawn34TallAnswersIn48() {
        show { PhonePill("Watchlist", false, { calls += "pill" }, Modifier.testTag("pill")) }
        assertAnswersAcrossItsHeight("pill")
    }

    @Test
    fun theSeeAllLinkAnswersIn48() {
        show { SectionHeader("Movies", Modifier.testTag("head"), "See all", { calls += "all" }) }
        val link = compose.onNodeWithText("See all")
        compose.tapJustInsideTheTarget(link, Edge.Top)
        compose.tapJustInsideTheTarget(link, Edge.Bottom)
        assertEquals(listOf("all", "all"), calls)
    }

    private val resolutions = persistentListOf("All", "4K", "1080p")

    /** Hanji's segments, which are tagged by their place: "segment:1" is 4K. */
    @Composable
    private fun Segments(size: SegmentsSize) {
        SegmentedChoice(resolutions, 0, { calls += resolutions[it] }, size = size)
    }

    /** 1 dp inside the top and the foot of what [tag] is laid out in, at its middle. */
    private fun tapInsideItsTopAndFoot(tag: String) {
        val bounds = node(tag).getBoundsInRoot()
        val x = (bounds.left + bounds.right) / 2
        compose.tapAt(x, bounds.top + 1.dp)
        compose.tapAt(x, bounds.bottom - 1.dp)
    }

    /**
     * A small segment (in a sheet, beside a heading) is drawn 40 tall in the middle of the 48 it is laid out in: 1 dp
     * inside its top and its foot, both outside the drawing, it chooses; and two side by side split their edge.
     */
    @Test
    fun aSmallSegmentDrawn40TallAnswersIn48AndTheTwoSideBySideSplitTheirEdge() {
        show { Segments(SegmentsSize.Small) }
        val segment = node("segment:1").getBoundsInRoot()
        assertEquals(48f, (segment.bottom - segment.top).value, 0.1f)
        tapInsideItsTopAndFoot("segment:1")
        assertEquals(listOf("4K", "4K"), calls)
        calls.clear()
        val all = node("segment:0").getBoundsInRoot()
        val middle = (all.top + all.bottom) / 2
        compose.tapAt(all.right - 1.dp, middle)
        compose.tapAt(all.right + 1.dp, middle)
        assertEquals(listOf("All", "4K"), calls)
    }

    @Test
    fun aSegmentOfThePagesSizeDrawn46TallAnswersIn48Too() {
        show { Segments(SegmentsSize.Regular) }
        val segment = node("segment:2").getBoundsInRoot()
        assertEquals(48f, (segment.bottom - segment.top).value, 0.1f)
        tapInsideItsTopAndFoot("segment:2")
        assertEquals(listOf("1080p", "1080p"), calls)
    }

    /**
     * Over rows that answer a tap (the sources' releases under their resolutions), a thumb that lands just under a
     * segment's drawing chooses the segment, never the row under it: its 48 dp are laid out, not only reached.
     */
    @Test
    fun aTapJustUnderASegmentOverRowsChoosesTheSegmentAndNotTheRow() {
        show {
            Column {
                Segments(SegmentsSize.Small)
                Box(Modifier.fillMaxWidth().height(72.dp).pressable({ calls += "row" }).testTag("row"))
            }
        }
        val segment = node("segment:1").getBoundsInRoot()
        val x = (segment.left + segment.right) / 2
        // The drawing is 40 dp in the middle of 48: 3 dp under its foot is still the segment's.
        compose.tapAt(x, segment.bottom - 1.dp)
        compose.tapAt(x, node("row").getBoundsInRoot().top + 1.dp)
        assertEquals(listOf("4K", "row"), calls)
    }

    /**
     * Where the seasons do not fit, the picker is drawn as tall as the segments (40, `SegmentedChoiceTest` reads it)
     * and laid out 48 all the same: 1 dp inside its top and its foot, outside the drawing, it raises the seasons.
     */
    @Test
    fun theSeasonsPickerPillDrawn40TallAnswersIn48() {
        val many = (1..6).map { "Season $it" }.toPersistentList()
        show { SegmentedChoice(many, 1, {}, size = SegmentsSize.Small, orPicker = PickerSheet("Seasons")) }
        val pill = node("segments:picker").getBoundsInRoot()
        assertEquals(48f, (pill.bottom - pill.top).value, 0.1f)
        val x = (pill.left + pill.right) / 2
        compose.tapAt(x, pill.top + 1.dp)
        compose.waitForIdle()
        assertEquals(true, sheet.isShowing(PICKER_SHEET))
        sheet.dismiss()
        compose.mainClock.advanceTimeBy(SETTLED_MS)
        compose.tapAt(x, pill.bottom - 1.dp)
        compose.waitForIdle()
        assertEquals(true, sheet.isShowing(PICKER_SHEET))
    }

    @Test
    fun aSheetsWayBackCircleDrawn36AnswersIn48OnEverySide() {
        show {}
        for (edge in Edge.entries) {
            compose.runOnIdle {
                val back = SheetBack("Back") { sheet.dismiss() }
                sheet.show(
                    SheetContent(
                        head = { SheetTitle("Sources", back = back) },
                        body = { Box(Modifier.height(200.dp)) },
                        tag = "t",
                        back = back,
                    )
                )
            }
            compose.mainClock.advanceTimeBy(SETTLED_MS)
            compose.waitForIdle()
            compose.tapJustInsideTheTarget(node("sheet:back"), edge)
            compose.mainClock.advanceTimeBy(SETTLED_MS)
            compose.waitForIdle()
            assertFalse("the way back answered a tap past its $edge", sheet.isShowing("t"))
        }
    }

    private companion object {
        const val SETTLED_MS = 1_000L
    }
}
