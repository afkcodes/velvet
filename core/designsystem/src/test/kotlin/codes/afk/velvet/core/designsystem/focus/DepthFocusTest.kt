package codes.afk.velvet.core.designsystem.focus

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import codes.afk.velvet.core.designsystem.support.RowHarness
import codes.afk.velvet.core.testing.Pixels
import codes.afk.velvet.core.testing.pixels
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Depth: the focused card swings in from the direction you moved, and settles at `1 + 0.1k`. Measured on the pixels:
 * how tall a card is near its left and right edges says which side is nearer the viewer.
 */
@OptIn(ExperimentalTestApi::class)
class DepthFocusTest : RowHarness(DepthFocusStyle) {
    private fun bounds(index: Int): Rect = node("card:$index").fetchSemanticsNode().boundsInRoot

    /**
     * Height of the card near its right edge divided by its height near its left edge: below 1 when the right is
     * further.
     */
    private fun Pixels.rightToLeft(index: Int): Float {
        val box = bounds(index)
        val y = box.center.y.toInt()
        val left = columnHeight((box.left + box.width * NEAR_EDGE).toInt(), y)
        val right = columnHeight((box.right - box.width * NEAR_EDGE).toInt(), y)
        return right.toFloat() / left
    }

    /** Width of the card near its bottom edge divided by its width near its top edge. */
    private fun Pixels.bottomToTop(index: Int): Float {
        val box = bounds(index)
        val x = box.center.x.toInt()
        fun widthAt(y: Int) = runs(y).first { x in it }.let { it.last - it.first + 1 }
        return widthAt((box.bottom - box.height * NEAR_EDGE).toInt()).toFloat() /
            widthAt((box.top + box.height * NEAR_EDGE).toInt())
    }

    private fun arriveByPressing(key: Key, from: Int, frames: Int = EARLY_FRAMES): Pixels {
        show()
        focus(from)
        compose.mainClock.autoAdvance = false
        press(key)
        repeat(frames) { compose.mainClock.advanceTimeBy(FRAME_MILLIS) }
        return pixels()
    }

    @Test
    fun aCardArrivingFromTheRightSwingsInWithItsRightEdgeFurtherAway() {
        val ratio = arriveByPressing(Key.DirectionRight, from = 3).rightToLeft(4)
        assertTrue("right edge further than left ($ratio)", ratio in 0.92f..0.985f)
    }

    @Test
    fun aCardArrivingFromTheLeftSwingsInWithItsLeftEdgeFurtherAway() {
        val ratio = arriveByPressing(Key.DirectionLeft, from = 5).rightToLeft(4)
        assertTrue("left edge further than right ($ratio)", ratio in 1.015f..1.09f)
    }

    @Test
    fun aCardArrivingFromBelowSwingsInWithItsTopEdgeFurtherAway() {
        show()
        focus(3)
        pressAndSettle(Key.DirectionDown)
        compose.mainClock.autoAdvance = false
        press(Key.DirectionUp)
        repeat(EARLY_FRAMES) { compose.mainClock.advanceTimeBy(FRAME_MILLIS) }
        val ratio = pixels().bottomToTop(3)
        assertTrue("top edge further than bottom ($ratio)", ratio > 1.01f)
    }

    @Test
    fun aFocusThatDidNotComeFromTheDpadArrivesFlat() {
        show()
        compose.mainClock.autoAdvance = false
        requestFocus(0)
        repeat(EARLY_FRAMES) { compose.mainClock.advanceTimeBy(FRAME_MILLIS) }
        assertEquals("not tilted", 1f, pixels().rightToLeft(0), 0.03f)
    }

    @Test
    fun theCardSettlesToOnePointOneTimesItsSizeFlatAndOthersDimToSeventyPercent() {
        show()
        focus(3)
        pressAndSettle(Key.DirectionRight)
        val screen = pixels()
        val box = bounds(4)
        val y = box.center.y.toInt()
        val width = screen.runs(y).first { box.center.x.toInt() in it }.let { it.last - it.first + 1 }
        assertEquals("settled width", POSTER_PX * 1.10f, width.toFloat(), 4f)
        assertEquals("flat", 1f, screen.rightToLeft(4), 0.03f)
        assertEquals("others dim", CARD_GREY.red * 0.70f, screen.brightness(bounds(6).center.x.toInt(), y), 0.03f)
    }

    @Test
    fun aWideCardGrowsHalfAsMuch() {
        show(kind = CardKind.Wide, count = 6)
        focus(1)
        val box = bounds(1)
        val y = box.center.y.toInt()
        val width = pixels().runs(y).first { box.center.x.toInt() in it }.let { it.last - it.first + 1 }
        assertEquals("settled width", 440f * 1.05f, width.toFloat(), 4f)
    }

    @Test
    fun movingFocusToTheButtonLightsEveryCardAgain() {
        show()
        focus(3)
        pressAndSettle(Key.DirectionDown)
        val screen = pixels()
        val y = bounds(3).center.y.toInt()
        listOf(3, 4, 5).forEach {
            assertEquals("card $it", CARD_GREY.red, screen.brightness(bounds(it).center.x.toInt(), y), 0.03f)
        }
    }

