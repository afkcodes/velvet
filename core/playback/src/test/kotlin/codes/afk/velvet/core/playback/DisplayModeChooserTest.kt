package codes.afk.velvet.core.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DisplayModeChooserTest {
    private val ntsc24 = 24_000f / 1001f
    private val ntsc30 = 30_000f / 1001f
    private val ntsc60 = 60_000f / 1001f

    /** A TV that offers every common rate at 4K plus a few 1080p modes. */
    private val modes =
        listOf(
            mode(1, 3840, 2160, 60f),
            mode(2, 3840, 2160, ntsc60),
            mode(3, 3840, 2160, 50f),
            mode(4, 3840, 2160, 30f),
            mode(5, 3840, 2160, ntsc30),
            mode(6, 3840, 2160, 25f),
            mode(7, 3840, 2160, 24f),
            mode(8, 3840, 2160, ntsc24),
            mode(9, 1920, 1080, 60f),
            mode(10, 1920, 1080, 24f),
        )
    private val current = modes.first()

    private fun mode(id: Int, width: Int, height: Int, rate: Float) = DisplayModeInfo(id, width, height, rate)

    private fun choose(
        rate: Float,
        available: List<DisplayModeInfo> = modes,
        from: DisplayModeInfo = current,
        width: Int = 3840,
        height: Int = 2160,
    ) = DisplayModeChooser.choose(available, from, ContentVideo(rate, width, height))

    @Test
    fun `every listed frame rate picks the mode with exactly that rate`() {
        assertEquals(8, choose(23.976f)?.id)
        assertEquals(7, choose(24f)?.id)
        assertEquals(6, choose(25f)?.id)
        assertEquals(5, choose(29.97f)?.id)
        assertEquals(4, choose(30f)?.id)
        assertEquals(3, choose(50f)?.id)
        assertEquals(2, choose(59.94f)?.id)
        assertEquals(1, choose(60f)?.id)
    }

    @Test
    fun `a content rate that is slightly off snaps to the nominal rate`() {
        assertEquals(8, choose(23.98f)?.id)
        assertEquals(8, choose(24_000f / 1001f)?.id)
        assertEquals(7, choose(24.0001f)?.id)
    }

    @Test
    fun `an exact rate wins over a near one`() {
        val only24And23976 = modes.filter { it.refreshRateHz == 24f || it.refreshRateHz == ntsc24 }
        assertEquals(8, choose(23.976f, only24And23976)?.id)
        assertEquals(7, choose(24f, only24And23976)?.id)
    }

    @Test
    fun `a rate within 0_1 percent is used when there is no exact mode`() {
        val only24And60 = modes.filter { it.refreshRateHz == 24f || it.refreshRateHz == 60f }
        assertEquals(7, choose(23.976f, only24And60)?.id) // 23.976 on 24: one repeated frame every 42 s
        assertEquals(4, choose(29.97f, modes.filter { it.refreshRateHz == 30f })?.id)
        assertEquals(1, choose(59.94f, modes.filter { it.refreshRateHz == 60f })?.id)
        assertEquals(2, choose(60f, modes.filter { it.refreshRateHz == ntsc60 })?.id)
    }

    @Test
    fun `a near multiple is used when there is no exact mode`() {
        val only48 = listOf(mode(30, 3840, 2160, 48f))
        assertEquals(30, choose(23.976f, only48)?.id)
        val only120 = listOf(mode(31, 3840, 2160, 120f))
        assertEquals(31, choose(23.976f, only120)?.id)
    }

    @Test
    fun `an exact multiple beats a near one at the same resolution`() {
        val available = listOf(mode(30, 3840, 2160, 24f), mode(31, 3840, 2160, 47.952f))
        assertEquals(31, choose(23.976f, available, from = available[0])?.id)
    }

    @Test
    fun `25 fps on a display that only has 60 Hz and 24 Hz still has no match`() {
        assertNull(choose(25f, modes.filter { it.refreshRateHz == 60f || it.refreshRateHz == 24f }))
    }

    @Test
    fun `no multiple of the rate means no switch`() {
        assertNull(choose(50f, listOf(mode(2, 3840, 2160, ntsc60))))
        assertNull(choose(23.976f, modes.filter { it.refreshRateHz == 60f }))
    }

    @Test
    fun `an integer multiple is used when the exact rate is missing`() {
        val sixtyAndFifty = modes.filter { it.refreshRateHz == 50f || it.refreshRateHz == 60f }
        assertEquals(3, choose(25f, sixtyAndFifty)?.id) // 25 x 2 = 50
        assertEquals(1, choose(30f, sixtyAndFifty)?.id) // 30 x 2 = 60
        val onlyNtscSixty = listOf(mode(2, 3840, 2160, ntsc60))
        assertEquals(2, choose(29.97f, onlyNtscSixty)?.id)
        val onlyRemuxMultiples = listOf(mode(20, 3840, 2160, 120f))
        assertEquals(20, choose(24f, onlyRemuxMultiples)?.id) // 24 x 5
    }

    @Test
    fun `the lowest multiple wins over a higher one`() {
        val modes = listOf(mode(1, 3840, 2160, 48f), mode(2, 3840, 2160, 72f), mode(3, 3840, 2160, 120f))
        assertEquals(1, choose(24f, modes, from = modes[2])?.id)
    }

    @Test
    fun `the same resolution as now is preferred over a better multiple at another one`() {
        val available = listOf(mode(1, 1920, 1080, 60f), mode(2, 1920, 1080, 48f), mode(3, 3840, 2160, 24f))
        val result = choose(24f, available, from = available[0], width = 1920, height = 1080)
        assertEquals(2, result?.id) // 1080p x2 beats the 4K 24 Hz mode: no resolution change
    }

    @Test
    fun `4K content on a display driven at 1080p stays at 1080p`() {
        val result = choose(23.976f, modes.filter { it.heightPx == 1080 }.plus(mode(11, 1920, 1080, ntsc24)), modes[8])
        assertEquals(11, result?.id)
    }

    @Test
    fun `4K content never switches down to a lower resolution than the display shows`() {
        val hdOnlyAt24 = listOf(mode(1, 3840, 2160, 60f), mode(10, 1920, 1080, 24f))
        assertNull(choose(24f, hdOnlyAt24))
    }

    @Test
    fun `1080p content on a 4K display uses the 4K mode at the right rate`() {
        assertEquals(8, choose(23.976f, width = 1920, height = 1080)?.id)
    }

    @Test
    fun `the current mode is returned when it already fits`() {
        assertEquals(current, choose(60f))
    }

    @Test
    fun `unknown content rate leaves the display alone`() {
        assertNull(choose(0f))
        assertNull(choose(-1f))
    }

    @Test
    fun `unknown content size only applies the display's own resolution as the floor`() {
        assertEquals(8, choose(23.976f, width = 0, height = 0)?.id)
    }

    @Test
    fun `a display without modes has nothing to pick`() {
        assertNull(choose(24f, emptyList()))
    }
}
