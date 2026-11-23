package codes.afk.velvet.core.navigation.stage

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.navigationevent.NavigationEvent
import codes.afk.velvet.core.navigation.stage.FlightHarness.Companion.CARD_HEIGHT
import codes.afk.velvet.core.navigation.stage.FlightHarness.Companion.CARD_WIDTH
import codes.afk.velvet.core.testing.PhoneScreenshotTest
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The card tapped and the title page it opens, on the stage (ADR 0016): the card's picture lifts and flies into the
 * hero, hidden at home while it flies, and hands over to the hero as it lands; Back, by key or swipe, flies it home to
 * the very card; a card that has gone or stands out of view means a plain pop; under reduced motion nothing flies. The
 * clock is by hand and every frame is drawn, so the stills are frames of the flight.
 */
class StageFlightTest : PhoneScreenshotTest() {
    private val harness = FlightHarness()

    private val flying: Boolean
        get() = harness.stage.flights.flying

    private fun start(reduced: Boolean = false) {
        compose.setContent { harness.Content(reduced = reduced) }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
    }

    /**
     * [count] frames, each drawn: a card records its picture as the screen draws it, which Robolectric does on capture.
     */
    private fun frames(count: Int) =
        repeat(count) {
            compose.mainClock.advanceTimeByFrame()
            compose.onRoot().captureToImage()
        }

    private fun settle() {
        frames(SETTLE_FRAMES)
        compose.mainClock.advanceTimeBy(SETTLED_MS)
    }

    private fun open() {
        compose.onNodeWithTag("card").performClick()
        compose.waitForIdle()
    }

    private fun back() {
        compose.runOnIdle { harness.stacks.goBack() }
        compose.waitForIdle()
    }

    /** The colour at [at] dp on the screen. */
    private fun colourAt(at: Offset): Color {
        val map = compose.onRoot().captureToImage().toPixelMap()
        val density = compose.density.density
        return map[(at.x * density).toInt(), (at.y * density).toInt()]
    }

    private fun screen(): PixelMap = compose.onRoot().captureToImage().toPixelMap()

    /** How many pixels of [map] and this differ from [top] to [bottom] dp, the whole width. */
    private fun PixelMap.differences(map: PixelMap, top: Float, bottom: Float): Int {
        val density = compose.density.density
        var differ = 0
        for (y in (top * density).toInt() until (bottom * density).toInt()) {
            for (x in 0 until width) if (this[x, y] != map[x, y]) differ++
        }
        return differ
    }

    /** The middle of the card where it stands now, in dp. */
    private fun cardMiddle(): Offset {
        val bounds = compose.onNodeWithTag("card", useUnmergedTree = true).getBoundsInRoot()
        return Offset(bounds.left.value + CARD_WIDTH / 2f, bounds.top.value + CARD_HEIGHT / 2f)
    }

    private val heroMiddle = Offset(HERO_MIDDLE_X, HERO_MIDDLE_Y)

    @Test
    fun `a card tapped flies into the title page's hero, hidden at home, turning into the hero's look`() {
        start()
        open()
        frames(EARLY_FRAMES)
        assertTrue("in the air", flying)
        capture("phone-flight-push-early")

        frames(LATE_FRAMES)
        assertTrue(flying)
        val coming = colourAt(heroMiddle)
        assertTrue("coming down in the hero, mostly its look by now: $coming", coming.blue > coming.red)
        assertFalse("the card is hidden where it stood, now the flyer has left it", colourAt(cardMiddle()).isWarm())
        capture("phone-flight-push-late")

        settle()
        assertFalse("landed", flying)
        assertTrue("the hero shows its own look", colourAt(heroMiddle).isCool())
    }

