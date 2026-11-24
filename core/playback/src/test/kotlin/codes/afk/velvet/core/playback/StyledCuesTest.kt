package codes.afk.velvet.core.playback

import android.graphics.Typeface
import android.text.Spannable
import android.text.SpannableString
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.TrackGroup
import androidx.media3.common.Tracks
import androidx.media3.common.text.Cue
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import com.google.common.collect.ImmutableList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Subtitles whose file styles its own text (ASS/SSA) keep their look and place; the others keep only their words. */
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class StyledCuesTest {
    private val yellow = 0xFFFFFF00.toInt()
    private val red = 0xFFFF0000.toInt()

    private fun styledText(): SpannableString =
        SpannableString("Signs, and a bold word").apply {
            setSpan(ForegroundColorSpan(yellow), 0, 5, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(ForegroundColorSpan(red), 5, length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(StyleSpan(Typeface.BOLD), 13, 17, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }

    private fun assCue(text: CharSequence): Cue =
        Cue.Builder()
            .setText(text)
            .setPosition(0.25f)
            .setPositionAnchor(Cue.ANCHOR_TYPE_START)
            .setLine(0.1f, Cue.LINE_TYPE_FRACTION)
            .setLineAnchor(Cue.ANCHOR_TYPE_START)
            .setTextSize(0.06f, Cue.TEXT_SIZE_TYPE_FRACTIONAL_IGNORE_PADDING)
            .build()

    @Test
    fun `an ASS cue keeps its colours with its emphasis, where its file sets it and how big`() {
        val cue = SubtitleCueMapping.map(listOf(assCue(styledText())), styled = true).single() as SubtitleCue.Text

        assertEquals(
            listOf(
                StyledRun("Signs", color = yellow),
                StyledRun(", and a ", color = red),
                StyledRun("bold", bold = true, color = red),
                StyledRun(" word", color = red),
            ),
            cue.runs,
        )
        assertEquals(OwnLook(0.25f, CueAnchor.Start, 0.1f, CueAnchor.Start, textHeight = 0.06f, box = null), cue.own)
    }

    @Test
    fun `the box an ASS file draws behind a cue is kept`() {
        val boxed =
            SpannableString("In a box").apply {
                setSpan(BackgroundColorSpan(0x80000000.toInt()), 0, length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            }

        val cue = SubtitleCueMapping.map(listOf(assCue(boxed)), styled = true).single() as SubtitleCue.Text

        assertEquals(0x80000000.toInt(), cue.own?.box)
    }

    @Test
    fun `a styled cue that names no place stands centred at the foot, at its file's size or none`() {
        val cue = SubtitleCueMapping.map(listOf(Cue.Builder().setText("Plain").build()), styled = true).single()

        assertEquals(
            OwnLook(0.5f, CueAnchor.Middle, 0.95f, CueAnchor.End, textHeight = null, box = null),
            (cue as SubtitleCue.Text).own,
        )
    }

    @Test
    fun `text from a file that does not style its own has no look of its own and no colours`() {
        val cue = SubtitleCueMapping.map(listOf(assCue(styledText())), styled = false).single() as SubtitleCue.Text

        assertNull(cue.own)
        assertTrue(cue.runs.all { it.color == null })
    }

    @Test
    fun `the subtitles showing style their own text only when they are ASS, read or parsed while extracting`() {
        assertTrue(tracksShowing(Format.Builder().setSampleMimeType(MimeTypes.TEXT_SSA).build()).showsStyledText())
        val parsed =
            Format.Builder().setSampleMimeType(MimeTypes.APPLICATION_MEDIA3_CUES).setCodecs(MimeTypes.TEXT_SSA).build()
        assertTrue(tracksShowing(parsed).showsStyledText())
        assertFalse(
            tracksShowing(Format.Builder().setSampleMimeType(MimeTypes.APPLICATION_SUBRIP).build()).showsStyledText()
        )
        assertFalse(
            tracksShowing(Format.Builder().setSampleMimeType(MimeTypes.TEXT_SSA).build(), selected = false)
                .showsStyledText()
        )
    }

    @Test
    fun `the tracker keeps an ASS track's look, and forgets it with the media`() {
        val tracker = CueTracker()
        tracker.onTracksChanged(tracksShowing(Format.Builder().setSampleMimeType(MimeTypes.TEXT_SSA).build()))

        tracker.onCues(CueGroup(ImmutableList.of(assCue("Sign")), 0))
        assertTrue((tracker.state.value.cues.single() as SubtitleCue.Text).own != null)

        tracker.reset()
        tracker.onCues(CueGroup(ImmutableList.of(assCue("Line")), 0))
        assertNull((tracker.state.value.cues.single() as SubtitleCue.Text).own)
    }

    private fun tracksShowing(format: Format, selected: Boolean = true): Tracks {
        val group = TrackGroup(format.buildUpon().setId("text").build())
        val text = Tracks.Group(group, false, intArrayOf(C.FORMAT_HANDLED), booleanArrayOf(selected))
        return Tracks(ImmutableList.of(text))
    }
}
