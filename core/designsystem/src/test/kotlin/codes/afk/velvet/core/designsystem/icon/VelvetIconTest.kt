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
import codes.afk.velvet.core.designsystem.support.TvScreenshotTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** [VelvetIcon] swaps the weights by state: what is measured is what is drawn. */
class VelvetIconTest : TvScreenshotTest() {
    /** The red channel of [icon] (near-white on black) at rest and active, side by side on one screen. */
    private fun drawnAtRestAndActive(icon: PhosphorIcon): Pair<List<Int>, List<Int>> {
        compose.setContent {
            Row(Modifier.background(Color.Black)) {
                VelvetIcon(icon, null, Modifier.size(ICON_SIZE).testTag("rest"), active = false)
                VelvetIcon(icon, null, Modifier.size(ICON_SIZE).testTag("active"), active = true)
            }
        }
        compose.waitForIdle()
        return alphaOf("rest") to alphaOf("active")
    }

    private fun alphaOf(tag: String): List<Int> {
        val pixels = compose.onNodeWithTag(tag).captureToImage().toPixelMap()
        return List(pixels.width * pixels.height) { (pixels.buffer[it] ushr RED_SHIFT) and CHANNEL_MASK }
    }

    @Test
    fun anIconAtRestIsOutlinedAndAnActiveOneIsFilled() {
        val (rest, active) = drawnAtRestAndActive(PhosphorIcon.Home)
        assertTrue("something is drawn", rest.any { it > 0 })
        assertNotEquals("the outline and the fill look different", rest, active)
        assertTrue("the fill covers more than the outline", active.sum() > rest.sum())
    }

    @Test
    fun aTransportIconIsFilledWhetherOrNotItIsActive() {
        val (rest, active) = drawnAtRestAndActive(PhosphorIcon.Play)
        assertEquals(rest, active)
    }

    private companion object {
        val ICON_SIZE = 48.dp
        const val RED_SHIFT = 16
        const val CHANNEL_MASK = 0xFF
    }
}
