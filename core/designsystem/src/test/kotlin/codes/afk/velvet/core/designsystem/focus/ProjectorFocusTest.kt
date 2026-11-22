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
import codes.afk.velvet.core.designsystem.preview.PreviewSurface
import codes.afk.velvet.core.designsystem.support.Pixels
import codes.afk.velvet.core.designsystem.support.TvScreenshotTest
import codes.afk.velvet.core.designsystem.support.centerPx
import codes.afk.velvet.core.designsystem.support.pixels
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.tv.TvCard
import codes.afk.velvet.core.designsystem.tv.TvPillButton
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Focus moves with D-pad key events, and what is measured is what the screen shows: how wide a card is and how bright.
 * The cards are flat grey, so a dimmed card is 42% of it, and a card's edges are easy to find.
 */
@OptIn(ExperimentalTestApi::class)
class ProjectorFocusTest : TvScreenshotTest() {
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
            TvPillButton("Streams", onClick = {}, modifier = Modifier.testTag("button"))
        }
    }

    private fun show(kind: CardKind = CardKind.Poster) {
        compose.setContent { PreviewSurface(FormFactor.Tv) { Cards(kind) } }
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

    @Test
    fun withNothingFocusedEveryCardIsLitAtItsOwnSize() {
        show()
        val screen = pixels()
        (0..2).forEach { index ->
            assertNear("card $index width", POSTER_WIDTH_PX, screen.widthOf("card:$index"), WIDTH_SLACK_PX)
            assertNear("card $index brightness", CARD_GREY.red, screen.brightnessOf("card:$index"), BRIGHTNESS_SLACK)
        }
    }

    @Test
    fun theFocusedPosterGrowsTwelvePercentAndTheOthersDimToFortyTwoPercent() {
        show()
        focus("Card 1")
        val screen = pixels()
        assertNear("focused width", POSTER_WIDTH_PX * 1.12f, screen.widthOf("card:1"), WIDTH_SLACK_PX)
        assertNear("focused brightness", CARD_GREY.red, screen.brightnessOf("card:1"), BRIGHTNESS_SLACK)
        listOf(0, 2).forEach { index ->
            assertNear("card $index", CARD_GREY.red * 0.42f, screen.brightnessOf("card:$index"), BRIGHTNESS_SLACK)
        }
    }

    @Test
    fun aWideCardGrowsHalfAsMuch() {
        show(CardKind.Wide)
        focus("Card 1")
        assertNear("focused width", WIDE_WIDTH_PX * 1.06f, pixels().widthOf("card:1"), WIDTH_SLACK_PX)
    }

    @Test
    fun theArrowKeysMoveTheLightFromCardToCard() {
        show()
        focus("Card 0")
        compose.onRoot().performKeyInput { pressKey(Key.DirectionRight) }
        compose.waitForIdle()
        val screen = pixels()
        assertNear("left behind", CARD_GREY.red * 0.42f, screen.brightnessOf("card:0"), BRIGHTNESS_SLACK)
        assertNear("arrived", CARD_GREY.red, screen.brightnessOf("card:1"), BRIGHTNESS_SLACK)
        assertNear("arrived width", POSTER_WIDTH_PX * 1.12f, screen.widthOf("card:1"), WIDTH_SLACK_PX)
        assertNear("still dim", CARD_GREY.red * 0.42f, screen.brightnessOf("card:2"), BRIGHTNESS_SLACK)
    }

    @Test
    fun movingFocusToAButtonLightsEveryCardAgain() {
        show()
        focus("Card 1")
        compose.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
        compose.waitForIdle()
        val screen = pixels()
        (0..2).forEach { index ->
            assertNear("card $index", CARD_GREY.red, screen.brightnessOf("card:$index"), BRIGHTNESS_SLACK)
            assertNear("card $index width", POSTER_WIDTH_PX, screen.widthOf("card:$index"), WIDTH_SLACK_PX)
        }
    }

    @Test
    fun aFocusedCardThatLeavesTheScreenDoesNotLeaveTheOthersDimmed() {
        show()
        focus("Card 1")
        showSecondCard = false
        compose.waitForIdle()
        val screen = pixels()
        listOf(0, 2).forEach { index ->
            assertNear("card $index", CARD_GREY.red, screen.brightnessOf("card:$index"), BRIGHTNESS_SLACK)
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
        // The halo spills over the gap and onto the neighbours; the neighbour's own pixels, though, must not cover it.
        val (x, y) = compose.onNodeWithTag("card:2").centerPx()
        val leftEdgeOfNeighbour = x - POSTER_WIDTH_PX.toInt() / 2 + 2
        val brightness = pixels().brightness(leftEdgeOfNeighbour, y)
        assertTrue(
            "light from the focused card reaches the next card ($brightness)",
            brightness > CARD_GREY.red * 0.42f + 0.02f,
        )
    }

    private fun assertNear(message: String, expected: Float, actual: Float, tolerance: Float) =
        assertEquals(message, expected, actual, tolerance)

    private companion object {
        val CARD_GREY = Color(0xFFC0C0C0)

        /** 106 dp and 200 dp cards at 2x. */
        const val POSTER_WIDTH_PX = 212f
        const val WIDE_WIDTH_PX = 400f
        const val WIDTH_SLACK_PX = 6f
        const val BRIGHTNESS_SLACK = 0.03f
        val HEADROOM = 48.dp
    }
}
