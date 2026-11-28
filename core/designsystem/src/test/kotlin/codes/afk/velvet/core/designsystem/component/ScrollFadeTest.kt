package codes.afk.velvet.core.designsystem.component

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.testing.ScreenshotTest
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * A list on a sheet fades at an edge it can still be scrolled past, and stands whole at an edge it has reached: white
 * content over black, read at the list's top and foot.
 */
@Config(qualifiers = "w393dp-h873dp-440dpi")
class ScrollFadeTest : ScreenshotTest() {
    private val scroll = ScrollState(0)

    private fun show() {
        compose.setContent {
            Box(Modifier.background(Color.Black).testTag("list")) {
                Column(Modifier.size(120.dp, 240.dp).scrollFade(scroll).verticalScroll(scroll)) {
                    Box(Modifier.fillMaxWidth().height(720.dp).background(Color.White))
                }
            }
        }
        compose.waitForIdle()
    }

    private fun scrollTo(value: Int) {
        compose.runOnIdle { runBlocking { scroll.scrollTo(value) } }
        compose.waitForIdle()
    }

    /** How bright the list is at its top edge and at its foot, 0 to 1. */
    private fun edges(): Pair<Float, Float> {
        val pixels = compose.onNodeWithTag("list").captureToImage().toPixelMap()
        val x = pixels.width / 2
        return pixels[x, 1].red to pixels[x, pixels.height - 2].red
    }

    @Test
    fun `at the start only the foot fades, at the end only the top, and in between both`() {
        show()
        val (startTop, startFoot) = edges()
        assertEquals(1f, startTop, .01f)
        assertTrue("the foot fades: $startFoot", startFoot < .1f)

        scrollTo(scroll.maxValue / 2)
        val (midTop, midFoot) = edges()
        assertTrue("both fade: $midTop, $midFoot", midTop < .1f && midFoot < .1f)

        scrollTo(scroll.maxValue)
        val (endTop, endFoot) = edges()
        assertTrue("the top fades: $endTop", endTop < .1f)
        assertEquals(1f, endFoot, .01f)
    }

    @Test
    fun `the top's fade comes in with the first of the scrolling, not at once`() {
        show()
        // A third of the fade's length scrolled: the top's edge is a third faded, not gone.
        scrollTo((ScrollFadeLength.value * DENSITY / 3).toInt())
        val (top, _) = edges()
        assertTrue("partly faded: $top", top > .55f && top < .8f)
    }

    private companion object {
        const val DENSITY = 2.75f
    }
}
