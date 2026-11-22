package codes.afk.velvet.core.designsystem.focus

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import codes.afk.velvet.core.designsystem.support.RowHarness
import codes.afk.velvet.core.designsystem.support.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What a row does when focus moves, in every focus style: each press is one glide on one curve, cards and scroll in
 * step, with no reversal, no overshoot and no late movement (the jump that once made Loupe settle at 780 ms); focus is
 * remembered and never trapped; and moving focus recomposes no card.
 */
@OptIn(ExperimentalTestApi::class)
abstract class RowMotionTest(style: FocusStyle) : RowHarness(style) {
    private fun assertOneGlide(track: Track, what: String) {
        assertEquals("$what reversals", 0, track.reversals())
        assertEquals("$what overshoot", 0f, track.overshoot(), Track.ROUNDING_PX)
        assertTrue("$what settles at ${track.settledAtMillis()} ms", track.settledAtMillis() <= SETTLE_MILLIS)
        assertEquals("$what late movement", 0f, track.largestStepAfter(SETTLE_MILLIS), Track.ROUNDING_PX)
    }

    @Test
    fun aPressToTheRightIsOneGlideThatPinsTheNewCardToTheStart() {
        show()
        focus(0)
        val tracks = record(frames = FRAMES, 1, 2, 3) { press(Key.DirectionRight) }
        tracks.forEachIndexed { i, track -> assertOneGlide(track, "card ${i + 1}") }
        assertEquals("the focused card is pinned to the edge", EDGE_PX, tracks[0].end, Track.ROUNDING_PX)
        assertTrue("it travelled a card's width or more (${tracks[0].start})", tracks[0].start - tracks[0].end >= 200f)
    }

    @Test
    fun aPressToTheLeftIsOneGlideThatPinsTheNewCardToTheStart() {
        show()
        focus(4)
        val tracks = record(frames = FRAMES, 3, 4, 5) { press(Key.DirectionLeft) }
        tracks.forEachIndexed { i, track -> assertOneGlide(track, "card ${i + 3}") }
        assertEquals("the focused card is pinned to the edge", EDGE_PX, tracks[0].end, Track.ROUNDING_PX)
    }

    @Test
    fun pressesInQuickSuccessNeverMakeTheRowTurnBack() {
        show()
        focus(0)
        compose.mainClock.autoAdvance = false
        val before = leftOf(4)
        val samples = mutableListOf(before)
        repeat(3) {
            press(Key.DirectionRight)
            repeat(3) {
                compose.mainClock.advanceTimeBy(Track.FRAME_MILLIS.toLong())
                samples += leftOf(4)
            }
        }
        repeat(FRAMES) {
            compose.mainClock.advanceTimeBy(Track.FRAME_MILLIS.toLong())
            samples += leftOf(4)
        }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        val track = Track(samples)
        assertEquals("reversals", 0, track.reversals())
        assertEquals("overshoot", 0f, track.overshoot(), Track.ROUNDING_PX)
        assertEquals("card 4 ends pinned: three cards on from where it began", EDGE_PX + EXTENT_PX, track.end, 2f)
    }

    @Test
    fun theRowStopsScrollingWhenItsLastCardIsInView() {
        show(count = 8)
        focus(7)
        val right = leftOf(7) + CARD_WIDTH_PX
        assertTrue("the last card is on screen, inside the edge ($right)", right <= SCREEN_PX - EDGE_PX)
        assertTrue("and the row did not scroll further than it had to (${leftOf(7)})", leftOf(7) > EDGE_PX + EXTENT_PX)
    }

    @Test
    fun aRowThatFitsOnTheScreenDoesNotScroll() {
        show(count = 3)
        focus(2)
        assertEquals("card 0 stays where it began", EDGE_PX, leftOf(0), Track.ROUNDING_PX)
    }

    @Test
    fun leavingARowAndComingBackLandsOnTheCardFocusLeft() {
        show()
        focus(0)
        repeat(3) { pressAndSettle(Key.DirectionRight) }
        pressAndSettle(Key.DirectionDown)
        node("button").assertIsFocused()
        pressAndSettle(Key.DirectionUp)
        assertFocused(3)
    }

    @Test
    fun aScreenCanPutFocusInTheRowAndItLandsOnTheFirstCardOrTheOneFocusLeft() {
        show()
        compose.runOnIdle { rowRequester.requestFocus() }
        compose.waitForIdle()
        assertFocused(0)
        repeat(3) { pressAndSettle(Key.DirectionRight) }
        pressAndSettle(Key.DirectionDown)
        node("button").assertIsFocused()
        compose.runOnIdle { rowRequester.requestFocus() }
        compose.waitForIdle()
        assertFocused(3)
    }

    @Test
    fun focusNeverGetsTrappedInARow() {
        show()
        focus(2)
        pressAndSettle(Key.DirectionDown)
        node("button").assertIsFocused()
        pressAndSettle(Key.DirectionUp)
        assertFocused(2)
        pressAndSettle(Key.DirectionLeft)
        pressAndSettle(Key.DirectionLeft)
        assertFocused(0)
    }

    @Test
    fun movingFocusRecomposesNoCard() {
        show()
        focus(3)
        val before = compositions.copyOf()
        pressAndSettle(Key.DirectionRight)
        pressAndSettle(Key.DirectionRight)
        pressAndSettle(Key.DirectionLeft)
        pressAndSettle(Key.DirectionDown)
        pressAndSettle(Key.DirectionUp)
        // Cards 5 to 8 are on screen the whole time; a lazy row composes the others as they come and go.
        for (index in 5..8) {
            assertTrue("card $index was composed", before[index] > 0)
            assertEquals("card $index is only composed once", before[index], compositions[index])
        }
    }

    private companion object {
        const val FRAMES = 40
        const val SETTLE_MILLIS = 450
        const val CARD_WIDTH_PX = 212f
        const val SCREEN_PX = 1920f
    }
}

class ProjectorRowTest : RowMotionTest(ProjectorFocusStyle)

class LoupeRowTest : RowMotionTest(LoupeFocusStyle)

class DepthRowTest : RowMotionTest(DepthFocusStyle)
