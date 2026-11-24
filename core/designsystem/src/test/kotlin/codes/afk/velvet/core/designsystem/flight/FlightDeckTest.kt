package codes.afk.velvet.core.designsystem.flight

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A card's picture flying into a hero on the frame clock: both ends hidden while it flies, the card's own drawing in
 * the hero's bed cropped as the hero crops it, turning on its way into the hero's look, so that it lands as exactly
 * what the hero draws and goes in one frame; going home, the reverse. Nothing composed for a frame of it. What is not
 * there flies nothing; an end that keeps its place is never hidden.
 */
class FlightDeckTest : FlightDeckTestBase() {
    @Test
    fun `a card's picture flies into the hero, hiding both while it flies, and goes in one frame as it lands`() {
        val card = FlightEnd(8.dp, flies = true)
        show(card)
        fly(card, hero)
        frames(TAKE_OFF_FRAMES)
        assertTrue("in the air", flights.flying)
        assertTrue("the card is hidden", card.hidden)
        assertTrue("the hero is hidden", hero.hidden)

        var frame = 0
        while (flights.flying && frame < MOST_FRAMES) {
            frames(1)
            frame++
            assertEquals("never a fade over the hero", 1f, flights.deck.bedAlpha(bed))
        }
        assertFalse("landed", flights.flying)
        assertFalse("the hero is shown in the step it lands", hero.hidden)
        assertFalse("the card is back on its own page", card.hidden)
        assertTrue("on the spring's time: $frame frames", frame * FRAME_MS in LANDS_FROM_MS..LANDS_BY_MS)
    }

    @Test
    fun `it lands as the hero's look, so landing changes no pixel of the hero`() {
        val card = FlightEnd(8.dp, flies = true)
        show(card)
        fly(card, hero)
        frames(TAKE_OFF_FRAMES)
        val (before, after) = landing()
        assertEquals("pixels of the hero that change as it lands", 0, before.differences(after, 0f, HERO_DP.toFloat()))
    }

    @Test
    fun `the flyer is the card's picture as it leaves and turns into the hero's look on its way`() {
        val card = FlightEnd(8.dp, flies = true)
        show(card)
        fly(card, hero)
        frames(TAKE_OFF_FRAMES)
        val early = screen().at(CARD_X + CARD_W / 2, CARD_Y + CARD_H / 2)
        assertTrue("the card's red, just leaving: $early", early.isRed())
        rule.mainClock.advanceTimeBy(NEARLY_THERE_MS)
        val late = screen().at(HERO_MIDDLE_X, HERO_MIDDLE_Y)
        assertTrue("mostly the hero's look by now: $late", late.blue > late.red + .2f)
    }

    @Test
    fun `once over the hero the flyer is drawn on every frame, its corner's spring going past none included`() {
        val card = FlightEnd(8.dp, flies = true)
        show(card)
        fly(card, hero)
        var over = false
        var frame = 0
        while ((flights.flying || frame < TAKE_OFF_FRAMES) && frame < MOST_FRAMES) {
            rule.mainClock.advanceTimeByFrame()
            val middle = screen().at(HERO_MIDDLE_X, HERO_MIDDLE_Y)
            val drawn = middle != Color.Black
            assertTrue("frame $frame: the flyer is gone from over the hero", drawn || !over)
            over = over || drawn
            frame++
        }
        assertTrue(over)
    }

    @Test
    fun `going home its first frame is the hero as it stood, and it lands as the card, pixel for pixel`() {
        val card = FlightEnd(8.dp, flies = true)
        show(card)
        val standing = screen()
        rule.runOnIdle { flights.deck.fly(FlightPlan(hero, card)) }
        var first: PixelMap? = null
        repeat(TAKE_OFF_FRAMES) {
            rule.mainClock.advanceTimeByFrame()
            val now = screen()
            if (flights.flying && first == null) first = now
        }
        val leaving = checkNotNull(first) { "it took off" }
        assertEquals(
            "pixels of the hero changed as it took off",
            0,
            standing.differences(leaving, 0f, HERO_DP.toFloat()),
        )
        val (before, after) = landing()
        assertFalse(card.hidden)
        assertTrue(after.at(CARD_X + CARD_W / 2, CARD_Y + CARD_H / 2).isRed())
        assertEquals("pixels of the card changed as it landed", 0, before.differences(after, CARD_Y, CARD_Y + CARD_H))
    }