    /**
     * Measures card 4 once after it arrived from the left (a press to the right) and once after it arrived from the
     * right, with the same card pinned in the same place both times.
     */
    private fun <T> arrivingFromBothSides(withLogo: Boolean = false, measure: () -> T): Pair<T, T> {
        show(withLogo = withLogo)
        focus(3)
        pressAndSettle(Key.DirectionRight)
        val fromLeft = measure()
        pressAndSettle(Key.DirectionRight)
        pressAndSettle(Key.DirectionLeft)
        return fromLeft to measure()
    }

    @Test
    fun theShadowFallsAwayFromTheDirectionOfTravel() {
        val (fromLeft, fromRight) = arrivingFromBothSides { shadowBalance() }
        assertTrue("moving right throws the shadow left ($fromLeft)", fromLeft < -SHADOW_LEAN)
        assertTrue("moving left throws the shadow right ($fromRight)", fromRight > SHADOW_LEAN)
    }

    /**
     * Brightness under the card's left quarter minus under its right quarter: negative where the black shadow is on the
     * left.
     */
    private fun shadowBalance(): Float {
        val box = bounds(4)
        val screen = pixels()
        val y = (box.bottom + SHADOW_PROBE_PX).toInt()
        return screen.brightness((box.left + box.width * NEAR_EDGE).toInt(), y) -
            screen.brightness((box.right - box.width * NEAR_EDGE).toInt(), y)
    }

    @Test
    fun theSpecularSweepFadesToAQuarterAndLeansTowardsTheTravel() {
        show()
        focus(3)
        compose.mainClock.autoAdvance = false
        press(Key.DirectionRight)
        repeat(EARLY_FRAMES) { compose.mainClock.advanceTimeBy(FRAME_MILLIS) }
        val early = specularLean(4)
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        val late = specularLean(4)
        assertTrue("a bright sheen on the near side at first ($early)", early > 0.03f)
        assertTrue("it fades but stays ($late)", late in 0.005f..early * 0.6f)
    }

    /** Brightness near the card's left edge minus near its right edge, where the sheen starts and ends. */
    private fun specularLean(index: Int): Float {
        val box = bounds(index)
        val screen = pixels()
        val y = box.center.y.toInt()
        return screen.brightness((box.left + box.width * SHEEN_EDGE).toInt(), y) -
            screen.brightness((box.right - box.width * SHEEN_EDGE).toInt(), y)
    }

    @Test
    fun theLogoFloatsForwardAndSideways() {
        val (fromLeft, fromRight) =
            arrivingFromBothSides(withLogo = true) { node("logo:4").fetchSemanticsNode().boundsInRoot.center }
        // Twelve px at 1080p each way: 24 px apart.
        assertEquals("the logo leans with the travel", 24f, fromLeft.x - fromRight.x, 4f)
        assertEquals("and floats up by the same amount in both", 0f, fromLeft.y - fromRight.y, 2f)
    }

    @Test
    fun theLogoGrowsEightPercentMoreThanTheCard() {
        show(withLogo = true)
        val rest = node("logo:0").fetchSemanticsNode().boundsInRoot.width
        focus(0)
        val grown = node("logo:0").fetchSemanticsNode().boundsInRoot.width
        assertEquals("the logo grows 8% on its own", 1.08f, grown / rest, 0.02f)
    }

    @Test
    fun theSwingReachesItsFinalSizeThroughThePeakByEightHundredMilliseconds() {
        show()
        compose.mainClock.autoAdvance = false
        requestFocus(0)
        val widths = mutableListOf<Float>()
        repeat(SWING_FRAMES) {
            compose.mainClock.advanceTimeBy(FRAME_MILLIS)
            widths += widthOfCard(0)
        }
        val final = widths.last()
        assertEquals("final size", POSTER_PX * 1.10f, final, 2f)
        val settled = (widths.indexOfLast { kotlin.math.abs(it - final) > 1.5f } + 1) * FRAME_MILLIS
        assertTrue("settled at $settled ms", settled <= 850)
        assertTrue(
            "it is still moving at 300 ms (${widths[18]} against $final)",
            kotlin.math.abs(widths[18] - final) > 1.5f,
        )
        assertTrue("it grows past its final size on the way (${widths.max()})", widths.max() > final + 1.5f)
    }

    private fun widthOfCard(index: Int): Float {
        val box = bounds(index)
        return pixels()
            .runs(box.center.y.toInt())
            .first { box.center.x.toInt() in it }
            .let { (it.last - it.first + 1).toFloat() }
    }

    private companion object {
        const val POSTER_PX = 212f
        const val FRAME_MILLIS = 16L
        const val EARLY_FRAMES = 1
        const val SWING_FRAMES = 60
        const val NEAR_EDGE = 0.06f
        const val SHEEN_EDGE = 0.1f
        const val SHADOW_LEAN = 0.01f
        const val SHADOW_PROBE_PX = 30f
    }
}
