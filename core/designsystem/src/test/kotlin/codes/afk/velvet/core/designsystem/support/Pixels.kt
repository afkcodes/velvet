package codes.afk.velvet.core.designsystem.support

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import kotlin.math.abs

/** What a rendered screen looks like to a test: how bright a spot is and how wide a flat patch of colour is. */
internal class Pixels(image: ImageBitmap) {
    private val map: PixelMap = image.toPixelMap()

    /** Mean of the red, green and blue channels (0 to 1) at [x], [y]. */
    fun brightness(x: Int, y: Int): Float = map[x, y].let { (it.red + it.green + it.blue) / 3f }

    /**
     * How many pixels wide the run of [color] (within [tolerance] per channel) is along row [y], through [x]. This is
     * the on-screen width of a card of that colour, after any scaling.
     */
    fun runWidth(x: Int, y: Int, color: Color, tolerance: Float = 0.04f): Int {
        fun matches(px: Int) = px in 0 until map.width && map[px, y].isCloseTo(color, tolerance)
        if (!matches(x)) return 0
        var left = x
        while (matches(left - 1)) left--
        var right = x
        while (matches(right + 1)) right++
        return right - left + 1
    }

    private fun Color.isCloseTo(other: Color, tolerance: Float) =
        abs(red - other.red) <= tolerance &&
            abs(green - other.green) <= tolerance &&
            abs(blue - other.blue) <= tolerance
}

/** The pixels of the whole screen right now. */
internal fun ScreenshotTest.pixels(): Pixels = Pixels(compose.onRoot().captureToImage())

/** The centre of this node's layout bounds, in pixels of the root. */
internal fun SemanticsNodeInteraction.centerPx(): Pair<Int, Int> =
    fetchSemanticsNode().boundsInRoot.center.let { it.x.toInt() to it.y.toInt() }
