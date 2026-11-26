package codes.afk.velvet.feature.player

import org.junit.Assert.assertEquals
import org.junit.Test

class GesturesTest {
    @Test
    fun `the left half of the screen is the left and the right half the right`() {
        assertEquals(ScreenSide.Left, sideOf(x = 0f, width = 2000f))
        assertEquals(ScreenSide.Left, sideOf(x = 999f, width = 2000f))
        assertEquals(ScreenSide.Right, sideOf(x = 1000f, width = 2000f))
        assertEquals(ScreenSide.Right, sideOf(x = 1999f, width = 2000f))
    }

    @Test
    fun `a double tap seeks ten seconds back on the left and ten forward on the right`() {
        assertEquals(-10_000L, seekDeltaMs(ScreenSide.Left))
        assertEquals(10_000L, seekDeltaMs(ScreenSide.Right))
    }

    @Test
    fun `swiping up raises the level and swiping down lowers it`() {
        assertEquals(0.6f, levelAfterDrag(start = 0.5f, dragPx = -80f, heightPx = 1000f), 0.001f)
        assertEquals(0.4f, levelAfterDrag(start = 0.5f, dragPx = 80f, heightPx = 1000f), 0.001f)
    }

    @Test
    fun `a swipe across four fifths of the height covers the whole range`() {
        assertEquals(1f, levelAfterDrag(start = 0f, dragPx = -800f, heightPx = 1000f), 0.001f)
        assertEquals(0f, levelAfterDrag(start = 1f, dragPx = 800f, heightPx = 1000f), 0.001f)
    }

    @Test
    fun `the level never leaves zero to one`() {
        assertEquals(1f, levelAfterDrag(start = 0.9f, dragPx = -900f, heightPx = 1000f), 0f)
        assertEquals(0f, levelAfterDrag(start = 0.1f, dragPx = 900f, heightPx = 1000f), 0f)
    }

    @Test
    fun `a drag is measured from where the level was when it started, not step by step`() {
        val start = 0.5f
        assertEquals(levelAfterDrag(start, -160f, 1000f), levelAfterDrag(start, -160f, 1000f), 0f)
        assertEquals(0.7f, levelAfterDrag(start, -160f, 1000f), 0.001f)
    }

    @Test
    fun `a position on the scrub bar is a fraction of its width, held inside it`() {
        assertEquals(0.25f, fractionAt(x = 100f, width = 400f), 0.001f)
        assertEquals(0f, fractionAt(x = -20f, width = 400f), 0f)
        assertEquals(1f, fractionAt(x = 500f, width = 400f), 0f)
        assertEquals(0f, fractionAt(x = 10f, width = 0f), 0f)
    }

    @Test
    fun `a fraction of the bar is the same fraction of the video, or nothing while its length is unknown`() {
        assertEquals(50_000L, scrubPositionMs(0.5f, 100_000L))
        assertEquals(0L, scrubPositionMs(0.5f, null))
    }

    @Test
    fun `repeated double taps on one side add up and a tap on the other side starts over`() {
        val first = nextSeekHint(null, ScreenSide.Right)
        assertEquals(GestureUi.Seek(ScreenSide.Right, 10), first)

        val second = nextSeekHint(first, ScreenSide.Right)
        assertEquals(GestureUi.Seek(ScreenSide.Right, 20), second)
        assertEquals(GestureUi.Seek(ScreenSide.Right, 30), nextSeekHint(second, ScreenSide.Right))

        assertEquals(GestureUi.Seek(ScreenSide.Left, 10), nextSeekHint(second, ScreenSide.Left))
    }

    @Test
    fun `a level indicator is not a jump, so a tap after it starts a new one`() {
        val level = GestureUi.Level(LevelKind.Volume, 40)

        assertEquals(GestureUi.Seek(ScreenSide.Left, 10), nextSeekHint(level, ScreenSide.Left))
    }

    @Test
    fun `a swipe changes the brightness along the left edge, the volume along the right edge, and nothing between`() {
        assertEquals(LevelKind.Brightness, levelKindAt(x = 10f, width = 1000f))
        assertEquals(LevelKind.Brightness, levelKindAt(x = 299f, width = 1000f))
        assertEquals(null, levelKindAt(x = 500f, width = 1000f))
        assertEquals(LevelKind.Volume, levelKindAt(x = 701f, width = 1000f))
        assertEquals(LevelKind.Volume, levelKindAt(x = 990f, width = 1000f))
    }

    @Test
    fun `a swipe that starts where Android's back gesture starts is left to the system`() {
        val edges = { x: Float -> levelKindAt(x = x, width = 1000f, backEdgeLeft = 40f, backEdgeRight = 40f) }

        assertEquals(null, edges(20f))
        assertEquals(LevelKind.Brightness, edges(41f))
        assertEquals(LevelKind.Volume, edges(959f))
        assertEquals(null, edges(980f))
    }

    @Test
    fun `the percentage shown for a level is whole`() {
        assertEquals(70, percentOf(0.7f))
        assertEquals(0, percentOf(0f))
        assertEquals(100, percentOf(1f))
    }
}
