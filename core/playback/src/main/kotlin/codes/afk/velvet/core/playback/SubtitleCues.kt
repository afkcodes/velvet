package codes.afk.velvet.core.playback

import android.graphics.Bitmap
import android.graphics.Typeface
import android.text.Spanned
import android.text.style.StyleSpan
import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.text.Cue
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** A stretch of subtitle text with the emphasis the subtitle file gave it. Colours and fonts are Velvet's to choose. */
public data class StyledRun(val text: String, val bold: Boolean = false, val italic: Boolean = false)

/** One thing to draw as a subtitle: a block of text (SRT, WebVTT, TTML, ASS) or a picture (PGS, VobSub, DVB). */
public sealed interface SubtitleCue {
    /** Text, in the order it reads; the screen lays it out in Velvet's subtitle style. */
    public data class Text(val runs: List<StyledRun>) : SubtitleCue

    /**
     * A picture the file positions itself. [left], [top], [width] and [height] are fractions (0 to 1) of the video
     * frame, not of the screen, which may show bars around it: see [SubtitleCues.videoAspectRatio].
     */
    public class Image(
        public val bitmap: Bitmap,
        public val left: Float,
        public val top: Float,
        public val width: Float,
        public val height: Float,
    ) : SubtitleCue
}

/**
 * The subtitles to show right now. Empty when none is selected or nothing is said at this moment.
 *
 * @property videoAspectRatio width over height of the picture as displayed, or null until it is known; a screen needs
 *   it to find the video frame inside its own bounds when it draws [SubtitleCue.Image]s.
 */
public data class SubtitleCues(val cues: List<SubtitleCue>, val videoAspectRatio: Float?) {
    public companion object {
        public val None: SubtitleCues = SubtitleCues(emptyList(), videoAspectRatio = null)
    }
}

/**
 * Follows the player's cues and the shape of its picture. Runs on the main thread, where the player's events arrive.
 */
@OptIn(UnstableApi::class)
internal class CueTracker : Player.Listener {
    private val mutableState = MutableStateFlow(SubtitleCues.None)

    val state: StateFlow<SubtitleCues>
        get() = mutableState

    override fun onCues(cueGroup: CueGroup) {
        mutableState.value = mutableState.value.copy(cues = SubtitleCueMapping.map(cueGroup.cues))
    }

    override fun onVideoSizeChanged(videoSize: VideoSize) {
        val ratio =
            if (videoSize.width == 0 || videoSize.height == 0) null
            else videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height
        mutableState.value = mutableState.value.copy(videoAspectRatio = ratio)
    }

    /** Forgets the cues and the picture of the last media. */
    fun reset() {
        mutableState.value = SubtitleCues.None
    }
}

/** Media3's cues as Velvet's: only text and pictures with the placement a screen needs. */
@OptIn(UnstableApi::class)
internal object SubtitleCueMapping {
    fun map(cues: List<Cue>): List<SubtitleCue> = cues.mapNotNull(::cueOf)

    private fun cueOf(cue: Cue): SubtitleCue? {
        val bitmap = cue.bitmap
        val text = cue.text
        return when {
            bitmap != null -> imageOf(cue, bitmap)
            text != null && text.isNotEmpty() -> SubtitleCue.Text(runsOf(text))
            else -> null
        }
    }

    private fun imageOf(cue: Cue, bitmap: Bitmap): SubtitleCue.Image {
        val aspect = bitmap.width.toFloat() / bitmap.height.coerceAtLeast(1)
        val height = cue.bitmapHeight.takeIf { it != Cue.DIMEN_UNSET } ?: DEFAULT_PICTURE_HEIGHT
        val width = cue.size.takeIf { it != Cue.DIMEN_UNSET } ?: (height * aspect).coerceAtMost(1f)
        val left = placed(cue.position, cue.positionAnchor, width) ?: ((1f - width) / 2f)
        val top =
            if (cue.lineType == Cue.LINE_TYPE_FRACTION) placed(cue.line, cue.lineAnchor, height) ?: (1f - height)
            else 1f - height
        return SubtitleCue.Image(bitmap, left, top, width, height)
    }

    /** The start of an extent of [extent] whose [anchor] point sits at [at]; null when the file gave no position. */
    private fun placed(at: Float, anchor: Int, extent: Float): Float? =
        if (at == Cue.DIMEN_UNSET) {
            null
        } else {
            when (anchor) {
                Cue.ANCHOR_TYPE_MIDDLE -> at - extent / 2f
                Cue.ANCHOR_TYPE_END -> at - extent
                else -> at
            }
        }

    /** The text split wherever its emphasis changes, with neighbours of the same emphasis joined. */
    private fun runsOf(text: CharSequence): List<StyledRun> {
        val plain = text.toString()
        val spans = (text as? Spanned)?.getSpans(0, text.length, StyleSpan::class.java).orEmpty()
        if (spans.isEmpty()) return listOf(StyledRun(plain))
        val spanned = text as Spanned
        val edges =
            (listOf(0, plain.length) + spans.flatMap { listOf(spanned.getSpanStart(it), spanned.getSpanEnd(it)) })
                .filter { it in 0..plain.length }
                .distinct()
                .sorted()
        val runs = mutableListOf<StyledRun>()
        for ((start, end) in edges.zipWithNext()) {
            val covering = spans.filter { spanned.getSpanStart(it) <= start && spanned.getSpanEnd(it) >= end }
            val run =
                StyledRun(
                    plain.substring(start, end),
                    bold = covering.any { it.style == Typeface.BOLD || it.style == Typeface.BOLD_ITALIC },
                    italic = covering.any { it.style == Typeface.ITALIC || it.style == Typeface.BOLD_ITALIC },
                )
            val last = runs.lastOrNull()
            if (last != null && last.bold == run.bold && last.italic == run.italic) {
                runs[runs.lastIndex] = last.copy(text = last.text + run.text)
            } else {
                runs += run
            }
        }
        return runs
    }

    /** A picture that says nothing about its size is shown at a tenth of the frame's height. */
    private const val DEFAULT_PICTURE_HEIGHT = 0.1f
}
