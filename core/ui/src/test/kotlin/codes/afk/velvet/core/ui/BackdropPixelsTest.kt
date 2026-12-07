package codes.afk.velvet.core.ui

import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * How a TV's backdrops are made, each decided in one place: whether they are baked with their shades (below Android 12,
 * for the look: no soft focus to match) and how large (by what the device can do: at most 1280 x 720 of a 1080p screen
 * on a device that runs 32-bit code only, is low on memory or has less than 2.5 GB, the drawn size otherwise), for TV
 * Home's backdrop and the title page's art alike.
 */
class BackdropPixelsTest {
    private val tv = IntSize(1920, 1080)

    /** What a device is, as the two decisions see it. */
    private data class Device(
        val sdk: Int,
        val has64BitAbi: Boolean,
        val memoryGb: Double,
        val lowRam: Boolean = false,
    ) {
        val baked: Boolean
            get() = bakesBackdrop(sdk)

        fun pixels(box: IntSize, screen: IntSize): IntSize =
            backdropPixels(box, screen, isLean(has64BitAbi, lowRam, (memoryGb * GB).toLong()))
    }

    @Test
    fun theSonyBakesHomesBackdropAt720p() {
        val sony = Device(sdk = 28, has64BitAbi = false, memoryGb = 1.9)
        assertTrue(sony.baked)
        assertEquals(IntSize(1280, 720), sony.pixels(tv, tv))
        // The title page's art, 760 x 470 dp at 2x: two thirds each way, as Home's.
        assertEquals(IntSize(1013, 627), sony.pixels(IntSize(1520, 940), tv))
    }

    @Test
    fun aCapableAndroid11TelevisionBakesAtFullSize() {
        val tv11 = Device(sdk = 30, has64BitAbi = true, memoryGb = 3.0)
        assertTrue(tv11.baked)
        assertEquals(tv, tv11.pixels(tv, tv))
        assertEquals(IntSize(1520, 940), tv11.pixels(IntSize(1520, 940), tv))
    }

    @Test
    fun aCapableAndroid13TelevisionDrawsTheArtLiveAtFullSize() {
        val tv13 = Device(sdk = 33, has64BitAbi = true, memoryGb = 3.0)
        assertFalse("its art's soft focus is drawn live", tv13.baked)
        assertEquals(tv, tv13.pixels(tv, tv))
    }

    @Test
    fun aPhoneKeepsFullSize() {
        val poco = Device(sdk = 35, has64BitAbi = true, memoryGb = 7.5)
        val screen = IntSize(1080, 2400)
        assertEquals(IntSize(1080, 1485), poco.pixels(IntSize(1080, 1485), screen))
    }

    @Test
    fun a64BitTelevisionWith2GbOrSayingItIsLowOnMemoryIsLean() {
        assertEquals(IntSize(1280, 720), Device(sdk = 30, has64BitAbi = true, memoryGb = 1.9).pixels(tv, tv))
        assertEquals(
            IntSize(1280, 720),
            Device(sdk = 34, has64BitAbi = true, memoryGb = 4.0, lowRam = true).pixels(tv, tv),
        )
    }

    @Test
    fun aDeviceThatDoesNotSayItsMemoryIsJudgedByTheRest() {
        assertFalse(isLean(has64BitAbi = true, lowRam = false, memoryBytes = 0))
        assertTrue(isLean(has64BitAbi = false, lowRam = false, memoryBytes = 0))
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

    private companion object {
        const val GB = 1024.0 * 1024.0 * 1024.0
    }
}
