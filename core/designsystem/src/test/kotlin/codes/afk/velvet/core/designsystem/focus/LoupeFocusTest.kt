package codes.afk.velvet.core.designsystem.focus

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.preview.PreviewSurface
import codes.afk.velvet.core.designsystem.support.Pixels
import codes.afk.velvet.core.designsystem.support.RowHarness
import codes.afk.velvet.core.designsystem.support.TvScreenshotTest
import codes.afk.velvet.core.designsystem.support.centerPx
import codes.afk.velvet.core.designsystem.support.pixels
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.tv.TvCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Loupe: the row magnifies like a loupe over a contact sheet, measured on the pixels it draws. */
@OptIn(ExperimentalTestApi::class)
class LoupeFocusTest : RowHarness(LoupeFocusStyle) {
    private fun Pixels.cardRuns(index: Int): Pair<List<IntRange>, Int> {
        val (x, y) = node("card:$index").centerPx()
        val runs = runs(y)
        return runs to runs.indexOfFirst { x in it }
    }

    private fun Pixels.widthOf(index: Int): Float {
        val (runs, at) = cardRuns(index)
        return runs[at].let { (it.last - it.first + 1).toFloat() }
    }

    private fun Pixels.gapAfter(index: Int): Float {
        val (runs, at) = cardRuns(index)
        return (runs[at + 1].first - runs[at].last - 1).toFloat()
    }

    private fun Pixels.brightnessOf(index: Int): Float =
        node("card:$index").centerPx().let { (x, y) -> brightness(x, y) }

    @Test
    fun theFocusedCardGrowsSixteenPercentAndItsNeighboursEightAndTwoAndAHalf() {
        show()
        focus(3)
        val screen = pixels()
        assertEquals("focused", POSTER_PX * 1.16f, screen.widthOf(3), SLACK_PX)
        assertEquals("distance 1", POSTER_PX * 1.08f, screen.widthOf(4), SLACK_PX)
        assertEquals("distance 2", POSTER_PX * 1.025f, screen.widthOf(5), SLACK_PX)
        assertEquals("distance 3", POSTER_PX, screen.widthOf(6), SLACK_PX)
    }

    @Test
    fun aWideCardGrowsHalfAsMuch() {
        show(kind = CardKind.Wide, count = 6)
        focus(1)
        assertEquals("focused", WIDE_PX * 1.08f, pixels().widthOf(1), SLACK_PX)
        assertEquals("distance 1", WIDE_PX * 1.04f, pixels().widthOf(2), SLACK_PX)
    }

    @Test
    fun roomOpensAroundTheFocusedCard() {
        show()
        focus(3)
        val screen = pixels()
        // The gap is 28 px; margins of 30, 12 and 3 px open beside the cards, and what each card grows takes some back.
        assertEquals("focused to distance 1", 27.6f, screen.gapAfter(3), GAP_SLACK_PX)
        assertEquals("distance 1 to 2", 31.9f, screen.gapAfter(4), GAP_SLACK_PX)
        assertEquals("distance 2 to 3", 28.4f, screen.gapAfter(5), GAP_SLACK_PX)
        assertEquals("beyond", 28f, screen.gapAfter(6), GAP_SLACK_PX)
    }

    @Test
    fun cardsBeyondTheNeighboursDimToSixtyTwoPercent() {
        show()
        focus(3)
        val screen = pixels()
        listOf(3, 4, 5).forEach { assertEquals("card $it", CARD_GREY.red, screen.brightnessOf(it), BRIGHTNESS_SLACK) }
        listOf(6, 7, 8).forEach {
            assertEquals("card $it", CARD_GREY.red * 0.62f, screen.brightnessOf(it), BRIGHTNESS_SLACK)
        }
    }

    @Test
    fun theLoupeFollowsTheArrowKeys() {
        show()
        focus(3)
        pressAndSettle(Key.DirectionRight)
        val screen = pixels()
        assertEquals("arrived", POSTER_PX * 1.16f, screen.widthOf(4), SLACK_PX)
        assertEquals("ahead", POSTER_PX * 1.08f, screen.widthOf(5), SLACK_PX)
        assertEquals("distance 2", CARD_GREY.red, screen.brightnessOf(6), BRIGHTNESS_SLACK)
        assertEquals("beyond", CARD_GREY.red * 0.62f, screen.brightnessOf(8), BRIGHTNESS_SLACK)
    }

    @Test
    fun movingFocusOutOfTheRowClosesTheLoupe() {
        show()
        focus(3)
        pressAndSettle(Key.DirectionDown)
        val screen = pixels()
        listOf(3, 4, 5, 6).forEach { assertEquals("card $it width", POSTER_PX, screen.widthOf(it), SLACK_PX) }
        listOf(3, 4, 5, 6).forEach { assertEquals("gap after $it", 28f, screen.gapAfter(it), GAP_SLACK_PX) }
        listOf(3, 6, 8).forEach {
            assertEquals("card $it lit", CARD_GREY.red, screen.brightnessOf(it), BRIGHTNESS_SLACK)
        }
    }

    @Test
    fun theFocusedCardCastsATintedShadowBelowItAndNoOtherCardDoes() {
        show()
        focus(3)
        val (x, bottom) =
            node("card:3").fetchSemanticsNode().boundsInRoot.let { it.center.x.toInt() to it.bottom.toInt() }
        // The card grows 8% of its height beyond its bottom; the shadow falls below that.
        val below = bottom + SHADOW_PROBE_PX
        val shadow = pixels().brightness(x, below)
        assertTrue("a soft shadow below the focused card ($shadow)", shadow in 0.05f..0.45f)
        val otherX = node("card:6").fetchSemanticsNode().boundsInRoot.center.x.toInt()
        assertEquals("none below a far card", 0f, pixels().brightness(otherX, below), 0.01f)
        pressAndSettle(Key.DirectionDown)
        assertEquals("none once focus has left", 0f, pixels().brightness(x, below), 0.01f)
    }

    private companion object {
        const val POSTER_PX = 212f
        const val WIDE_PX = 400f
        const val SLACK_PX = 4f
        const val GAP_SLACK_PX = 3f
        const val BRIGHTNESS_SLACK = 0.03f
        const val SHADOW_PROBE_PX = 40
    }
}

/** A card that is not in a row (a grid cell) grows 16% when focused and draws no neighbours differently. */
@OptIn(ExperimentalTestApi::class)
class LoupeStandaloneCardTest : TvScreenshotTest() {
    @Test
    fun aCardOutsideARowGrowsSixteenPercentAndTheOthersStayLit() {
        compose.setContent {
            PreviewSurface(FormFactor.Tv, focusStyle = LoupeFocusStyle) {
                Row(Modifier.padding(48.dp), horizontalArrangement = Arrangement.spacedBy(40.dp)) {
                    repeat(3) { index ->
                        TvCard(
                            artwork = ColorPainter(GREY),
                            contentDescription = "Cell $index",
                            onClick = {},
                            modifier = Modifier.testTag("cell:$index"),
                        )
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Cell 1").requestFocus()
        compose.waitForIdle()
        val screen = pixels()
        val (x, y) = compose.onNodeWithTag("cell:1").centerPx()
        assertEquals("grows", 212f * 1.16f, screen.runWidth(x, y, GREY).toFloat(), 4f)
        val (x0, y0) = compose.onNodeWithTag("cell:0").centerPx()
        assertEquals("others lit", GREY.red, screen.brightness(x0, y0), 0.03f)
    }

    private companion object {
        val GREY = Color(0xFF909090)
    }
}
