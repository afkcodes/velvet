package codes.afk.velvet.core.designsystem.flight

import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The geometry of a cover flight: a card's picture cropped into a hero as the hero's `Image` crops it, what of it shows
 * at each end, how far along it is, how much of the hero's look it shows, and the shares its shadows take.
 */
class FlightMathTest {
    /** The title page's hero on the POCO, and how it anchors its art (`object-position: 50% 30%`). */
    private val hero = Rect(0f, 0f, 393f, 560f)
    private val anchor = BiasAlignment(0f, -.4f)

    @Test
    fun `a poster fills the hero's width and is cropped top and foot, more off the foot`() {
        val picture = croppedPicture(hero, aspect = 2f / 3f, bias = anchor)
        assertEquals(0f, picture.left, .01f)
        assertEquals(393f, picture.width, .01f)
        assertEquals(589.5f, picture.height, .01f)
        // 29.5 dp too tall, cut 30 % above and 70 % below, as `50% 30%` puts it.
        assertEquals(-8.85f, picture.top, .01f)
        assertEquals(580.65f, picture.bottom, .01f)
    }

    @Test
    fun `a still fills the hero's height and is cropped either side, evenly`() {
        val picture = croppedPicture(hero, aspect = 16f / 9f, bias = anchor)
        assertEquals(0f, picture.top, .01f)
        assertEquals(560f, picture.height, .01f)
        assertEquals(995.56f, picture.width, .01f)
        assertEquals(-301.28f, picture.left, .01f)
        assertEquals(hero.center.x, picture.center.x, .01f)
    }

    @Test
    fun `a tile and the hero cut from one backdrop at one place show the same picture, the hero a little more`() {
        val tile = Rect(16f, 600f, 144f, 792f)
        val backdrop = 16f / 9f
        val atTile = croppedPicture(tile, backdrop, anchor)
        val atHero = croppedPicture(hero, backdrop, anchor)
        val tileShows = windowOf(tile, atTile)
        val heroShows = windowOf(hero, atHero)
        assertEquals("both are the middle of the backdrop", tileShows.center.x, heroShows.center.x, 1e-4f)
        assertEquals("the whole of its height on both", 1f, tileShows.height, 1e-4f)
        assertEquals(1f, heroShows.height, 1e-4f)
        assertEquals(.375f, tileShows.width, 1e-3f)
        assertEquals(.395f, heroShows.width, 1e-3f)
    }

    @Test
    fun `a picture of the hero's own shape is the hero, wherever the hero stands`() {
        val moved = hero.translate(-118f, 40f)
        val picture = croppedPicture(moved, aspect = moved.width / moved.height, bias = BiasAlignment(1f, 1f))
        assertEquals(moved.left, picture.left, .01f)
        assertEquals(moved.top, picture.top, .01f)
        assertEquals(moved.right, picture.right, .01f)
        assertEquals(moved.bottom, picture.bottom, .01f)
    }

    @Test
    fun `an alignment at an edge keeps that edge of the picture`() {
        val start = croppedPicture(hero, 16f / 9f, Alignment.CenterStart as BiasAlignment)
        assertEquals(0f, start.left, .01f)
        val bottom = croppedPicture(hero, 2f / 3f, Alignment.BottomCenter as BiasAlignment)
        assertEquals(560f, bottom.bottom, .01f)
    }

    @Test
    fun `what shows of a picture is the box in shares of it, and all of it where the box is the picture`() {
        val picture = croppedPicture(hero, 2f / 3f, anchor)
        val window = windowOf(hero, picture)
        assertEquals(0f, window.left, 1e-4f)
        assertEquals(1f, window.right, 1e-4f)
        assertEquals(.01501f, window.top, 1e-4f)
        assertEquals(.96498f, window.bottom, 1e-4f)
        assertEquals(WHOLE_PICTURE, windowOf(hero, hero))
        assertEquals(WHOLE_PICTURE, windowOf(hero, Rect.Zero))
    }

    @Test
    fun `a flyer is as far along as it has come of the whole way, and there when it has nowhere to go`() {
        val card = Rect(16f, 640f, 144f, 832f)
        assertEquals(0f, progressOf(moved = 0f, left = flyerDistance(card, hero)), 0f)
        assertEquals(.25f, progressOf(moved = 100f, left = 300f), 1e-6f)
        assertEquals(1f, progressOf(moved = 0f, left = 0f), 0f)
        assertEquals(656f, flyerDistance(card, hero), 0f)
    }

