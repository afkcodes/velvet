package codes.afk.velvet.core.designsystem.hanji

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.focus.ProvideTitleTint
import codes.afk.velvet.core.designsystem.focus.TitleTint
import codes.afk.velvet.core.designsystem.preview.PaperSurface
import codes.afk.velvet.core.designsystem.theme.Accent
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.Paper
import codes.afk.velvet.core.designsystem.theme.VelvetColorScheme
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.core.testing.centerPx
import codes.afk.velvet.core.testing.pixels
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A row of a TV panel in the one focus (ADR 0020, amended 2026-12-07), with no ring: a row of words does not grow and
 * fills with the exact accent, its words turning to the scheme's `onAccentFocus`, whether its title has a colour or
 * not; a row of rich content rises a little onto the lighter surface and its main words turn the exact accent. Moving
 * focus between rows recomposes nothing.
 */
@OptIn(ExperimentalTestApi::class)
class TvRowsFocusTest : TvScreenshotTest() {
    private var rowCompositions = 0
    private val inks = mutableListOf<TvRowInks>()

    private fun show(tint: TitleTint?, focus: TvRowFocus = TvRowFocus.Fill, accent: Accent = Accent.Scarlet) {
        compose.setContent {
            PaperSurface(FormFactor.Tv, Paper.Ink, accent) {
                ProvideTitleTint(tint) { Rows(focus) }
            }
        }
        compose.waitForIdle()
    }

    @Composable
    private fun Rows(focus: TvRowFocus) {
        Column(Modifier.padding(48.dp).width(400.dp)) {
            repeat(3) { index ->
                TvFocusRow({}, Modifier.fillMaxWidth().testTag("row:$index"), focus = focus) { rowInks ->
                    SideEffect {
                        rowCompositions++
                        inks += rowInks
                    }
                    Box(Modifier.fillMaxWidth().height(64.dp))
                }
            }
        }
    }

    private fun focus(tag: String) {
        compose.onNodeWithTag(tag).requestFocus()
        compose.waitForIdle()
    }

    /** The colour [dx] pixels in from the left edge of [tag], on its middle line. */
    private fun colorInside(tag: String, dx: Int): Color {
        val node = compose.onNodeWithTag(tag)
        val (x, y) = node.centerPx()
        val width = node.fetchSemanticsNode().size.width
        return pixels().color(x - width / 2 + dx, y)
    }

    @Test
    fun aFocusedRowOfWordsFillsWithTheExactAccentAndTakesNoRing() {
        show(TitleTint.of(BROWN))
        focus("row:0")
        val scheme = VelvetColorScheme.Default
        assertEquals("the fill is the accent itself", scheme.accent.toArgb(), colorInside("row:0", dx = 10).toArgb())
        assertTrue("no ring outside it", distance(scheme.accent, colorInside("row:0", dx = -2)) > COLOR_SLACK)
        val label = Color(0xFF520400)
        assertEquals("its words are Scarlet's own deep ink", label, inks.first().fg())
        assertEquals("its quieter words too, in full", label, inks.first().dim())
        assertEquals("and a row at rest keeps the ink", scheme.fg, inks[1].fg())
    }

    @Test
    fun withNoTitleColourARowOfWordsStillFillsWithTheAccentAndItsWordsTakeTheLabelsInk() {
        show(tint = null, accent = Accent.Azure)
        focus("row:0")
        val scheme = VelvetColorScheme.of(Paper.Ink, Accent.Azure)
        assertEquals(scheme.accent.toArgb(), colorInside("row:0", dx = 10).toArgb())
        assertEquals("Azure's own deep ink", Color(0xFF0A3747), scheme.onAccentFocus)
        assertEquals("on its words", scheme.onAccentFocus, inks.first().fg())
    }

    @Test
    fun aFocusedRowOfRichContentRisesOntoTheLighterSurfaceAndItsMainWordsTurnTheExactAccent() {
        show(TitleTint.of(BROWN), TvRowFocus.Raise)
        focus("row:0")
        val scheme = VelvetColorScheme.Default
        // A row grown 1.02 about its middle reaches 4 dp (8 px at 2x) past its left edge.
        assertClose("the fill", scheme.focusSurface, colorInside("row:0", dx = 2))
        assertClose("grown past its edge", scheme.focusSurface, colorInside("row:0", dx = -4))
        assertEquals("its main words in the accent", scheme.accent, inks.first().fg())
        assertEquals("the rest keep their ink", scheme.fgDim, inks.first().dim())
    }

    @Test
    fun movingFocusAlongTheRowsRecomposesNothing() {
        show(TitleTint.of(BROWN))
        val before = rowCompositions
        focus("row:0")
        compose.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
        compose.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
        compose.waitForIdle()
        compose.onNodeWithTag("row:2").assertIsFocused()
        assertEquals("composed once each", 3, before)
        assertEquals("and never again", before, rowCompositions)
    }

    private fun distance(expected: Color, actual: Color): Float =
        maxOf(abs(expected.red - actual.red), abs(expected.green - actual.green), abs(expected.blue - actual.blue))

    private fun assertClose(message: String, expected: Color, actual: Color) {
        assertTrue("$message: expected $expected, was $actual", distance(expected, actual) < COLOR_SLACK)
    }

    private companion object {
        /** The TV mocks' warm brown of Dune: Prophecy. */
        val BROWN = Color(0xFF8D5F35)
        const val COLOR_SLACK = 0.05f
    }
}
