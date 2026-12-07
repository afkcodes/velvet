package codes.afk.velvet.core.designsystem.hanji

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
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
import codes.afk.velvet.core.designsystem.focus.TvFocusProgress
import codes.afk.velvet.core.designsystem.preview.PaperSurface
import codes.afk.velvet.core.designsystem.theme.Accent
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.Paper
import codes.afk.velvet.core.designsystem.theme.VelvetColorScheme
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.core.testing.centerPx
import codes.afk.velvet.core.testing.pixels
import kotlin.math.abs
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The one TV focus on Hanji's controls (ADR 0020), measured on the screen: a focused button grows to 1.06, takes the
 * accent's ring, and fills with its title's colour, or with the lighter surface where it has none; moving focus
 * recomposes nothing; the accent picker is a D-pad grid and the segments a D-pad row.
 */
@OptIn(ExperimentalTestApi::class)
class TvControlsFocusTest : TvScreenshotTest() {
    private var contentCompositions = 0
    private val chosen = mutableListOf<Any>()

    private fun show(paper: Paper = Paper.Ink, accent: Accent = Accent.Scarlet, content: @Composable () -> Unit) {
        compose.setContent { PaperSurface(FormFactor.Tv, paper, accent) { Box(Modifier.padding(48.dp)) { content() } } }
        compose.waitForIdle()
    }

    @Composable
    private fun Buttons(tint: TitleTint?) {
        ProvideTitleTint(tint) {
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                TvPillButton("Play", {}, Modifier.testTag("play"), ButtonKind.Over)
                TvPillButton("Details", {}, Modifier.testTag("details"), ButtonKind.Over)
            }
        }
    }

    private fun focus(tag: String) {
        compose.onNodeWithTag(tag).requestFocus()
        compose.waitForIdle()
    }

    private fun press(key: Key) {
        compose.onRoot().performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }

    /** The colour at [dx] pixels from the left edge of [tag]'s grown bounds, on its middle line. */
    private fun colorBesideLeftEdge(tag: String, dx: Int, scale: Float = 1.06f): Color {
        val node = compose.onNodeWithTag(tag)
        val (x, y) = node.centerPx()
        val width = node.fetchSemanticsNode().size.width
        return pixels().color(x - (width * scale / 2f).toInt() + dx, y)
    }

    @Test
    fun aFocusedButtonFillsWithItsTitlesColourInsideTheAccentsRing() {
        show { Buttons(TitleTint.of(RUST)) }
        focus("play")
        assertClose("the fill", RUST, colorBesideLeftEdge("play", dx = 10))
        assertClose("the ring", VelvetColorScheme.Default.accent, colorBesideLeftEdge("play", dx = -2))
    }

    @Test
    fun withNoTitleColourFocusIsTheLighterSurfaceInsideTheRing() {
        show(Paper.Paper, Accent.Azure) { Buttons(tint = null) }
        focus("play")
        val scheme = VelvetColorScheme.of(Paper.Paper, Accent.Azure)
        assertClose("the fill", scheme.focusSurface, colorBesideLeftEdge("play", dx = 10))
        assertClose("the ring", scheme.accent, colorBesideLeftEdge("play", dx = -2))
    }

    @Test
    fun aTitleWhoseColourIsNotKnownYetFallsBackThenTakesItWhenItArrives() {
        val tint = TitleTint.of(Color.Unspecified)
        show { Buttons(tint) }
        focus("play")
        assertClose("before", VelvetColorScheme.Default.focusSurface, colorBesideLeftEdge("play", dx = 10))
        compose.runOnIdle { tint.color = RUST }
        compose.waitForIdle()
        assertClose("after", RUST, colorBesideLeftEdge("play", dx = 10))
    }

    @Test
    fun focusLeavingAButtonReturnsItToItsOwnFill() {
        show(Paper.Paper, Accent.Azure) {
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                TvPillButton("Play", {}, Modifier.testTag("play"))
                TvPillButton("Details", {}, Modifier.testTag("details"))
            }
        }
        focus("play")
        press(Key.DirectionRight)
        compose.onNodeWithTag("details").assertIsFocused()
        val scheme = VelvetColorScheme.of(Paper.Paper, Accent.Azure)
        assertClose("at rest", scheme.secondary.compositeOver(scheme.bg), colorBesideLeftEdge("play", 10, scale = 1f))
    }

    @Test
    fun movingFocusBetweenControlsRecomposesNothing() {
        show {
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                repeat(3) { index ->
                    val progress = remember { TvFocusProgress() }
                    TvFocusSurface(
                        onClick = {},
                        look = plainLook(VelvetColorScheme.Default, Color.Transparent, 12.dp),
                        progress = progress,
                        modifier = Modifier.size(80.dp).testTag("control:$index"),
                    ) {
                        SideEffect { contentCompositions++ }
                    }
                }
            }
        }
        val before = contentCompositions
        focus("control:0")
        press(Key.DirectionRight)
        press(Key.DirectionRight)
        press(Key.DirectionLeft)
        compose.onNodeWithTag("control:1").assertIsFocused()
        assertEquals("composed once each", 3, before)
        assertEquals("and never again", before, contentCompositions)
    }

    @Test
    fun theAccentPickerIsAGridOfTwoRowsOfSixOnTheDpad() {
        show { TvAccentPicker(Accent.Scarlet, { chosen += it }, label = { it.name }) }
        focus("accent:Scarlet")
        press(Key.DirectionRight)
        compose.onNodeWithTag("accent:Rose").assertIsFocused()
        press(Key.DirectionDown)
        compose.onNodeWithTag("accent:Azure").assertIsFocused()
        press(Key.DirectionCenter)
        assertEquals(listOf<Any>(Accent.Azure), chosen)
    }

    @Test
    fun theSegmentsAreARowOnTheDpadAndOkChooses() {
        show { TvSegmentedChoice(persistentListOf("All", "4K", "1080p"), 0, { chosen += it }) }
        focus("segment:0")
        press(Key.DirectionRight)
        press(Key.DirectionRight)
        compose.onNodeWithTag("segment:2").assertIsFocused()
        press(Key.DirectionCenter)
        assertEquals(listOf<Any>(2), chosen)
    }

    @Test
    fun focusComingDownIntoTheSegmentsLandsOnTheChosenOneAndGoesOnDown() {
        show {
            Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
                TvPillButton("Play", {}, Modifier.testTag("play"))
                TvSegmentedChoice(persistentListOf("Season 1", "Season 2", "Season 3"), 1, { chosen += it })
                TvPillButton("Below", {}, Modifier.testTag("below"))
            }
        }
        focus("play")
        press(Key.DirectionDown)
        compose.onNodeWithTag("segment:1").assertIsFocused()
        press(Key.DirectionDown)
        compose.onNodeWithTag("below").assertIsFocused()
        press(Key.DirectionUp)
        compose.onNodeWithTag("segment:1").assertIsFocused()
    }

    private fun assertClose(message: String, expected: Color, actual: Color) {
        val distance =
            maxOf(abs(expected.red - actual.red), abs(expected.green - actual.green), abs(expected.blue - actual.blue))
        assertTrue("$message: expected $expected, was $actual", distance < COLOR_SLACK)
    }

    private companion object {
        val RUST = Color(0xFF9E482E)
        const val COLOR_SLACK = 0.05f
    }
}
