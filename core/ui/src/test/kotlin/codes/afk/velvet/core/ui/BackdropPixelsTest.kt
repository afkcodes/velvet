package codes.afk.velvet.core.ui

import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * How large a TV's backdrops are made, decided in one place for TV Home's baked backdrop and the title page's art: the
 * size they are drawn at on a capable device; on a lean one (the Sony, a Fire TV Stick) at most 1280 x 720 of a 1080p
 * screen, and the title page's smaller art in proportion.
 */
class BackdropPixelsTest {
    private val tv = IntSize(1920, 1080)

    @Test
    fun aDeviceIsLeanBelowAndroid12On32BitsOrLowOnMemory() {
        assertTrue("the Sony: Android 9, 32-bit", isLean(sdk = 28, has64BitAbi = false, lowRam = false))
        assertTrue("Android 11, 64-bit", isLean(sdk = 30, has64BitAbi = true, lowRam = false))
        assertTrue("Android 14, 32-bit only", isLean(sdk = 34, has64BitAbi = false, lowRam = false))
        assertTrue("low on memory", isLean(sdk = 34, has64BitAbi = true, lowRam = true))
        assertFalse("the POCO: Android 15, 64-bit", isLean(sdk = 35, has64BitAbi = true, lowRam = false))
    }

    @Test
    fun aCapableDeviceMakesABackdropAtTheSizeItIsDrawn() {
        assertEquals(tv, backdropPixels(tv, tv, lean = false))
        assertEquals(IntSize(1520, 940), backdropPixels(IntSize(1520, 940), tv, lean = false))
    }

    @Test
    fun aLeanTvMakesHomesBackdropAt720pAndTheTitlePagesArtInProportion() {
        assertEquals(IntSize(1280, 720), backdropPixels(tv, tv, lean = true))
        // The title page's art, 760 x 470 dp at 2x: two thirds each way, as Home's.
        assertEquals(IntSize(1013, 627), backdropPixels(IntSize(1520, 940), tv, lean = true))
    }

    @Test
    fun aScreenAlready720pOrSmallerIsLeftAsItIs() {
        val small = IntSize(1280, 720)
        assertEquals(small, backdropPixels(small, small, lean = true))
        assertEquals(IntSize(960, 540), backdropPixels(IntSize(960, 540), IntSize(960, 540), lean = true))
    }

    @Test
    fun a4kScreenIsMadeAt720pToo() {
        assertEquals(IntSize(1280, 720), backdropPixels(IntSize(3840, 2160), IntSize(3840, 2160), lean = true))
    }
}