    @Test
    fun `it lands as the title page's hero, so the landing changes no pixel of the hero`() {
        start()
        open()
        frames(EARLY_FRAMES)
        assertTrue(flying)
        var before = screen()
        var after = before
        var frame = 0
        while (flying && frame < MOST_FRAMES) {
            compose.mainClock.advanceTimeByFrame()
            val now = screen()
            if (flying) before = now else after = now
            frame++
        }
        assertFalse("landed", flying)
        assertEquals(
            "pixels of the hero that change as it lands",
            0,
            before.differences(after, HERO_TOP_DP, HERO_FOOT_DP),
        )
    }

    @Test
    fun `back flies the picture home to the very card, hidden until it lands`() {
        start()
        open()
        settle()
        back()
        frames(EARLY_FRAMES)
        assertTrue("on its way home", flying)
        capture("phone-flight-back-mid")
        assertFalse("the card is hidden until it lands", colourAt(cardMiddle()).isWarm())

        settle()
        assertFalse(flying)
        assertTrue("the card is shown again", colourAt(cardMiddle()).isWarm())
    }

    @Test
    fun `a back swipe flies it home from where the finger let the page go`() {
        start()
        open()
        settle()
        swipe(toDp = SWIPE_DP)
        assertFalse("the finger has the page: nothing is in the air", flying)
        compose.runOnIdle { harness.back.backCompleted() }
        compose.waitForIdle()
        frames(EARLY_FRAMES)
        assertTrue(flying)
        settle()
        assertFalse(flying)
        assertTrue(colourAt(cardMiddle()).isWarm())
    }

    @Test
    fun `a card no longer composed means the page pops without a flight`() {
        start()
        open()
        settle()
        compose.runOnIdle { harness.showsCard = false }
        compose.waitForIdle()
        back()
        frames(EARLY_FRAMES)
        assertFalse(flying)
    }

    @Test
    fun `a hero scrolled off its page means the page pops without a flight`() {
        start()
        open()
        settle()
        compose.runOnIdle { runBlocking { harness.titleScroll.scrollTo(SCROLLED_PX) } }
        compose.waitForIdle()
        frames(1)
        back()
        frames(EARLY_FRAMES)
        assertFalse(flying)
    }

    @Test
    fun `under reduced motion nothing flies and the hero is simply there`() {
        start(reduced = true)
        open()
        frames(EARLY_FRAMES)
        assertFalse(flying)
        assertTrue(colourAt(heroMiddle).isCool())
    }

    /** A back gesture from the left edge, the finger moving to [toDp] over a few frames. */
    private fun swipe(toDp: Float) {
        val density = compose.density.density
        compose.runOnIdle { harness.back.backStarted(event(0f, 0L)) }
        for (i in 1..SWIPE_FRAMES) {
            compose.runOnIdle { harness.back.backProgressed(event(toDp * i / SWIPE_FRAMES * density, i * FRAME_MS)) }
            compose.mainClock.advanceTimeByFrame()
        }
    }

    private fun event(x: Float, at: Long) =
        NavigationEvent(
            touchX = x,
            touchY = 0f,
            progress = 0f,
            swipeEdge = NavigationEvent.EDGE_LEFT,
            frameTimeMillis = at,
        )

    private fun Color.isWarm(): Boolean = red > .7f && blue < .35f

    private fun Color.isCool(): Boolean = blue > .55f && red < .3f

    private companion object {
        /** The page waits for a frame on time, finds the hero, and the card records: it is in the air by now. */
        const val EARLY_FRAMES = 10
        const val LATE_FRAMES = 8
        const val SETTLE_FRAMES = 4
        const val SETTLED_MS = 1_500L
        const val HERO_MIDDLE_X = 206f
        const val HERO_MIDDLE_Y = 200f

        /** The whole of the hero, the words that stand on it included. */
        const val HERO_TOP_DP = 0f
        const val HERO_FOOT_DP = FlightHarness.HERO_HEIGHT
        const val MOST_FRAMES = 200

        /** Past the hero's 560 dp at the phone's 3x, and its 40 dp in view. */
        const val SCROLLED_PX = 2_000
        const val SWIPE_DP = 220f
        const val SWIPE_FRAMES = 12
        const val FRAME_MS = 16L
    }
}
