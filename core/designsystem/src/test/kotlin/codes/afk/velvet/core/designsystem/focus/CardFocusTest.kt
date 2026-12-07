package codes.afk.velvet.core.designsystem.focus

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.preview.PaperSurface
import codes.afk.velvet.core.designsystem.theme.Accent
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.Paper
import codes.afk.velvet.core.designsystem.theme.VelvetColorScheme
import codes.afk.velvet.core.designsystem.tv.TvButton
import codes.afk.velvet.core.designsystem.tv.TvCard
import codes.afk.velvet.core.testing.Pixels
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.core.testing.centerPx
import codes.afk.velvet.core.testing.pixels
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The one card focus (ADR 0020), measured on what the screen shows: the focused card grows to 1.08, its art takes a 3
 * dp ring in the viewer's accent, and nothing else dims. Focus moves with D-pad key events. The cards are flat grey, so
 * a card's edges and brightness are easy to find.
 */
@OptIn(ExperimentalTestApi::class)
class CardFocusTest : TvScreenshotTest() {
    private var compositionsOfCard = 0
    private var showSecondCard by mutableStateOf(true)

    @Composable
    private fun Cards(kind: CardKind = CardKind.Poster) {
        val artwork = remember { ColorPainter(CARD_GREY) }
        Column(Modifier.padding(HEADROOM), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                repeat(3) { index ->
                    if (index != 1 || showSecondCard) {
                        TvCard(
                            artwork = artwork,
                            contentDescription = "Card $index",
                            onClick = {},
                            modifier = Modifier.testTag("card:$index"),
                            kind = kind,
                        ) {
                            if (index == 1) SideEffect { compositionsOfCard++ }
                        }
                    }
                }
            }
            TvButton("Streams", onClick = {}, modifier = Modifier.testTag("button"))
        }
    }

    private fun show(kind: CardKind = CardKind.Poster, accent: Accent = Accent.Scarlet) {
        compose.setContent { PaperSurface(FormFactor.Tv, Paper.Ink, accent) { Cards(kind) } }
        compose.waitForIdle()
    }

    private fun focus(description: String) {
        compose.onNodeWithContentDescription(description).requestFocus()
        compose.waitForIdle()
    }

    private fun Pixels.widthOf(tag: String): Float =
        compose.onNodeWithTag(tag).centerPx().let { (x, y) -> runWidth(x, y, CARD_GREY).toFloat() }

    private fun Pixels.brightnessOf(tag: String): Float =
        compose.onNodeWithTag(tag).centerPx().let { (x, y) -> brightness(x, y) }

    /** The colour just outside the left edge of card [tag]'s grown art, in the middle of its ring. */
    private fun Pixels.ringOf(tag: String): Color =
        compose.onNodeWithTag(tag).centerPx().let { (x, y) ->
            color(x - widthOf(tag).toInt() / 2 - RING_PX / 2 - 1, y)
        }

    @Test
    fun withNothingFocusedEveryCardIsAtItsOwnSizeWithNoRing() {
        show()
        val screen = pixels()
        (0..2).forEach { index ->
            assertNear("card $index width", POSTER_WIDTH_PX, screen.widthOf("card:$index"), WIDTH_SLACK_PX)
            assertNear("card $index brightness", CARD_GREY.red, screen.brightnessOf("card:$index"), BRIGHTNESS_SLACK)
        }
    }

    @Test
    fun theFocusedPosterGrowsEightPercentAndNothingElseDims() {
        show()
        focus("Card 1")
        val screen = pixels()
        assertNear("focused width", POSTER_WIDTH_PX * 1.08f, screen.widthOf("card:1"), WIDTH_SLACK_PX)
        (0..2).forEach { index ->
            assertNear("card $index brightness", CARD_GREY.red, screen.brightnessOf("card:$index"), BRIGHTNESS_SLACK)
        }
    }

    @Test
    fun aWideCardGrowsAsMuch() {
        show(CardKind.Wide)
        focus("Card 1")
        assertNear("focused width", WIDE_WIDTH_PX * 1.08f, pixels().widthOf("card:1"), WIDTH_SLACK_PX)
    }

    @Test
    fun theFocusedArtTakesARingInTheAccent() {
        show(accent = Accent.Scarlet)
        focus("Card 1")
        assertClose("the ring", VelvetColorScheme.of(Paper.Ink, Accent.Scarlet).accent, pixels().ringOf("card:1"))
    }

    @Test
    fun theRingFollowsTheViewersAccent() {
        show(accent = Accent.Azure)
        focus("Card 1")
        assertClose("the ring", VelvetColorScheme.of(Paper.Ink, Accent.Azure).accent, pixels().ringOf("card:1"))
    }

    @Test
    fun theArrowKeysMoveTheFocusFromCardToCard() {
        show()
        focus("Card 0")
        compose.onRoot().performKeyInput { pressKey(Key.DirectionRight) }
        compose.waitForIdle()
        val screen = pixels()
        assertNear("left behind", POSTER_WIDTH_PX, screen.widthOf("card:0"), WIDTH_SLACK_PX)
        assertNear("arrived", POSTER_WIDTH_PX * 1.08f, screen.widthOf("card:1"), WIDTH_SLACK_PX)
    }

    @Test
    fun movingFocusToAButtonReturnsEveryCardToItsSize() {
        show()
        focus("Card 1")
        compose.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
        compose.waitForIdle()
        val screen = pixels()
        (0..2).forEach { index ->
            assertNear("card $index width", POSTER_WIDTH_PX, screen.widthOf("card:$index"), WIDTH_SLACK_PX)
        }
    }

    @Test
    fun aFocusedCardThatLeavesTheScreenLeavesTheOthersAsTheyWere() {
        show()
        focus("Card 1")
        showSecondCard = false
        compose.waitForIdle()
        val screen = pixels()
        listOf(0, 2).forEach { index ->
            assertNear("card $index", CARD_GREY.red, screen.brightnessOf("card:$index"), BRIGHTNESS_SLACK)
            assertNear("card $index width", POSTER_WIDTH_PX, screen.widthOf("card:$index"), WIDTH_SLACK_PX)
        }
    }

    @Test
    fun movingFocusRecomposesNothing() {
        show()
        val before = compositionsOfCard
        focus("Card 0")
        compose.onRoot().performKeyInput { pressKey(Key.DirectionRight) }
        compose.waitForIdle()
        compose.onRoot().performKeyInput { pressKey(Key.DirectionRight) }
        compose.waitForIdle()
        compose.onRoot().performKeyInput { pressKey(Key.DirectionLeft) }
        compose.waitForIdle()
        assertTrue("the card was composed", before > 0)
        assertEquals("the card's content is only composed once", before, compositionsOfCard)
    }

    @Test
    fun theFocusedCardIsDrawnAboveItsNeighbours() {
        show()
        focus("Card 1")
        // The ring stands over the gap; the neighbour's own pixels must not cover the grown card or its ring.
        val (x, y) = compose.onNodeWithTag("card:1").centerPx()
        val rightOfRing = x + (POSTER_WIDTH_PX * 1.08f).toInt() / 2 + RING_PX / 2
        assertClose("the ring, over the gap", VelvetColorScheme.Default.accent, pixels().color(rightOfRing, y))
    }

    private fun assertNear(message: String, expected: Float, actual: Float, tolerance: Float) =
        assertEquals(message, expected, actual, tolerance)

    private fun assertClose(message: String, expected: Color, actual: Color) {
        val distance =
            maxOf(abs(expected.red - actual.red), abs(expected.green - actual.green), abs(expected.blue - actual.blue))
        assertTrue("$message: expected $expected, was $actual", distance < COLOR_SLACK)
    }

    private fun abs(value: Float) = kotlin.math.abs(value)

    private companion object {
        val CARD_GREY = Color(0xFFC0C0C0)

        /** 112 dp and 200 dp cards (the TV Home mock's tile and still) at 2x. */
        const val POSTER_WIDTH_PX = 224f
        const val WIDE_WIDTH_PX = 400f
        const val WIDTH_SLACK_PX = 6f
        const val BRIGHTNESS_SLACK = 0.03f
        const val COLOR_SLACK = 0.06f

        /** The ring is 3 dp, at 2x. */
        const val RING_PX = 6
        val HEADROOM = 48.dp
    }
}
