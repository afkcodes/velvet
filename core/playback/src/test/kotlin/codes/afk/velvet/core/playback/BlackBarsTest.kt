package codes.afk.velvet.core.playback

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Bars measured on made-up copies of a frame, 192 by 108 as the sampler takes them: a scope film and a 4:3 one inside
 * 16:9, frames with no bars, and what must not count (fades, dark scenes, titles on black, a sky fading into a bar).
 */
class BlackBarsTest {
    private val meter = BarMeter(WIDTH, HEIGHT)

    @Test
    fun `a scope film stored at 16 by 9 has bars above and below its picture`() {
        // 2.39:1 in 16:9 is 80 of 108 lines: 14 lines of bar each side.
        val frame = Frame().picture(top = 14, bottom = 14)

        assertEquals(counted(top = 14, bottom = 14), meter.measure(frame.pixels))
    }

    @Test
    fun `a 4 by 3 film pillarboxed at 16 by 9 has bars at its sides`() {
        // 4:3 in 16:9 is 144 of 192 columns: 24 each side.
        val frame = Frame().picture(left = 24, right = 24)

        assertEquals(counted(left = 24, right = 24), meter.measure(frame.pixels))
    }

    @Test
    fun `a frame the picture fills has no bars`() {
        assertEquals(counted(), meter.measure(Frame().picture().pixels))
    }

    @Test
    fun `bars thinner than 2 percent of the frame are left alone`() {
        // A 1.85:1 film at 16:9 has 2 lines of bar in 108 (1.9 %).
        val frame = Frame().picture(top = 2, bottom = 2)

        assertEquals(counted(), meter.measure(frame.pixels))
    }

    @Test
    fun `specks in a bar and a blended line at its edge still make a clean bar`() {
        val frame = Frame().picture(top = 14, bottom = 14)
        // Compression specks: 3 lit pixels a line (under 2 % of 192) in every line of both bars.
        for (y in (0 until 14) + (94 until HEIGHT)) for (x in listOf(10, 90, 170)) frame.set(x, y, grey(60))
        // Scaling down blends the bar's last line with the picture: dim, so black.
        for (x in 0 until WIDTH) frame.set(x, 13, grey(12))

        assertEquals(counted(top = 14, bottom = 14), meter.measure(frame.pixels))
    }

    @Test
    fun `where the blend makes the picture's first line half lit, the next line still shows a sharp edge`() {
        val frame = Frame().picture(top = 14, bottom = 14)
        for (x in 0 until WIDTH) frame.set(x, 14, if (x % 5 == 0) grey(40) else grey(8))

        assertEquals(counted(top = 14, bottom = 14), meter.measure(frame.pixels))
    }

    @Test
    fun `dark grey bars count as bars, lighter grey ones do not`() {
        val darkGrey = Frame(bar = grey(14)).picture(top = 14, bottom = 14)
        val lightGrey = Frame(bar = grey(30)).picture(top = 14, bottom = 14)

        assertEquals(counted(top = 14, bottom = 14), meter.measure(darkGrey.pixels))
        assertEquals(counted(), meter.measure(lightGrey.pixels))
    }

    @Test
    fun `subtitles burned into a bar are picture, so the bar ends below them, though not sharply`() {
        val frame = Frame().picture(top = 14, bottom = 14)
        // A line of white letters in the bottom bar, 6 lines below the picture: 26 of the 192 pixels of its lines lit.
        for (y in 100 until 104) for (x in 30 until 160 step 5) frame.set(x, y, grey(235))

        assertEquals(counted(top = 14, bottom = 4, sharp = false), meter.measure(frame.pixels))
    }

    @Test
    fun `a fade to black is skipped, not read as a frame of bars`() {
        assertEquals(PictureSample.Skipped, meter.measure(Frame().pixels))
    }

    @Test
    fun `a dark scene is skipped`() {
        // A scope frame where only a lamp in a corner of a night scene is lit: a tenth of the picture.
        val frame = Frame().picture(top = 14, bottom = 14) { x, y -> if (x < 60 && y < 40) grey(140) else grey(6) }

        assertEquals(PictureSample.Skipped, meter.measure(frame.pixels))
    }

    @Test
    fun `a title on black is skipped`() {
        // Two lines of white letters in the middle of a black frame.
        val frame = Frame()
        for (y in 48 until 60) for (x in 50 until 142 step 3) frame.set(x, y, grey(240))

        assertEquals(PictureSample.Skipped, meter.measure(frame.pixels))
    }

    @Test
    fun `a sky fading into the top bar makes it look larger, so its edge is not sharp`() {
        val frame = Frame().picture(top = 14, bottom = 14)
        // Below the bar the night sky lights a few stars, more and more of them line by line, before the horizon.
        for (y in 14 until 30) {
            for (x in 0 until WIDTH) frame.set(x, y, if (x % 40 < (y - 13) / 2) grey(90) else grey(4))
        }

        assertEquals(counted(top = 15, bottom = 14, sharp = false), meter.measure(frame.pixels))
    }

    @Test
    fun `a picture under half the frame is skipped`() {
        val frame = Frame().picture(top = 30, bottom = 30)

        assertEquals(PictureSample.Skipped, meter.measure(frame.pixels))
    }

    @Test
    fun `the meter can be used again for the next copy`() {
        meter.measure(Frame().picture(top = 14, bottom = 14).pixels)

        assertEquals(counted(left = 24, right = 24), meter.measure(Frame().picture(left = 24, right = 24).pixels))
    }

    private fun counted(top: Int = 0, bottom: Int = 0, left: Int = 0, right: Int = 0, sharp: Boolean = true) =
        PictureSample.Counted(
            Bars(top.toFloat() / HEIGHT, bottom.toFloat() / HEIGHT, left.toFloat() / WIDTH, right.toFloat() / WIDTH),
            sharp,
        )

    /** A made-up copy of a frame: all [bar] until a picture is painted in. */
    private class Frame(bar: Int = BLACK) {
        val pixels = IntArray(WIDTH * HEIGHT) { bar }

        fun set(x: Int, y: Int, colour: Int) {
            pixels[y * WIDTH + x] = colour
        }

        /** Paints a lit picture inside bars of these sizes, by default a varied mid-grey scene. */
        fun picture(
            top: Int = 0,
            bottom: Int = 0,
            left: Int = 0,
            right: Int = 0,
            colour: (Int, Int) -> Int = { x, y -> grey(70 + (x * 7 + y * 13) % 120) },
        ): Frame {
            for (y in top until HEIGHT - bottom) for (x in left until WIDTH - right) set(x, y, colour(x, y))
            return this
        }
    }

    private companion object {
        const val WIDTH = 192
        const val HEIGHT = 108
        const val BLACK = 0xFF000000.toInt()

        fun grey(level: Int): Int = BLACK or (level shl 16) or (level shl 8) or level
    }
}
