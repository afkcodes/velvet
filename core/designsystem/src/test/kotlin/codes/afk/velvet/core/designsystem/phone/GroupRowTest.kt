package codes.afk.velvet.core.designsystem.phone

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.down
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.hanji.Status
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.theme.Accent
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.Paper
import codes.afk.velvet.core.designsystem.theme.VelvetColorScheme
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.PocoScreenshotTest
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * The phone's grouped rows are cards (ADR 0020, amended 2026-12-08): each group one card of the second surface, rounded
 * only at its ends, its label over it where its words start; a faint divider between its rows only, from where a row's
 * words start to the card's edge; a pressed row tinted in the card's corners. A row keeps its value beside its words,
 * and puts it under them only where it would take more than half the row or break a word: at twice the type, "2 not
 * answering" goes under "Add-ons"; "Off" stays beside its words.
 */
class GroupRowTest : PocoScreenshotTest() {
    private val ink = VelvetColorScheme.of(Paper.Ink, Accent.Scarlet)

    private fun show(paper: Paper = Paper.Ink) {
        showOnPoco {
            VelvetTheme(FormFactor.Phone, paper, Accent.Scarlet) {
                val ground = VelvetTheme.colors.bg
                Column(
                    Modifier.fillMaxSize()
                        .drawBehind { drawRect(ground) }
                        .padding(horizontal = VelvetSpacing.gutter, vertical = 120.dp)
                ) {
                    GroupHead("ADD-ONS")
                    GroupRow(
                        "Add-ons",
                        GroupPlace.First,
                        Modifier.testTag("addons"),
                        icon = VelvetGlyph.Addons,
                        onClick = {},
                    ) {
                        GroupValue("2 not answering", tone = Status.Warning)
                    }
                    GroupRow(
                        "Cast and crew",
                        GroupPlace.Middle,
                        Modifier.testTag("cast"),
                        detail = "Photos and pages of the cast",
                        onClick = {},
                    ) {
                        GroupValue("Off")
                    }
                    GroupRow("Backup", GroupPlace.Last, Modifier.testTag("backup"), icon = VelvetGlyph.Archive) {
                        GroupValue(null)
                    }
                    GroupHead(null)
                    GroupRow("Ask before resuming", GroupPlace.Alone, Modifier.testTag("resume"), onClick = {}) {
                        GroupSwitch(on = true)
                    }
                }
            }
        }
    }

    // A row that opens something reads as one; its words and its value are found apart in the unmerged tree.
    private fun bounds(text: String) = compose.onNodeWithText(text, useUnmergedTree = true).getBoundsInRoot()

    private fun row(tag: String): Rect = compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInWindow

    private fun window(): PixelMap = compose.onAllNodes(isRoot()).onFirst().captureToImage().toPixelMap()

    private fun px(dp: Float): Float = dp * compose.density.density

    @Test
    fun `GroupPlace rounds the first and last rows and rules every row but the first`() {
        assertEquals(GroupPlace.Alone, GroupPlace.of(0, 1))
        assertEquals(GroupPlace.First, GroupPlace.of(0, 3))
        assertEquals(GroupPlace.Middle, GroupPlace.of(1, 3))
        assertEquals(GroupPlace.Last, GroupPlace.of(2, 3))
        assertEquals(listOf(true, true, false, false), GroupPlace.entries.map { it.first })
        assertEquals(listOf(true, false, false, true), GroupPlace.entries.map { it.last })
    }

    @Test fun cardsOnInk() = show().also { captureWindow("phone-group-cards-ink") }

    @Test fun cardsOnCharcoal() = show(Paper.Charcoal).also { captureWindow("phone-group-cards-charcoal") }

    @Test
    fun `a group is one card of the second surface, round only at its ends`() {
        show()
        val pixels = window()
        val first = row("addons")
        val middle = row("cast")
        val last = row("backup")

        assertEquals("the rows meet", first.bottom, middle.top, 0.5f)
        assertEquals("the rows meet", middle.bottom, last.top, 0.5f)
        assertColor(
            "the card, beside the middle row's words",
            ink.surface2,
            pixels.at(middle.left + 2, middle.center.y),
        )
        assertColor("its first corner is round", ink.bg, pixels.at(first.left + 1, first.top + 1))
        assertColor("a middle row is square", ink.surface2, pixels.at(middle.left + 1, middle.bottom - 2))
        assertColor("so is the last row's top", ink.surface2, pixels.at(last.left + 1, last.top + 4))
        assertColor("its last corner is round", ink.bg, pixels.at(last.left + 1, last.bottom - 1))
        assertColor("nothing under the card", ink.bg, pixels.at(last.center.x, last.bottom + px(4f)))
        assertColor("nothing over it", ink.bg, pixels.at(first.center.x, first.top - px(4f)))
    }

