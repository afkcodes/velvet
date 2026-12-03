package codes.afk.velvet.feature.player

import codes.afk.velvet.core.model.PictureFit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A pinch's math: how far it goes, where the fingers have the picture, and what letting go settles on. */
class PinchTest {
    @Test
    fun `the picture is as large as the fingers make it, from either end`() {
        // Fill is 1.25 times Fit. From Fit, fingers 1.125 times as far apart are half way; from Fill, .9 times.
        assertEquals(0f, pinchProgress(start = 0f, spread = 1f, travel = 1.25f), DELTA)
        assertEquals(.5f, pinchProgress(start = 0f, spread = 1.125f, travel = 1.25f), DELTA)
        assertEquals(1f, pinchProgress(start = 0f, spread = 1.25f, travel = 1.25f), DELTA)
        assertEquals(1f, pinchProgress(start = 1f, spread = 1f, travel = 1.25f), DELTA)
        assertEquals(.5f, pinchProgress(start = 1f, spread = .9f, travel = 1.25f), DELTA)
        assertEquals(0f, pinchProgress(start = 1f, spread = .8f, travel = 1.25f), DELTA)
        // Taken again half way through settling, it goes on from there.
        assertEquals(.5f, pinchProgress(start = .5f, spread = 1f, travel = 1.25f), DELTA)
    }

    @Test
    fun `it never goes past Fit or Fill`() {
        assertEquals(1f, pinchProgress(start = 0f, spread = 3f, travel = 1.25f), 0f)
        assertEquals(0f, pinchProgress(start = 1f, spread = .1f, travel = 1.25f), 0f)
    }

    @Test
    fun `let go of slowly it settles on the nearer`() {
        assertEquals(PictureFit.Fit, pinchSettlesOn(progress = .49f, speed = 0f))
        assertEquals(PictureFit.Fill, pinchSettlesOn(progress = .5f, speed = 0f))
        assertEquals(PictureFit.Fit, pinchSettlesOn(progress = .1f, speed = .49f))
        assertEquals(PictureFit.Fill, pinchSettlesOn(progress = .9f, speed = -.49f))
    }

    @Test
    fun `let go of fast it settles the way the fingers were going`() {
        assertEquals(PictureFit.Fill, pinchSettlesOn(progress = .05f, speed = .5f))
        assertEquals(PictureFit.Fit, pinchSettlesOn(progress = .95f, speed = -.5f))
    }

    @Test
    fun `the fingers' speed is handed on as the picture's`() {
        // From Fit, fingers spreading at a quarter of their first distance a second take the whole way in one second.
        assertEquals(1f, pinchVelocity(start = 0f, spreadPerSecond = .25f, travel = 1.25f), DELTA)
        // From Fill the picture is 1.25 as large, and so goes that much faster under the same fingers.
        assertEquals(-1.25f, pinchVelocity(start = 1f, spreadPerSecond = -.25f, travel = 1.25f), DELTA)
    }

    @Test
    fun `there is nowhere to pinch to unless Fill is larger, and a picture nearly its size takes a real pinch`() {
        assertNull(pinchTravel(1f))
        assertNull(pinchTravel(.9f))
        assertNull(pinchTravel(1.005f))
        assertEquals(1.25f, checkNotNull(pinchTravel(1.25f)), 0f)
        assertEquals(1.15f, checkNotNull(pinchTravel(1.076f)), 0f)
    }

    @Test
    fun `half way is passed going either way, and not by staying on a side`() {
        assertTrue(passesSnap(from = .4f, to = .6f))
        assertTrue(passesSnap(from = .6f, to = .4f))
        assertFalse(passesSnap(from = .1f, to = .4f))
        assertFalse(passesSnap(from = .5f, to = 1f))
    }

    private companion object {
        const val DELTA = .001f
    }
}
