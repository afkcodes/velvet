package codes.afk.velvet.core.designsystem.icon

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.testing.TvScreenshotTest
import kotlin.math.abs
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [VelvetIcon] draws the outline at rest and the solid when active, and [toBitmap] draws the same: what is measured is
 * what is drawn.
 */
class VelvetIconTest : TvScreenshotTest() {
    /** The red channel of [icon] (near-white on black) at rest and active, side by side on one screen. */
    private fun drawnAtRestAndActive(icon: VelvetGlyph): Pair<List<Int>, List<Int>> {
        compose.setContent {
            Row(Modifier.background(Color.Black)) {
                VelvetIcon(icon, null, Modifier.size(ICON_SIZE).testTag("rest"), active = false)
                VelvetIcon(icon, null, Modifier.size(ICON_SIZE).testTag("active"), active = true)
            }
        }
        compose.waitForIdle()
        return redOf("rest") to redOf("active")
    }

    private fun redOf(tag: String): List<Int> {
        val pixels = compose.onNodeWithTag(tag).captureToImage().toPixelMap()
        return List(pixels.width * pixels.height) { (pixels.buffer[it] ushr RED_SHIFT) and CHANNEL_MASK }
    }

    @Test
    fun anIconAtRestIsTheOutlineAndAnActiveOneIsTheSolid() {
        val (rest, active) = drawnAtRestAndActive(VelvetGlyph.Home)
        assertTrue("something is drawn", rest.any { it > 0 })
        assertNotEquals("the outline and the solid look different", rest, active)
        assertTrue("the solid covers more than the outline", active.sum() > rest.sum())
    }

    @Test
    fun aTransportIconIsTheSolidWhetherOrNotItIsActive() {
        val (rest, active) = drawnAtRestAndActive(VelvetGlyph.Play)
        assertEquals(rest, active)
    }

    @Test
    fun anActiveSearchIsABolderOutlineNotASolidLens() {
        val (rest, active) = drawnAtRestAndActive(VelvetGlyph.Search)
        val lit = active.count { it > LIT }
        val litAtRest = rest.count { it > LIT }
        assertNotEquals("the active glyph is not the rest one", rest, active)
        // The same outline about 1.35 times as thick: about that much more of it is lit, and the middle is still dark.
        assertTrue(
            "bolder: $lit against $litAtRest",
            lit > litAtRest * BOLDER_AT_LEAST && lit < litAtRest * BOLDER_AT_MOST,
        )
        // Hanji's solid magnifier lights well over half of its box; an outline stays under a third.
        assertTrue("an outline", lit < active.size * OUTLINE_SHARE)
        val side = sqrt(active.size.toFloat()).toInt()
        val lens = (side * LENS / GRID).toInt()
        assertTrue("the lens is open", active[lens * side + lens] < LIT)
    }

    /**
     * The picture-in-picture window's buttons are drawn by the platform from [toBitmap]: they must be the same glyph.
     */
    @Test
    fun aGlyphsBitmapIsWhatTheIconDraws() {
        val glyphs = listOf(VelvetGlyph.Replay10, VelvetGlyph.Pause, VelvetGlyph.Home, VelvetGlyph.Search)
        compose.setContent {
            Row(Modifier.background(Color.Black)) {
                glyphs.forEach { glyph ->
                    VelvetIcon(glyph, null, Modifier.size(ICON_SIZE).testTag(glyph.name), active = true, Color.White)
                }
            }
        }
        compose.waitForIdle()
        glyphs.forEach { glyph ->
            val drawn = redOf(glyph.name)
            val side = sqrt(drawn.size.toFloat()).toInt()
            val bitmap = glyph.toBitmap(side, Color.White, active = true)
            val inked = List(side * side) { bitmap.getPixel(it % side, it / side) ushr ALPHA_SHIFT }
            val apart = drawn.zip(inked) { a, b -> abs(a - b) }
            assertTrue("${glyph.name} is drawn", inked.count { it > LIT } > side)
            assertTrue("${glyph.name}: at most ${apart.max()} apart", apart.max() <= EDGE_TOLERANCE)
            assertTrue("${glyph.name}: on average ${apart.average()} apart", apart.average() < MEAN_TOLERANCE)
        }
    }

    private companion object {
        val ICON_SIZE = 48.dp
        const val RED_SHIFT = 16
        const val ALPHA_SHIFT = 24
        const val CHANNEL_MASK = 0xFF
        const val LIT = 128
        const val OUTLINE_SHARE = 1f / 3f
        const val BOLDER_AT_LEAST = 1.2f
        const val BOLDER_AT_MOST = 1.5f

        /** Compose's vector cache and a plain canvas round an edge's coverage to within one level of each other. */
        const val EDGE_TOLERANCE = 1
        const val MEAN_TOLERANCE = 0.05

        /** The lens's middle, (11.5, 11.5) on Hanji's 24 grid. */
        const val LENS = 11.5f
        const val GRID = 24f
    }
}