    @Test
    fun `a look baked after take-off grows in on the way, and it still lands as the hero in one frame`() {
        val card = FlightEnd(8.dp, flies = true)
        show(card, lookLater = true)
        fly(card, hero)
        frames(TAKE_OFF_FRAMES + 1)
        assertTrue("it flies without waiting for the look", flights.flying)
        frames(LATE_LOOK_FRAMES)
        rule.runOnIdle { look.value = baked }
        frames(1)
        val (before, after) = landing()
        assertEquals(0, before.differences(after, 0f, HERO_DP.toFloat()))
    }

    @Test
    fun `a landing holds over a hero whose look is not baked, grows it in where it rests, then goes`() {
        val card = FlightEnd(8.dp, flies = true)
        show(card, lookLater = true)
        fly(card, hero)
        frames(TAKE_OFF_FRAMES)
        repeat((LANDED_MS / FRAME_MS).toInt()) { frames(1) }
        assertTrue("still over the hero", flights.flying)
        assertTrue("the hero is not shown yet", hero.hidden)

        rule.runOnIdle { look.value = baked }
        val (before, after) = landing()
        assertFalse(hero.hidden)
        assertEquals(0, before.differences(after, 0f, HERO_DP.toFloat()))
    }

    @Test
    fun `a hero that never gets a look is shown under the flyer, which fades over it`() {
        val card = FlightEnd(8.dp, flies = true)
        show(card, lookLater = true)
        fly(card, hero)
        frames(TAKE_OFF_FRAMES)
        rule.mainClock.advanceTimeBy(LANDED_MS)
        assertTrue("waiting for the look", flights.flying)
        var faded = false
        var frame = 0
        while (flights.flying && frame < MOST_FRAMES) {
            rule.mainClock.advanceTimeByFrame()
            if (flights.deck.bedAlpha(bed) < 1f) faded = !hero.hidden
            frame++
        }
        assertFalse(flights.flying)
        assertTrue("the flyer faded over the hero, shown under it", faded)
    }

    @Test
    fun `the hero is hidden from the moment a flight to it is asked for`() {
        val card = FlightEnd(8.dp, flies = true)
        show(card)
        fly(card, hero)
        assertTrue("before the card has even recorded", hero.hidden)
    }

    @Test
    fun `nothing composes while it flies`() {
        val card = FlightEnd(8.dp, flies = true)
        show(card)
        fly(card, hero)
        frames(TAKE_OFF_FRAMES)
        val before = compositions
        rule.mainClock.advanceTimeBy(LANDED_MS + HANDED_OVER_MS)
        assertFalse(flights.flying)
        assertEquals(before, compositions)
    }

    @Test
    fun `a picture that keeps its place is never hidden`() {
        val ground = FlightEnd(0.dp, keepsPlace = true, flies = true)
        show(ground)
        fly(ground, hero)
        frames(TAKE_OFF_FRAMES)
        assertTrue(flights.flying)
        assertFalse(ground.hidden)
        assertTrue(hero.hidden)
    }

    @Test
    fun `under reduced motion nothing flies`() {
        val card = FlightEnd(8.dp, flies = true)
        show(card)
        rule.runOnIdle { flights.enabled = false }
        fly(card, hero)
        frames(TAKE_OFF_FRAMES)
        assertFalse(flights.flying)
        assertFalse(card.hidden)
        assertFalse(hero.hidden)
    }

