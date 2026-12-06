package codes.afk.velvet.core.testing

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import kotlin.math.abs

/** Red, green and blue: the channels a brightness is the mean of. */
private const val CHANNELS = 3f

/** What a rendered screen looks like to a test: how bright a spot is and how wide a flat patch of colour is. */
public class Pixels(image: ImageBitmap) {
    private val map: PixelMap = image.toPixelMap()

    /** Mean of the red, green and blue channels (0 to 1) at [x], [y]. */
    public fun brightness(x: Int, y: Int): Float = map[x, y].let { (it.red + it.green + it.blue) / CHANNELS }

    /** The colour on screen at [x], [y]: what text or a control drawn there stands on. */
    public fun color(x: Int, y: Int): Color = map[x, y]

    /**
     * How many pixels wide the run of [color] (within [tolerance] per channel) is along row [y], through [x]. This is
     * the on-screen width of a card of that colour, after any scaling.
     */
    public fun runWidth(x: Int, y: Int, color: Color, tolerance: Float = 0.04f): Int {
        fun matches(px: Int) = px in 0 until map.width && map[px, y].isCloseTo(color, tolerance)
        if (!matches(x)) return 0
        var left = x
        while (matches(left - 1)) left--
        var right = x
        while (matches(right + 1)) right++
        return right - left + 1
    }

    /** The runs of pixels brighter than [minBrightness] along row [y], left to right: cards, with dark gaps between. */
    public fun runs(y: Int, minBrightness: Float = 0.2f): List<IntRange> {
        val found = mutableListOf<IntRange>()
        var start = -1
        for (x in 0 until map.width) {
            val lit = brightness(x, y) > minBrightness
            if (lit && start < 0) start = x
            if (!lit && start >= 0) {
                found += start until x
                start = -1
            }
        }
        if (start >= 0) found += start until map.width
        return found
    }

    /** How many pixels tall the run of pixels brighter than [minBrightness] is down column [x], through row [y]. */
    public fun columnHeight(x: Int, y: Int, minBrightness: Float = 0.3f): Int {
        fun lit(py: Int) = py in 0 until map.height && brightness(x, py) > minBrightness
        if (!lit(y)) return 0
        var top = y
        while (lit(top - 1)) top--
        var bottom = y
        while (lit(bottom + 1)) bottom++
        return bottom - top + 1
    }

    private fun Color.isCloseTo(other: Color, tolerance: Float) =
        abs(red - other.red) <= tolerance &&
            abs(green - other.green) <= tolerance &&
            abs(blue - other.blue) <= tolerance
}

/** The pixels of the whole screen right now. */
public fun ScreenshotTest.pixels(): Pixels = Pixels(compose.onRoot().captureToImage())

/** The centre of this node's layout bounds, in pixels of the root. */
public fun SemanticsNodeInteraction.centerPx(): Pair<Int, Int> =
    fetchSemanticsNode().boundsInRoot.center.let { it.x.toInt() to it.y.toInt() }
