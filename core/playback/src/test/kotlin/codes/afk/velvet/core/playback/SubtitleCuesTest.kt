package codes.afk.velvet.core.playback

import android.graphics.Bitmap
import android.graphics.Typeface
import android.text.Spannable
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import androidx.annotation.OptIn
import androidx.media3.common.VideoSize
import androidx.media3.common.text.Cue
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import com.google.common.collect.ImmutableList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** What the player's cues become: Velvet's own text and bitmap cues, with no Media3 type left. */
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class SubtitleCuesTest {
    private fun textCue(text: CharSequence) = Cue.Builder().setText(text).build()

    private fun bitmap(width: Int = 100, height: Int = 20) = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)

    @Test
    fun `a text cue keeps its words`() {
        val cue = SubtitleCueMapping.map(listOf(textCue("Hello there"))).single() as SubtitleCue.Text

        assertEquals("Hello there", cue.runs.joinToString("") { it.text })
    }

    @Test
    fun `italic and bold spans become styled runs, colours are left to Velvet's own style`() {
        val spannable = SpannableString("Not italic, italic, bold")
        spannable.setSpan(StyleSpan(Typeface.ITALIC), 12, 18, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        spannable.setSpan(StyleSpan(Typeface.BOLD), 20, 24, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        spannable.setSpan(ForegroundColorSpan(0xFFFF0000.toInt()), 0, 3, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)

        val cue = SubtitleCueMapping.map(listOf(textCue(spannable))).single() as SubtitleCue.Text

        assertEquals(
            listOf(
                StyledRun("Not italic, ", bold = false, italic = false),
                StyledRun("italic", bold = false, italic = true),
                StyledRun(", ", bold = false, italic = false),
                StyledRun("bold", bold = true, italic = false),
            ),
            cue.runs,
        )
    }

    @Test
    fun `a cue with no words is dropped`() {
        assertTrue(SubtitleCueMapping.map(listOf(textCue(""))).isEmpty())
    }

    @Test
    fun `a bitmap cue is placed as fractions of the video frame`() {
        val picture = bitmap()
        val cue =
            Cue.Builder()
                .setBitmap(picture)
                .setPosition(0.25f)
                .setPositionAnchor(Cue.ANCHOR_TYPE_START)
                .setLine(0.8f, Cue.LINE_TYPE_FRACTION)
                .setLineAnchor(Cue.ANCHOR_TYPE_START)
                .setSize(0.5f)
                .setBitmapHeight(0.1f)
                .build()

        val image = SubtitleCueMapping.map(listOf(cue)).single() as SubtitleCue.Image

        assertEquals(picture, image.bitmap)
        assertEquals(0.25f, image.left, 0.001f)
        assertEquals(0.8f, image.top, 0.001f)
        assertEquals(0.5f, image.width, 0.001f)
        assertEquals(0.1f, image.height, 0.001f)
    }

    @Test
    fun `a bitmap anchored in the middle or at the end is placed from its anchor`() {
        val cue =
            Cue.Builder()
                .setBitmap(bitmap())
                .setPosition(0.5f)
                .setPositionAnchor(Cue.ANCHOR_TYPE_MIDDLE)
                .setLine(0.9f, Cue.LINE_TYPE_FRACTION)
                .setLineAnchor(Cue.ANCHOR_TYPE_END)
                .setSize(0.4f)
                .setBitmapHeight(0.1f)
                .build()

        val image = SubtitleCueMapping.map(listOf(cue)).single() as SubtitleCue.Image

        assertEquals(0.3f, image.left, 0.001f)
        assertEquals(0.8f, image.top, 0.001f)
    }

    @Test
    fun `a bitmap without a position sits centred at the bottom`() {
        val cue = Cue.Builder().setBitmap(bitmap(width = 200, height = 50)).build()

        val image = SubtitleCueMapping.map(listOf(cue)).single() as SubtitleCue.Image

        assertEquals((1f - image.width) / 2f, image.left, 0.001f)
        assertEquals(1f - image.height, image.top, 0.001f)
    }

    @Test
    fun `the tracker publishes the cues the player shows and clears them when they go`() {
        val tracker = CueTracker()
        assertEquals(SubtitleCues.None, tracker.state.value)

        tracker.onCues(CueGroup(ImmutableList.of(textCue("Hi")), 0))
        assertEquals(1, tracker.state.value.cues.size)

        tracker.onCues(CueGroup.EMPTY_TIME_ZERO)
        assertTrue(tracker.state.value.cues.isEmpty())
    }

    @Test
    fun `the tracker knows the shape of the picture, for placing bitmap cues`() {
        val tracker = CueTracker()
        assertNull(tracker.state.value.videoAspectRatio)

        tracker.onVideoSizeChanged(VideoSize(1920, 800, 1f))
        assertEquals(2.4f, tracker.state.value.videoAspectRatio!!, 0.001f)

        tracker.onVideoSizeChanged(VideoSize(1440, 1080, 4f / 3f))
        assertEquals(1440f * (4f / 3f) / 1080f, tracker.state.value.videoAspectRatio!!, 0.001f)

        tracker.onVideoSizeChanged(VideoSize.UNKNOWN)
        assertNull(tracker.state.value.videoAspectRatio)
    }

    @Test
    fun `reset forgets the cues and the picture of the last media`() {
        val tracker = CueTracker()
        tracker.onVideoSizeChanged(VideoSize(1920, 1080, 1f))
        tracker.onCues(CueGroup(ImmutableList.of(textCue("Hi")), 0))

        tracker.reset()

        assertEquals(SubtitleCues.None, tracker.state.value)
    }
}
