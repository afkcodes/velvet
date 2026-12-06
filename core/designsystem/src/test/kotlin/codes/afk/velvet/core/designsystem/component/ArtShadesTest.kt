package codes.afk.velvet.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.testing.TvScreenshotTest
import kotlin.math.abs
import kotlin.math.max
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Shades over art painted as one: the same picture as each drawn over the last, in one pass over only the part of the
 * box some shade darkens. On Home's TV screen (1920 x 1080) that part is 87 % of the screen, where three shades drawn
 * one by one painted it three times over.
 */
class ArtShadesTest : TvScreenshotTest() {
    private val home =
        listOf(
            Shade(ShadeEdge.Left, ArtShades.TvLeft),
            Shade(ShadeEdge.Bottom, ArtShades.TvBottom),
            Shade(ShadeEdge.Top, ArtShades.TvTop),
        )
    private val screen = Size(1920f, 1080f)

    @Test
    fun aShadeReachesAsFarAsTheStopAfterItsLastDarkOne() {
        assertEquals(.62f, Shade(ShadeEdge.Left, ArtShades.TvLeft).reach())
        assertEquals(.46f, Shade(ShadeEdge.Bottom, ArtShades.TvBottom).reach())
        assertEquals(.2f, Shade(ShadeEdge.Top, ArtShades.TvTop).reach())
        assertEquals(.15f, Shade(ShadeEdge.Top, ArtShades.PhoneTop).reach())
        // Never clear: the tile's shade and the player's run to the far edge.
        assertEquals(1f, Shade(ShadeEdge.Bottom, ArtShades.Tile).reach())
        assertEquals(1f, Shade(ShadeEdge.Bottom, ArtShades.TvPlayerBottom).reach())
        assertEquals(0f, Shade(ShadeEdge.Top, listOf(ShadeStop(0f, 0f), ShadeStop(1f, 0f))).reach())
    }

    @Test
    fun homesShadesAreThreePiecesThatTileThePartTheyDarken() {
        val areas = shadedAreas(home, screen)
        assertEquals(
            listOf(Rect(0f, 0f, 1920f, 216f), Rect(0f, 583f, 1920f, 1080f), Rect(0f, 216f, 1191f, 583f)),
            areas,
        )
        // Whole pixels, so the pieces meet with no seam.
        areas.forEach { assertTrue("$it", listOf(it.left, it.top, it.right, it.bottom).all { e -> e % 1f == 0f }) }
        val share = areas.sumOf { (it.width * it.height).toDouble() } / (screen.width * screen.height)
        assertEquals(.871, share, .001)
    }

    @Test
    fun aShadeAloneCoversItsOwnBandAndAShadeThatIsNeverClearTheWholeBox() {
        assertEquals(listOf(Rect(0f, 0f, 1191f, 1080f)), shadedAreas(listOf(home[0]), screen))
        assertEquals(listOf(Rect(0f, 583f, 1920f, 1080f)), shadedAreas(listOf(home[1]), screen))
        assertEquals(listOf(Rect(0f, 0f, 1920f, 216f)), shadedAreas(listOf(home[2]), screen))
        assertEquals(
            listOf(Rect(0f, 0f, 1920f, 1080f)),
            shadedAreas(listOf(Shade(ShadeEdge.Bottom, ArtShades.TvPlayerBottom)), screen),
        )
    }

    @Test
    fun paintedAsOneTheShadesAreThePictureOfEachDrawnOverTheLast() {
        compose.setContent {
            Row {
                Box(Modifier.size(SIDE, SIDE / 16 * 9).background(Art).testTag("one").artShades(*home.toTypedArray()))
                Box(
                    Modifier.size(SIDE, SIDE / 16 * 9)
                        .background(Art)
                        .testTag("each")
                        .artShade(ShadeEdge.Left, ArtShades.TvLeft)
                        .artShade(ShadeEdge.Bottom, ArtShades.TvBottom)
                        .artShade(ShadeEdge.Top, ArtShades.TvTop)
                )
            }
        }
        val one = compose.onNodeWithTag("one").captureToImage().toPixelMap()
        val each = compose.onNodeWithTag("each").captureToImage().toPixelMap()
        assertTrue("at most $MOST_LEVELS levels apart: ${furthest(one, each)}", furthest(one, each) <= MOST_LEVELS)
    }

    /** The most any channel of any pixel differs between [a] and [b], in levels of 255. */
    private fun furthest(a: PixelMap, b: PixelMap): Int {
        var most = 0
        for (y in 0 until a.height) {
            for (x in 0 until a.width) {
                val p = a[x, y]
                val q = b[x, y]
                most = max(most, levels(p.red, q.red))
                most = max(most, levels(p.green, q.green))
                most = max(most, levels(p.blue, q.blue))
            }
        }
        return most
    }

    private fun levels(a: Float, b: Float): Int = (abs(a - b) * LEVELS + .5f).toInt()

    private companion object {
        val SIDE = 400.dp

        /** Bright art, where the shades show most. */
        val Art = Color(0xFFE8D4B0)

        const val LEVELS = 255f

        /** Each shade drawn alone rounds to whole levels once more than the shades laid in one shader. */
        const val MOST_LEVELS = 2
    }
}
