package codes.afk.velvet.core.designsystem.theme

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.testing.PocoScreenshotTest
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

/** A page's sections are as tall as the mock's CSS boxes, not as tall as their lines round up to (440 dpi, 2.75x). */
class MockHeightTest : PocoScreenshotTest() {
    private val density = 2.75f

    @Test
    fun `a block is its height in dp to the nearest pixel, whatever its lines round up to`() {
        var height = 0
        compose.setContent {
            VelvetTheme(FormFactor.Phone) {
                Column(Modifier.onGloballyPositioned { height = it.size.height }.mockHeight(72.dp)) {
                    // A 26 dp line is 71.5 px, laid out as 72; with the 14 dp gap (38.5, 39) it would be 111.
                    BasicText("Heading", style = VelvetTheme.typography.sectionTitle)
                    Spacer(Modifier.height(14.dp))
                }
            }
        }
        compose.waitForIdle()

        assertEquals((72 * density).roundToInt(), height)
    }

    @Test
    fun `sections stacked down a page add up to the mock's dp, not a pixel more each`() {
        var total = 0
        val section = 32.dp + 26.dp + 14.dp + 100.dp
        compose.setContent {
            VelvetTheme(FormFactor.Phone) {
                Column(Modifier.onGloballyPositioned { total = it.size.height }) {
                    repeat(SECTIONS) {
                        Column(Modifier.mockHeight(section)) {
                            Spacer(Modifier.height(32.dp))
                            BasicText("Heading", style = VelvetTheme.typography.sectionTitle)
                            Spacer(Modifier.height(14.dp))
                        }
                    }
                }
            }
        }
        compose.waitForIdle()

        assertEquals(SECTIONS * (section.value * density).roundToInt(), total)
    }

    @Test
    @Config(fontScale = 2f)
    fun `with a larger font the height is a minimum, so a block grows with its text`() {
        var height = 0
        compose.setContent {
            VelvetTheme(FormFactor.Phone) {
                Column(Modifier.onGloballyPositioned { height = it.size.height }.mockHeight(40.dp)) {
                    BasicText("Heading", style = VelvetTheme.typography.sectionTitle)
                    Spacer(Modifier.height(14.dp))
                }
            }
        }
        compose.waitForIdle()

        assertTrue("the block is $height px, the mock's 40 dp is ${40 * density}", height > 40 * density)
    }

    private companion object {
        const val SECTIONS = 4
    }
}
