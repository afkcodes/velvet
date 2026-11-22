package codes.afk.velvet.core.designsystem.focus

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import codes.afk.velvet.core.designsystem.support.RowHarness
import codes.afk.velvet.core.designsystem.support.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The prototype's motion check, on Loupe's real frames: the margins and the scroll are one glide, so every card, with
 * its growth, goes straight to where it ends up (the prototype once overshot by 42 px and settled at 780 ms).
 */
@OptIn(ExperimentalTestApi::class)
class LoupeMotionTest : RowHarness(LoupeFocusStyle) {
    private fun assertStraight(track: Track, what: String) {
        assertEquals("$what reversals", 0, track.reversals())
        assertEquals("$what overshoot", 0f, track.overshoot(), Track.ROUNDING_PX)
        assertTrue("$what settles at ${track.settledAtMillis()} ms", track.settledAtMillis() <= SETTLE_MILLIS)
        assertEquals("$what late movement", 0f, track.largestStepAfter(SETTLE_MILLIS), Track.ROUNDING_PX)
    }

    @Test
    fun everyCardGoesStraightToWhereItEndsUpAfterARightPress() {
        show()
        focus(3)
        val tracks = record(FRAMES, 3, 4, 5, 6, 7, measure = ::markerX) { press(Key.DirectionRight) }
        tracks.forEachIndexed { i, track -> assertStraight(track, "card ${i + 3}") }
    }

    @Test
    fun everyCardGoesStraightToWhereItEndsUpAfterALeftPress() {
        show()
        focus(5)
        val tracks = record(FRAMES, 4, 5, 6, 7, 8, measure = ::markerX) { press(Key.DirectionLeft) }
        tracks.forEachIndexed { i, track -> assertStraight(track, "card ${i + 4}") }
    }

    @Test
    fun theLoupeOpensWithoutSlidingWhenFocusReturnsToTheRow() {
        show()
        focus(3)
        pressAndSettle(Key.DirectionDown)
        val tracks = record(FRAMES, 3, 4, 5, 6, measure = ::markerX) { press(Key.DirectionUp) }
        tracks.forEachIndexed { i, track -> assertStraight(track, "card ${i + 3}") }
    }

    @Test
    fun theEndOfTheRowGlidesAsStraightAsTheMiddle() {
        show(count = 8)
        focus(5)
        val tracks = record(FRAMES, 5, 6, 7, measure = ::markerX) { press(Key.DirectionRight) }
        tracks.forEachIndexed { i, track -> assertStraight(track, "card ${i + 5}") }
    }

    private companion object {
        const val FRAMES = 40
        const val SETTLE_MILLIS = 450
    }
}
