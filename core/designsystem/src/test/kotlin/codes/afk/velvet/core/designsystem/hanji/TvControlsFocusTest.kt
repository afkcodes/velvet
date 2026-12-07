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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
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
 * The one TV focus on Hanji's controls (ADR 0020, amended 2026-12-07), measured on the screen: a focused button grows
 * to 1.06 and fills with the exact accent, with no ring, its words in the scheme's `onAccentFocus`; its title's colour
 * glows behind it once known; a focused segment fills with the accent while the chosen one keeps its tint; moving focus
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

    /** The colour [dy] pixels under the bottom edge of [tag]'s grown bounds, on its middle line. */
    private fun colorUnder(tag: String, dy: Int, scale: Float = 1.06f): Color {
        val node = compose.onNodeWithTag(tag)
        val (x, y) = node.centerPx()
        val height = node.fetchSemanticsNode().size.height
        return pixels().color(x, y + (height * scale / 2f).toInt() + dy)
    }

    /**
     * How many pixels inside [tag] (away from its rounded ends) are within a small step of [ink]: its words' pixels.
     */
    private fun inkPixels(tag: String, ink: Color): Int {
        val bounds = compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
        val screen = pixels()
        val inset = bounds.height / 2f
        var count = 0
        for (x in (bounds.left + inset).toInt() until (bounds.right - inset).toInt()) {
            for (y in (bounds.top + 4).toInt() until (bounds.bottom - 4).toInt()) {
                if (distance(ink, screen.color(x, y)) < INK_SLACK) count++
            }
        }
        return count
    }

    @Test
    fun aFocusedButtonFillsWithTheExactAccentAndTakesNoRing() {
        show { Buttons(TitleTint.of(RUST)) }
        focus("play")
        val accent = VelvetColorScheme.Default.accent
        assertEquals("the fill is the accent itself", accent.toArgb(), colorBesideLeftEdge("play", dx = 10).toArgb())
        assertTrue("no ring outside it", distance(accent, colorBesideLeftEdge("play", dx = -2)) > COLOR_SLACK)
    }

    @Test
    fun withNoTitleColourTheFillIsStillTheExactAccent() {
        show(Paper.Paper, Accent.Azure) { Buttons(tint = null) }
        focus("play")
        val scheme = VelvetColorScheme.of(Paper.Paper, Accent.Azure)
        assertEquals(scheme.accent.toArgb(), colorBesideLeftEdge("play", dx = 10).toArgb())
    }

    @Test
    fun theTitlesColourGlowsBehindTheFocusedButtonOnceItIsKnown() {
        val tint = TitleTint.of(Color.Unspecified)
        show { Buttons(tint) }
        focus("play")
        val ground = VelvetColorScheme.Default.bg
        assertClose("no glow on Ink before the colour is known", ground, colorUnder("play", dy = 8))
        assertEquals(VelvetColorScheme.Default.accent.toArgb(), colorBesideLeftEdge("play", dx = 10).toArgb())
        compose.runOnIdle { tint.color = RUST }
        compose.waitForIdle()
        val glow = colorUnder("play", dy = 8)
        assertTrue(
            "the title's colour glows under it: $glow",
            glow.red > glow.green + COLOR_SLACK && glow.red > ground.red,
        )
        assertEquals(
            "the fill stays the accent",
            VelvetColorScheme.Default.accent.toArgb(),
            colorBesideLeftEdge("play", dx = 10).toArgb(),
        )
    }

    @Test
    fun theLabelOnScarletIsScarletsOwnDeepInk() {
        show(accent = Accent.Scarlet) { Buttons(tint = null) }
        focus("play")
        val label = Color(0xFF520400)
        assertEquals(label, VelvetColorScheme.Default.onAccentFocus)
        assertTrue("deep red words on Scarlet", inkPixels("play", label) > WORD_PIXELS)
        assertEquals("and none white", 0, inkPixels("play", Color.White))
    }

    @Test
    fun theLabelOnAzureIsAzuresOwnDeepInk() {
        show(accent = Accent.Azure) { Buttons(tint = null) }
        focus("play")
        val label = Color(0xFF0A3747)
        assertEquals(label, VelvetColorScheme.of(Paper.Ink, Accent.Azure).onAccentFocus)
        assertTrue("deep blue words on Azure", inkPixels("play", label) > WORD_PIXELS)
        assertEquals("and none near-black", 0, inkPixels("play", Color(0xFF0B0A09)))
    }

    @Test
    fun theLabelOnPapersAzureIsANearWhiteInItsHue() {
        show(Paper.Paper, Accent.Azure) { Buttons(tint = null) }
        focus("play")
        val label = Color(0xFFF1FAFE)
        assertEquals(label, VelvetColorScheme.of(Paper.Paper, Accent.Azure).onAccentFocus)
        assertTrue("near-white words on Paper's Azure", inkPixels("play", label) > WORD_PIXELS)
    }

    @Test
    fun aFocusedSegmentFillsWithTheAccentAndTheChosenOneKeepsItsTint() {
        show { TvSegmentedChoice(persistentListOf("All", "4K", "1080p"), 0, { chosen += it }) }
        // Focus coming into the segments lands on the chosen one; two presses take it to the last.
        focus("segment:2")
        press(Key.DirectionRight)
        press(Key.DirectionRight)
        compose.onNodeWithTag("segment:2").assertIsFocused()
        val scheme = VelvetColorScheme.Default
        assertEquals("focused", scheme.accent.toArgb(), colorBesideLeftEdge("segment:2", dx = 8).toArgb())
        assertClose("chosen", scheme.accentSoft, colorBesideLeftEdge("segment:0", dx = 8, scale = 1f))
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
                        look = raisedLook(VelvetColorScheme.Default, Color.Transparent, 12.dp),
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

    /**
     * The phone's segments grew for the thumb; the TV, where nothing is touched, keeps the TV mocks' (`tv-series`,
     * `tv-sources`): the small ones 32 dp tall with their segments 3 dp in, the page's 40 with theirs 4 in.
     */
    @Test
    fun theTvsSegmentsKeepTheMocksMeasures() {
        show {
            Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
                TvSegmentedChoice(
                    persistentListOf("All 6", "4K 3"),
                    0,
                    {},
                    Modifier.testTag("small"),
                    SegmentsSize.Small,
                )
                TvSegmentedChoice(persistentListOf("All", "Movies"), 0, {}, Modifier.testTag("regular"))
            }
        }
        for ((tag, height, inset) in listOf(Triple("small", 32f, 3f), Triple("regular", 40f, 4f))) {
            val choice = compose.onNodeWithTag(tag).getBoundsInRoot()
            val first = compose.onNode(hasTestTag("segment:0") and hasAnyAncestor(hasTestTag(tag))).getBoundsInRoot()
            assertEquals("$tag is as tall as the mock's", height, choice.height.value, DP)
            assertEquals(height - 2 * inset, first.height.value, DP)
            assertEquals(inset, (first.top - choice.top).value, DP)
            assertEquals(inset, (first.left - choice.left).value, DP)
        }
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

    private fun distance(expected: Color, actual: Color): Float =
        maxOf(abs(expected.red - actual.red), abs(expected.green - actual.green), abs(expected.blue - actual.blue))

    private fun assertClose(message: String, expected: Color, actual: Color) {
        assertTrue("$message: expected $expected, was $actual", distance(expected, actual) < COLOR_SLACK)
    }

    private companion object {
        val RUST = Color(0xFF9E482E)
        const val COLOR_SLACK = 0.05f
        const val DP = .5f

        /** A word's pixels are its ink to within this, past its anti-aliased edges. */
        const val INK_SLACK = 0.08f

        /** "Play" at 2x draws a few hundred pixels of solid ink; a few dozen is a clear yes. */
        const val WORD_PIXELS = 40
    }
}
