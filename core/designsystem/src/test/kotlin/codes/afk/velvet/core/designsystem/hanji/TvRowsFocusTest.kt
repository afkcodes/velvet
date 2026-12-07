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
import androidx.compose.ui.graphics.lerp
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
 * A row of a TV panel in the one focus (the TV sources mock's `.tv-row-focus`): it does not grow, it takes the accent's
 * ring and its title's colour mixed 45 % into the panel's surface, its words turning white; with no title's colour, the
 * lighter surface. Moving focus between rows recomposes nothing.
 */
@OptIn(ExperimentalTestApi::class)
class TvRowsFocusTest : TvScreenshotTest() {
    private var rowCompositions = 0
    private val inks = mutableListOf<TvRowInks>()

    private fun show(tint: TitleTint?) {
        compose.setContent {
            PaperSurface(FormFactor.Tv, Paper.Ink, Accent.Scarlet) {
                ProvideTitleTint(tint) { Rows() }
            }
        }
        compose.waitForIdle()
    }

    @Composable
    private fun Rows() {
        Column(Modifier.padding(48.dp).width(400.dp)) {
            repeat(3) { index ->
                TvFocusRow({}, Modifier.fillMaxWidth().testTag("row:$index")) { rowInks ->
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
    fun aFocusedRowTakesItsTitlesColourMixedIntoTheSurfaceInsideTheAccentsRing() {
        show(TitleTint.of(BROWN))
        focus("row:0")
        val scheme = VelvetColorScheme.Default
        assertClose("the fill", lerp(scheme.surface2, BROWN, .45f), colorInside("row:0", dx = 10))
        assertClose("the ring", scheme.accent, colorInside("row:0", dx = -2))
        assertEquals("its words are white", Color.White, inks.first().fg())
    }

    @Test
    fun withNoTitleColourARowLiesOnTheLighterSurfaceAndKeepsItsWords() {
        show(tint = null)
        focus("row:0")
        val scheme = VelvetColorScheme.Default
        assertClose("the fill", scheme.focusSurface, colorInside("row:0", dx = 10))
        assertEquals(scheme.fg, inks.first().fg())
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

    private fun assertClose(message: String, expected: Color, actual: Color) {
        val distance =
            maxOf(abs(expected.red - actual.red), abs(expected.green - actual.green), abs(expected.blue - actual.blue))
        assertTrue("$message: expected $expected, was $actual", distance < COLOR_SLACK)
    }

    private companion object {
        /** The TV mocks' warm brown of Dune: Prophecy. */
        val BROWN = Color(0xFF8D5F35)
        const val COLOR_SLACK = 0.05f
    }
}