    @Test
    fun `an end that is not there flies nothing`() {
        val card = FlightEnd(8.dp, flies = true)
        show(card)
        fly(FlightEnd(8.dp, flies = true), hero)
        frames(TAKE_OFF_FRAMES)
        assertFalse(flights.flying)
        assertFalse(hero.hidden)
    }

    @Test
    fun `a finger on the page lands everything where it stands`() {
        val card = FlightEnd(8.dp, flies = true)
        show(card)
        fly(card, hero)
        frames(TAKE_OFF_FRAMES)
        rule.runOnIdle { flights.landNow() }
        assertFalse(flights.flying)
        assertFalse(card.hidden)
        assertFalse(hero.hidden)
    }

    @Test
    fun `going home it lands where the card is when its list has scrolled under it`() {
        val card = FlightEnd(8.dp, flies = true)
        show(card)
        fly(hero, card)
        frames(TAKE_OFF_FRAMES)
        assertTrue("in the air", flights.flying)
        rule.runOnIdle { scrolled.floatValue = SCROLL_DP }
        val (before, after) = landing()
        val top = CARD_Y - SCROLL_DP
        assertTrue("the card is where the list put it", after.at(CARD_X + CARD_W / 2, top + CARD_H / 2).isRed())
        assertEquals("pixels of the card changed as it landed", 0, before.differences(after, top, top + CARD_H))
    }

    @Test
    fun `a scroll alone redraws a flyer that waits for its page, and it stays on the card`() {
        val card = FlightEnd(8.dp, flies = true)
        show(card)
        val holding = mutableStateOf(true)
        fly(hero, card) { holding.value }
        repeat((LANDED_MS / FRAME_MS).toInt()) { frames(1) }
        assertTrue("waiting, in the air", flights.flying)
        assertTrue("on the card", screen().at(CARD_X + CARD_W / 2, CARD_Y + CARD_H / 2).isRed())
        rule.runOnIdle { scrolled.floatValue = SCROLL_DP }
        frames(1)
        val now = screen()
        assertTrue("on the card where it is now", now.at(CARD_X + CARD_W / 2, CARD_Y - SCROLL_DP + CARD_H / 2).isRed())
        assertFalse("not where the card was", now.at(CARD_X + CARD_W / 2, CARD_Y + CARD_H - 4f).isRed())
        rule.runOnIdle { holding.value = false }
        landing()
        assertFalse(flights.flying)
    }

    @Test
    fun `going home it lands where the card is when a row above it changed height`() {
        val card = FlightEnd(8.dp, flies = true)
        show(card)
        fly(hero, card)
        frames(TAKE_OFF_FRAMES)
        rule.runOnIdle { inserted.floatValue = INSERT_DP }
        val (before, after) = landing()
        val top = CARD_Y + INSERT_DP
        assertTrue("the card is where the page put it", after.at(CARD_X + CARD_W / 2, top + CARD_H / 2).isRed())
        assertEquals("pixels of the card changed as it landed", 0, before.differences(after, top, top + CARD_H))
    }

    @Test
    fun `a card that its list disposes mid-flight lands the flight at once, ends shown`() {
        val card = FlightEnd(8.dp, flies = true)
        show(card)
        fly(hero, card)
        frames(TAKE_OFF_FRAMES)
        assertTrue("in the air", flights.flying)
        rule.runOnIdle { cardThere.value = false }
        frames(2)
        assertFalse("landed at once", flights.flying)
        assertFalse(hero.hidden)
        assertFalse(card.hidden)
    }

    @Test
    fun `with nothing moving the flight lands on the card it left, as before`() {
        val card = FlightEnd(8.dp, flies = true)
        show(card)
        fly(hero, card)
        frames(TAKE_OFF_FRAMES)
        val (before, after) = landing()
        assertEquals(0, before.differences(after, CARD_Y, CARD_Y + CARD_H))
    }

    private fun Color.isRed(): Boolean = red > .8f && blue < .2f
}

private const val SCROLL_DP = 30f
private const val INSERT_DP = 40f