    @Test
    fun `a look baked before take-off is none of the flyer at the card, all of it at the hero, and grows on its way`() {
        assertEquals("the card, as it leaves", 0f, lookShare(p = 0f, from = 0f, toHero = true), 0f)
        assertEquals(.4f, lookShare(p = .4f, from = 0f, toHero = true), 1e-6f)
        assertEquals("the hero's look, whole, as it lands", 1f, lookShare(p = 1f, from = 0f, toHero = true), 0f)
        assertEquals("never past it on a spring's overshoot", 1f, lookShare(p = 1.3f, from = 0f, toHero = true), 0f)
    }

    @Test
    fun `a look baked late grows in over the rest of the way from wherever the flyer is, and is whole as it lands`() {
        assertEquals("nothing of it before it came", 0f, lookShare(p = .2f, from = -1f, toHero = true), 0f)
        assertEquals("none at the frame it came", 0f, lookShare(p = .3f, from = .3f, toHero = true), 0f)
        assertEquals("half, half way through the rest", .5f, lookShare(p = .65f, from = .3f, toHero = true), 1e-6f)
        assertEquals(1f, lookShare(p = 1f, from = .3f, toHero = true), 0f)
        assertEquals("come only as it landed: none on the way", 0f, lookShare(p = 1f, from = 1f, toHero = true), 0f)
    }

    @Test
    fun `going home the flyer leaves as the hero's look and comes down as the card`() {
        assertEquals("the hero's look, whole, as it leaves", 1f, lookShare(p = 0f, from = 0f, toHero = false), 0f)
        assertEquals(.75f, lookShare(p = .25f, from = 0f, toHero = false), 1e-6f)
        assertEquals("the card, whole, as it lands", 0f, lookShare(p = 1f, from = 0f, toHero = false), 0f)
        assertEquals(
            "a hero with no look as it left: the card all the way",
            0f,
            lookShare(.1f, .1f, toHero = false),
            0f,
        )
    }

    @Test
    fun `leaving the card, its shade and logo are gone a third of the way, eased, so no ghost of them follows`() {
        assertEquals("all of them as it leaves", 1f, overlayShare(p = 0f, fromCard = true), 0f)
        val early = overlayShare(p = .1f, fromCard = true)
        assertTrue("going fast at first, as an ease out does: $early", early < 1f - .1f / .35f)
        assertEquals("gone by 35 % of the way", 0f, overlayShare(p = .35f, fromCard = true), 1e-6f)
        assertEquals(0f, overlayShare(p = .8f, fromCard = true), 0f)
    }

    @Test
    fun `coming home to the card, its shade and logo come in from two thirds of the way and are whole as it lands`() {
        assertEquals("none before 65 %", 0f, overlayShare(p = .5f, fromCard = false), 0f)
        assertEquals(0f, overlayShare(p = .65f, fromCard = false), 1e-6f)
        val halfway = overlayShare(p = .825f, fromCard = false)
        assertTrue("on their way in: $halfway", halfway > 0f && halfway < 1f)
        assertEquals("whole as it lands, so the card takes over in one frame", 1f, overlayShare(1f, false), 0f)
    }

    @Test
    fun `a corner is never more than half the box`() {
        assertEquals(22f, cornerOf(22f, shorter = 352f), 0f)
        assertEquals(10f, cornerOf(22f, shorter = 20f), 0f)
        assertEquals(0f, cornerOf(0f, shorter = 352f), 0f)
    }

    @Test
    fun `a pop flies back only to what stands on the stage`() {
        val margin = 40f
        assertTrue(inPage(Rect(16f, 640f, 144f, 832f), 393f, 873f, margin))
        assertFalse("scrolled off the top", inPage(Rect(16f, -200f, 144f, 30f), 393f, 873f, margin))
        assertFalse("under the foot", inPage(Rect(16f, 840f, 144f, 1032f), 393f, 873f, margin))
        assertFalse("scrolled off the side", inPage(Rect(-200f, 640f, -10f, 832f), 393f, 873f, margin))
    }

    @Test
    fun `an end's shadow is all there at the end and gone a fade's length away, and two near ends share one`() {
        assertEquals(1f, endShadowShare(0f, 48f), 0f)
        assertEquals(.5f, endShadowShare(24f, 48f), 1e-6f)
        assertEquals(0f, endShadowShare(60f, 48f), 0f)
        assertEquals(.6f, sharedShadowShare(.6f, .3f), 1e-6f)
        assertEquals(.5f, sharedShadowShare(.8f, .8f), 1e-6f)
    }
}
