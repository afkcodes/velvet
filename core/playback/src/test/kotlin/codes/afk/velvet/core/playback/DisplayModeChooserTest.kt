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
    fun `4K content on a display that offers only 1080p stays at 1080p`() {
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

    // Mode lists as Android reports a TV's HDMI modes: what the TV offers, whatever the system's output is set to.

    private val uhd720At50 = mode(101, 1280, 720, 50f)
    private val uhd720At60 = mode(102, 1280, 720, 60f)
    private val uhd1080At23976 = mode(103, 1920, 1080, ntsc24)
    private val uhd1080At24 = mode(104, 1920, 1080, 24f)
    private val uhd1080At25 = mode(105, 1920, 1080, 25f)
    private val uhd1080At50 = mode(106, 1920, 1080, 50f)
    private val uhd1080At5994 = mode(107, 1920, 1080, ntsc60)
    private val uhd1080At60 = mode(108, 1920, 1080, 60f)
    private val uhd2160At23976 = mode(109, 3840, 2160, ntsc24)
    private val uhd2160At24 = mode(110, 3840, 2160, 24f)
    private val uhd2160At50 = mode(111, 3840, 2160, 50f)
    private val uhd2160At60 = mode(112, 3840, 2160, 60f)

    /** A 4K TV offering 2160p at 23.976, 24, 50 and 60 Hz, and 1080p and 720p below it. */
    private val uhdTv =
        listOf(
            uhd720At50,
            uhd720At60,
            uhd1080At23976,
            uhd1080At24,
            uhd1080At25,
            uhd1080At50,
            uhd1080At5994,
            uhd1080At60,
            uhd2160At23976,
            uhd2160At24,
            uhd2160At50,
            uhd2160At60,
        )

    /** One video and the mode it should get; null for none. */
    private class Row(val rate: Float, val width: Int, val height: Int, val expected: DisplayModeInfo?)

    private fun assertChooses(available: List<DisplayModeInfo>, from: DisplayModeInfo, vararg rows: Row) {
        for (row in rows) {
            val video = "${row.width} x ${row.height} at ${row.rate}"
            assertEquals(video, row.expected, choose(row.rate, available, from, row.width, row.height))
        }
    }

    @Test
    fun `a 4K TV set to 1080p plays a 4K film at 2160p and the film's rate, in one switch`() {
        assertChooses(
            uhdTv,
            from = uhd1080At60,
            Row(23.976f, 3840, 2160, uhd2160At23976),
            Row(24f, 3840, 2160, uhd2160At24),
            Row(25f, 3840, 2160, uhd2160At50),
            Row(29.97f, 3840, 2160, uhd2160At60),
            Row(30f, 3840, 2160, uhd2160At60),
            Row(50f, 3840, 2160, uhd2160At50),
            Row(59.94f, 3840, 2160, uhd2160At60),
            Row(60f, 3840, 2160, uhd2160At60),
            Row(23.976f, 3840, 1608, uhd2160At23976), // a scope film, cropped: still taller than 1080
            Row(24f, 4096, 2160, uhd2160At24), // DCI width: no mode is that wide, 2160p still shows every line
        )
    }

    @Test
    fun `a 4K TV set to 1080p keeps 1080p for a 1080p film and never goes down for a 720p one`() {
        assertChooses(
            uhdTv,
            from = uhd1080At60,
            Row(23.976f, 1920, 1080, uhd1080At23976),
            Row(24f, 1920, 800, uhd1080At24),
            Row(50f, 1280, 720, uhd1080At50),
            Row(60f, 1280, 720, uhd1080At60),
            Row(23.976f, 0, 0, uhd1080At23976), // size unknown
        )
    }

    @Test
    fun `720p never switches the display down, even where only 720p has the film's rate`() {
        assertChooses(listOf(uhd720At50, uhd1080At24, uhd1080At60), from = uhd1080At60, Row(50f, 1280, 720, null))
        assertChooses(
            uhdTv,
            from = uhd2160At60,
            Row(23.976f, 1280, 720, uhd2160At23976),
            Row(50f, 1280, 720, uhd2160At50),
        )
    }

    @Test
    fun `a 1080p-only TV keeps a 4K film at 1080p, at its rate`() {
        val hdTv = uhdTv.filter { it.heightPx <= 1080 }
        assertChooses(
            hdTv,
            from = uhd1080At60,
            Row(23.976f, 3840, 2160, uhd1080At23976),
            Row(25f, 3840, 2160, uhd1080At25),
            Row(30f, 3840, 2160, uhd1080At60),
            Row(60f, 3840, 2160, uhd1080At60),
        )
    }

    @Test
    fun `a TV with 4K only at 60 Hz moves up only for a film 60 Hz shows without judder`() {
        val fourKAt60Only = listOf(uhd1080At23976, uhd1080At24, uhd1080At50, uhd1080At60, uhd2160At60)
        assertChooses(
            fourKAt60Only,
            from = uhd1080At60,
            Row(23.976f, 3840, 2160, uhd1080At23976),
            Row(25f, 3840, 2160, uhd1080At50),
            Row(30f, 3840, 2160, uhd2160At60),
            Row(60f, 3840, 2160, uhd2160At60),
        )
    }

    @Test
    fun `an 8K TV set to 1080p takes a 4K film to 2160p, the nearest size at or above it`() {
        val eightK24 = mode(113, 7680, 4320, 24f)
        val eightKTv = uhdTv + eightK24
        assertChooses(
            eightKTv,
            from = uhd1080At60,
            Row(24f, 3840, 2160, uhd2160At24),
            Row(24f, 7680, 4320, eightK24),
        )
    }

    @Test
    fun `a video taller than every mode the TV offers keeps the rate-only choice`() {
        assertChooses(uhdTv, from = uhd1080At60, Row(24f, 7680, 4320, uhd1080At24))
    }

    @Test
    fun `a TV's PC modes never narrow a wide film`() {
        val sxga = mode(120, 1280, 1024, 60f)
        assertChooses(listOf(uhd720At60, sxga, uhd1080At60), from = uhd720At60, Row(60f, 1920, 800, uhd1080At60))
    }

    @Test
    fun `a video wider but not taller than the mode never changes the resolution`() {
        val dci24 = mode(121, 4096, 2160, 24f)
        assertChooses(uhdTv + dci24, from = uhd2160At60, Row(24f, 4096, 2160, uhd2160At24))
    }
}
