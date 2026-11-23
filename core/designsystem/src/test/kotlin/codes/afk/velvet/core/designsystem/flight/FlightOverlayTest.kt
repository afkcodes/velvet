package codes.afk.velvet.core.designsystem.flight

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What stands on a card's picture (its foot shade, its logo) flies with it but on a shorter curve: leaving the card it
 * is whole in the first frame and gone a third of the way, so no ghost of the logo follows the picture up; coming home
 * it comes in late and is whole in the frame the card takes over.
 */
class FlightOverlayTest : FlightDeckTestBase() {
    /** Whether any pixel of the screen is the card's green band, faded or whole. */
    private fun PixelMap.hasGreen(): Boolean {
        for (y in 0 until height step 2) {
            for (x in 0 until width step 2) if (this[x, y].isGreen()) return true
        }
        return false
    }

    private fun Color.isGreen(): Boolean = green > red + .15f && green > blue + .15f

    /**
     * Every frame of a flight, drawn, from the first in the air to the last: whether the band shows in each. Landed,
     * the card is back on its own page here, beside the hero, so only the flight is looked at.
     */
    private fun bandInFlight(): List<Boolean> {
        val frames = mutableListOf<Boolean>()
        var frame = 0
        while ((flights.flying || frames.isEmpty()) && frame < MOST_FRAMES) {
            rule.mainClock.advanceTimeByFrame()
            val now = screen()
            if (flights.flying) frames += now.hasGreen()
            frame++
        }
        return frames
    }

    @Test
    fun `leaving the card, its overlay is whole as it takes off and gone well before the picture is`() {
        val card = FlightEnd(8.dp, flies = true)
        show(card, overlay = true)
        assertTrue("the card's band, standing", screen().hasGreen())
        fly(card, hero)
        val band = bandInFlight()
        assertTrue("the band leaves with the flyer, whole at first", band.first())
        val gone = band.indexOfFirst { !it }
        assertTrue("gone a few frames in, not at the end: frame $gone of ${band.size}", gone in 1 until band.size / 2)
        assertTrue("and it does not come back", band.drop(gone).none { it })
    }

    @Test
    fun `coming home, the overlay is whole in the frame the card takes over, so the card changes no pixel`() {
        val card = FlightEnd(8.dp, flies = true)
        show(card, overlay = true)
        val standing = screen()
        fly(hero, card)
        frames(TAKE_OFF_FRAMES)
        assertTrue("on its way home", flights.flying)
        assertFalse("none of the band as it leaves the hero", screen().hasGreen())
        val (before, after) = landing()
        assertTrue(before.hasGreen())
        assertEquals("pixels of the card changed as it landed", 0, before.differences(after, CARD_Y, CARD_Y + CARD_H))
        assertEquals("the card as it stood", 0, standing.differences(after, CARD_Y, CARD_Y + CARD_H))
    }
}
