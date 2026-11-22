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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** [VelvetIcon] draws the line at rest and the fill when active: what is measured is what is drawn. */
class VelvetIconTest : TvScreenshotTest() {
    /** The red channel of [icon] (near-white on black) at rest and active, side by side on one screen. */
    private fun drawnAtRestAndActive(icon: RemixIcon): Pair<List<Int>, List<Int>> {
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
    fun anIconAtRestIsTheLineAndAnActiveOneIsTheFill() {
        val (rest, active) = drawnAtRestAndActive(RemixIcon.Home)
        assertTrue("something is drawn", rest.any { it > 0 })
        assertNotEquals("the line and the fill look different", rest, active)
        assertTrue("the fill covers more than the line", active.sum() > rest.sum())
    }

    @Test
    fun aTransportIconIsTheFillWhetherOrNotItIsActive() {
        val (rest, active) = drawnAtRestAndActive(RemixIcon.Play)
        assertEquals(rest, active)
    }

    @Test
    fun anActiveSearchIsAnotherOutlineNotASolidLens() {
        val (rest, active) = drawnAtRestAndActive(RemixIcon.Search)
        assertNotEquals("the active glyph is not the rest one", rest, active)
        // search-fill lights well over a third of its box; the search-2 outline stays under a quarter.
        assertTrue("an outline", active.count { it > LIT } < active.size * OUTLINE_SHARE)
    }

    private companion object {
        val ICON_SIZE = 48.dp
        const val RED_SHIFT = 16
        const val CHANNEL_MASK = 0xFF
        const val LIT = 128
        const val OUTLINE_SHARE = 0.25f
    }
}