    @Test
    fun `a faint divider stands between rows only, from where the words start to the card's edge`() {
        show()
        val pixels = window()
        val first = row("addons")
        val middle = row("cast")
        val last = row("backup")
        val alone = row("resume")
        val words = middle.left + px(16f)
        val glyphWords = last.left + px(16f + 20f + 16f)

        assertColor("no divider over the first row", ink.surface2, pixels.at(first.center.x, first.top + 1))
        assertDivider("over the middle row, from its words", pixels.at(words + 3, middle.top + 1))
        assertDivider("to the card's edge", pixels.at(middle.right - 2, middle.top + 1))
        assertColor("not before the words", ink.surface2, pixels.at(words - 4, middle.top + 1))
        assertDivider("over a row with a glyph, from its words", pixels.at(glyphWords + 3, last.top + 1))
        assertColor("not under its glyph", ink.surface2, pixels.at(glyphWords - 4, last.top + 1))
        assertColor("nothing between cards", ink.bg, pixels.at(last.center.x, (last.bottom + alone.top) / 2))
        assertColor("none over a row alone", ink.surface2, pixels.at(alone.center.x, alone.top + 1))
    }

    @Test
    fun `the label stands over its card where the card's words start, 8 dp over it`() {
        show()
        val label = bounds("ADD-ONS")
        val card = compose.onNodeWithTag("addons").getBoundsInRoot()
        val words = bounds("Cast and crew")

        assertEquals("where the words start", words.left.value, label.left.value, 0.5f)
        assertEquals("8 dp over the card", card.top.value - 8f, label.bottom.value, 0.5f)
        assertEquals("the words 16 dp into the card", card.left.value + 16f, words.left.value, 0.5f)
    }

    @Test
    fun `a row is at least 56 dp tall, and 64 with a second line`() {
        show()

        assertTrue(compose.onNodeWithTag("resume").getBoundsInRoot().let { it.bottom - it.top } >= 56.dp)
        assertTrue(compose.onNodeWithTag("cast").getBoundsInRoot().let { it.bottom - it.top } >= 64.dp)
    }

    @Test
    fun `a pressed row is tinted all over its part of the card, inside the card's corners`() {
        show()
        compose.onNodeWithTag("addons").performTouchInput { down(center) }
        compose.waitForIdle()
        val pixels = window()
        val first = row("addons")

        val tinted = pixels.at(first.left + 2, first.center.y)
        assertTrue("tinted: $tinted", tinted.luminance() > ink.surface2.luminance())
        assertColor("the corner stays round", ink.bg, pixels.at(first.left + 1, first.top + 1))
        assertColor("the next row is not tinted", ink.surface2, pixels.at(first.left + 2, row("cast").center.y))
        captureWindow("phone-group-cards-pressed")
    }

    @Test
    fun `at the usual size every value stands beside its words`() {
        show()

        assertBeside("Add-ons", "2 not answering")
        assertBeside("Cast and crew", "Off")
    }

    @Test
    @Config(fontScale = 2f)
    fun `at twice the type a value too wide goes under its words, and the others stay beside theirs`() {
        show()

        val words = bounds("Add-ons")
        val value = bounds("2 not answering")
        assertTrue("the value stands under the words", value.top >= words.bottom)
        assertEquals("and starts where they do", words.left.value, value.left.value, 1f)
        assertBeside("Cast and crew", "Off")
    }

    private fun assertBeside(words: String, value: String) {
        val wordsBounds = bounds(words)
        val valueBounds = bounds(value)
        assertTrue("$value stands after $words", valueBounds.left >= wordsBounds.right)
        assertTrue("$value is beside $words, not under", valueBounds.top < wordsBounds.bottom)
    }

    private fun PixelMap.at(x: Float, y: Float): Color = this[x.toInt(), y.toInt()]

    /** The divider: the card lightened by the paper's hairline at a little more than half its strength. */
    private fun assertDivider(message: String, actual: Color) {
        val lift = actual.luminance() - ink.surface2.luminance()
        assertTrue("$message: $actual", lift > 0.002f && lift < 0.02f)
    }

    private fun assertColor(message: String, expected: Color, actual: Color) {
        val close =
            abs(expected.red - actual.red) + abs(expected.green - actual.green) + abs(expected.blue - actual.blue)
        assertTrue("$message: expected $expected, was $actual", close < 3f / 255f)
    }
}
