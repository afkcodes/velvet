package codes.afk.velvet.core.designsystem.hanji

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.width
import codes.afk.velvet.core.designsystem.preview.PaperSurface
import codes.afk.velvet.core.designsystem.theme.Accent
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.Paper
import codes.afk.velvet.core.testing.PocoScreenshotTest
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Segments that fill their width with no picker are always segments: where their words need more than that width, the
 * room beside each word narrows from its usual down to 6 dp, then the words take the smaller type, and only then may a
 * narrow segment be less than 48 dp across; every one stays 48 tall and no word is cut.
 */
class SqueezedSegmentsTest : PocoScreenshotTest() {
    private fun show(room: Dp, fontScale: Float) {
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(fontScale)) {
                PaperSurface(FormFactor.Phone, Paper.Ink, Accent.Scarlet) {
                    Box(Modifier.fillMaxSize().padding(start = 8.dp)) {
                        SegmentedChoice(
                            Six,
                            0,
                            {},
                            Modifier.width(room).testTag(TAG),
                            size = SegmentsSize.Small,
                            fillWidth = true,
                        )
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    private fun bounds(tag: String): DpRect = compose.onNodeWithTag(tag, useUnmergedTree = true).getBoundsInRoot()

    /** Each segment, its word's bounds and the type its word is set in. */
    private fun segments(): List<Triple<DpRect, DpRect, TextUnit>> =
        Six.indices.map { index ->
            val word = compose.onNode(hasText(Six[index]) and hasAnyAncestor(hasTestTag("segment:$index")), true)
            val results = mutableListOf<TextLayoutResult>()
            word.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
            Triple(bounds("segment:$index"), word.getBoundsInRoot(), results.single().layoutInput.style.fontSize)
        }

    /** Every segment inside [room], 48 tall, its word whole in its middle. */
    private fun assertContained(room: Dp) {
        val whole = bounds(TAG)
        assertEquals(room.value, whole.width.value, DP)
        assertFalse(compose.onAllNodes(hasTestTag("segments:picker")).fetchSemanticsNodes().isNotEmpty())
        segments().forEach { (segment, word) ->
            assertTrue("$segment inside $whole", segment.left >= whole.left && segment.right <= whole.right + DP.dp)
            assertEquals(TOUCH, segment.height.value, DP)
            assertTrue("$word inside $segment", word.left >= segment.left && word.right <= segment.right)
        }
    }

    @Test
    fun `where the usual room beside the words is too much, it narrows, the words and the 48 dp unchanged`() {
        show(POCO_ROOM, fontScale = 1.3f)
        assertContained(POCO_ROOM)
        val shown = segments()
        shown.forEach { (segment, _, type) ->
            assertEquals(12f, type.value, 0f)
            assertTrue("${segment.width} across", segment.width.value >= TOUCH - DP)
        }
        // The widest word has less than the usual 14 dp at each side, and at least 6.
        val (segment, word) = shown.maxBy { (_, word) -> word.width }
        val beside = (segment.width - word.width).value / 2
        assertTrue("$beside dp beside 1080p", beside < USUAL_PADDING && beside >= TIGHTEST_PADDING - DP)
    }

    @Test
    fun `where even 6 dp is too much, the words are smaller, each still 48 across while that fits`() {
        show(MOTOROLA_ROOM, fontScale = 2f)
        assertContained(MOTOROLA_ROOM)
        segments().forEach { (segment, _, type) ->
            assertEquals(10.5f, type.value, 0f)
            assertTrue("${segment.width} across", segment.width.value >= TOUCH - DP)
        }
    }

    @Test
    fun `and where that is too wide, a narrow segment may be less than 48 across, still 48 tall`() {
        show(POCO_ROOM, fontScale = 2f)
        assertContained(POCO_ROOM)
        val shown = segments()
        shown.forEach { (_, _, type) -> assertEquals(10.5f, type.value, 0f) }
        assertTrue("some are narrower than 48", shown.any { (segment) -> segment.width.value < TOUCH - DP })
    }

    @Test
    fun `where they fit as they are, nothing is squeezed`() {
        show(POCO_ROOM, fontScale = 1f)
        assertContained(POCO_ROOM)
        segments().forEach { (segment, word, type) ->
            assertEquals(12f.sp, type)
            assertTrue("${segment.width} across", segment.width.value >= TOUCH - DP)
            assertTrue(
                "the usual room beside ${word.width}",
                (segment.width - word.width).value / 2 >= USUAL_PADDING - DP,
            )
        }
    }

    private companion object {
        const val TAG = "choice"
        const val DP = .5f
        const val TOUCH = 48f
        const val USUAL_PADDING = 14f
        const val TIGHTEST_PADDING = 6f

        /** What the sources sheet leaves its filters on the POCO (393 dp) and on the owner's Motorola (421 dp). */
        val POCO_ROOM = 337.dp
        val MOTOROLA_ROOM = 365.dp

        val Six = persistentListOf("All", "4K", "1080p", "720p", "480p", "SD")
    }
}
