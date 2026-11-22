package codes.afk.velvet.core.designsystem.icon

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.testing.TvScreenshotTest
import org.junit.Assert.assertTrue
import org.junit.Test

/** [VelvetIcon] draws every icon solid (the owner's rule): what is measured is what is drawn. */
class VelvetIconTest : TvScreenshotTest() {
    /** The share of [icon]'s box that is lit (near-white on black). */
    private fun coverage(icon: PhosphorIcon): Float {
        compose.setContent {
            Box(Modifier.background(Color.Black)) {
                VelvetIcon(icon, null, Modifier.size(ICON_SIZE).testTag("icon"))
            }
        }
        compose.waitForIdle()
        val pixels = compose.onNodeWithTag("icon").captureToImage().toPixelMap()
        val lit =
            (0 until pixels.width * pixels.height).count { (pixels.buffer[it] ushr RED_SHIFT and CHANNEL_MASK) > LIT }
        return lit.toFloat() / (pixels.width * pixels.height)
    }

    @Test
    fun aNavigationIconIsSolid() {
        // An outlined house lights about a tenth of its box; the solid one well over a third.
        assertTrue(coverage(PhosphorIcon.Home) > SOLID_SHARE)
    }

    @Test
    fun anActionIconIsSolid() {
        assertTrue(coverage(PhosphorIcon.Info) > SOLID_SHARE)
    }

    private companion object {
        val ICON_SIZE = 48.dp
        const val RED_SHIFT = 16
        const val CHANNEL_MASK = 0xFF
        const val LIT = 128
        const val SOLID_SHARE = 0.3f
    }
}
