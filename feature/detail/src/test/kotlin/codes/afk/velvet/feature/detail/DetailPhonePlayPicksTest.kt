package codes.afk.velvet.feature.detail

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.testing.ScreenshotTest
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.feature.detail.preview.DetailSamples
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * The Play picks row on the phone, on the POCO (393 dp) and wider phones such as the Motorola, at the viewer's usual
 * size and at 130 % and 200 %: nothing in it is ellipsized or cut, the size stays whole ("78.9 GB" on one line), and
 * the count ("6 sources ›") never lies over anything else; it is beside the words while they fit unwrapped and under
 * them when not, inside the row, which is its target.
 */
@Config(qualifiers = "w393dp-h873dp-440dpi")
class DetailPhonePlayPicksTest : ScreenshotTest() {
    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    private fun show() {
        compose.setContent { DetailPhoneHost(DetailSamples.movieResuming, RecordingDetailActions()) }
        // Play at the top, so the row is in the window at any size.
        compose.onNodeWithTag("detail:list").performScrollToKey("actions")
        compose.waitForIdle()
    }

    @Test
    fun atTheUsualSizeTheCountIsBesideTheWords() {
        show()
        assertEquals(Count.Beside, laidOutWhole())
    }

    @Test
    @Config(fontScale = 1.3f)
    fun at130PercentNothingIsCutShort() {
        show()
        laidOutWhole()
    }

    @Test
    @Config(fontScale = 2f)
    fun at200PercentOnThePocoTheCountGoesUnderTheWords() {
        show()
        assertEquals(Count.Under, laidOutWhole())
    }

    /** The Motorola's 1264 px at 3x. */
    @Test
    @Config(qualifiers = "w421dp-h926dp-480dpi", fontScale = 2f)
    fun at200PercentOnTheMotoNothingIsCutShort() {
        show()
        laidOutWhole()
    }

    /** The same 1264 px at 2.75x. */
    @Test
    @Config(qualifiers = "w460dp-h1011dp-440dpi", fontScale = 2f)
    fun at200PercentOnAWiderPhoneNothingIsCutShort() {
        show()
        laidOutWhole()
    }

    private enum class Count {
        Beside,
        Under,
    }

    /**
     * Checks the row: each of its words whole, the size on one line, the count over none of the rest and inside the
     * row, the row a target of at least 48 dp. Says where the count went.
     */
    private fun laidOutWhole(): Count {
        listOf(EYEBROW, WHAT, MADE, READY, SIZE_VALUE, SIZE_UNIT, COUNT, SOURCES).forEach {
            compose.assertLaidOutWhole(inRow(hasText(it)))
        }
        listOf(SIZE_VALUE, SIZE_UNIT).forEach {
            assertEquals("\"$it\" on one line", 1, compose.assertLaidOutWhole(inRow(hasText(it))).lineCount)
        }
        val value = compose.boundsOf(inRow(hasText(SIZE_VALUE)))
        val unit = compose.boundsOf(inRow(hasText(SIZE_UNIT)))
        assertTrue("the unit after its number: $value, $unit", unit.left >= value.right - SLACK)
        assertEquals("on its number's line", value.bottom.value, unit.bottom.value, SLACK.value)

        val row = compose.boundsOf(hasTestTag("btn:sources"))
        val count = compose.boundsOf(hasTestTag("picks:count"))
        val size = compose.boundsOf(hasTestTag("picks:size"))
        val what = compose.boundsOf(inRow(hasText(WHAT)))
        val rest = listOf(EYEBROW, WHAT, MADE, READY).map { compose.boundsOf(inRow(hasText(it))) } + size
        rest.forEach { assertFalse("the count over something: $count, $it", count overlaps it) }
        assertTrue("the count inside its row: $count, $row", count.left >= row.left && count.right <= row.right)
        assertTrue("and inside its height: $count, $row", count.top >= row.top && count.bottom <= row.bottom)
        assertTrue("the row a 48 dp target: $row", row.height >= TARGET)
        (rest + count).forEach { assertTrue("inside the row: $it, $row", it.right <= row.right + SLACK) }

        return if (count.left >= maxOf(what.right, size.right)) {
            assertTrue("beside the words, at the row's end", abs((row.right - count.right).value) <= SLACK.value)
            Count.Beside
        } else {
            assertTrue("under the words: $count, $size", count.top >= size.bottom)
            assertEquals("at their start", what.left.value, count.left.value, SLACK.value)
            Count.Under
        }
    }

    private fun inRow(matcher: SemanticsMatcher): SemanticsMatcher =
        matcher and hasAnyAncestor(hasTestTag("btn:sources"))

    private companion object {
        const val EYEBROW = "PLAY PICKS"
        const val WHAT = "2160p · Dolby Vision · Atmos"
        const val MADE = "REMUX"
        const val READY = "Ready"
        const val SIZE_VALUE = "78.9"
        const val SIZE_UNIT = " GB"
        const val COUNT = "6"
        const val SOURCES = "sources"
        val TARGET = 48.dp
        val SLACK = 0.5.dp
    }
}
