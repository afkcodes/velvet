package codes.afk.velvet.core.playback

import android.graphics.Bitmap
import android.graphics.Typeface
import android.text.Spanned
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import androidx.annotation.OptIn
import androidx.media3.common.text.Cue
import androidx.media3.common.util.UnstableApi

/**
 * Media3's cues as Velvet's: text and pictures with the placement a screen needs. Text from a file that styles its own
 * ([styled]: ASS/SSA) keeps its colours, its box and where and how big the file sets it; any other text keeps only its
 * words and their emphasis.
 */
@OptIn(UnstableApi::class)
internal object SubtitleCueMapping {
    fun map(cues: List<Cue>, styled: Boolean = false): List<SubtitleCue> = cues.mapNotNull { cueOf(it, styled) }

    private fun cueOf(cue: Cue, styled: Boolean): SubtitleCue? {
        val bitmap = cue.bitmap
        val text = cue.text
        return when {
            bitmap != null -> imageOf(cue, bitmap)
            text != null && text.isNotEmpty() ->
                SubtitleCue.Text(runsOf(text, styled), own = if (styled) ownLookOf(cue, text) else null)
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

    /**
     * Where and how big a styled file sets [cue]. Media3's ASS reader places every cue (its alignment, or its `\pos`)
     * as fractions of the frame; one that says nothing stands as ASS's default does, centred at the foot.
     */
    private fun ownLookOf(cue: Cue, text: CharSequence): OwnLook {
        val placedY = cue.lineType == Cue.LINE_TYPE_FRACTION && cue.line != Cue.DIMEN_UNSET
        val sized = cue.textSizeType != Cue.TYPE_UNSET && cue.textSize != Cue.DIMEN_UNSET
        val box = (text as? Spanned)?.getSpans(0, text.length, BackgroundColorSpan::class.java)?.firstOrNull()
        return OwnLook(
            x = cue.position.takeIf { it != Cue.DIMEN_UNSET } ?: CENTRE,
            xAnchor = if (cue.position != Cue.DIMEN_UNSET) anchorOf(cue.positionAnchor) else CueAnchor.Middle,
            y = if (placedY) cue.line else DEFAULT_FOOT,
            yAnchor = if (placedY) anchorOf(cue.lineAnchor) else CueAnchor.End,
            textHeight = cue.textSize.takeIf { sized },
            box = box?.backgroundColor,
        )
    }

    private fun anchorOf(type: Int): CueAnchor =
        when (type) {
            Cue.ANCHOR_TYPE_MIDDLE -> CueAnchor.Middle
            Cue.ANCHOR_TYPE_END -> CueAnchor.End
            else -> CueAnchor.Start
        }

    /**
     * The text split wherever its emphasis (and, for a [styled] file, its colour) changes, with neighbours that look
     * the same joined.
     */
    private fun runsOf(text: CharSequence, styled: Boolean): List<StyledRun> {
        val plain = text.toString()
        val spanned = text as? Spanned
        val spans = spanned?.getSpans(0, text.length, Any::class.java)?.filter { it.counts(styled) }.orEmpty()
        if (spanned == null || spans.isEmpty()) return listOf(StyledRun(plain))
        val edges =
            (listOf(0, plain.length) + spans.flatMap { listOf(spanned.getSpanStart(it), spanned.getSpanEnd(it)) })
                .filter { it in 0..plain.length }
                .distinct()
                .sorted()
        val runs = mutableListOf<StyledRun>()
        for ((start, end) in edges.zipWithNext()) {
            val covering = spans.filter { spanned.getSpanStart(it) <= start && spanned.getSpanEnd(it) >= end }
            val run = runOf(plain.substring(start, end), covering)
            val last = runs.lastOrNull()
            if (last != null && last.looksLike(run)) runs[runs.lastIndex] = last.copy(text = last.text + run.text)
            else runs += run
        }
        return runs
    }

    /** Emphasis always counts; colour only where the file styles its own text. */
    private fun Any.counts(styled: Boolean): Boolean = this is StyleSpan || (styled && this is ForegroundColorSpan)

    private fun runOf(text: String, covering: List<Any>): StyledRun {
        val styles = covering.filterIsInstance<StyleSpan>().map { it.style }
        return StyledRun(
            text,
            bold = styles.any { it == Typeface.BOLD || it == Typeface.BOLD_ITALIC },
            italic = styles.any { it == Typeface.ITALIC || it == Typeface.BOLD_ITALIC },
            color = covering.filterIsInstance<ForegroundColorSpan>().lastOrNull()?.foregroundColor,
        )
    }

    private fun StyledRun.looksLike(other: StyledRun): Boolean =
        bold == other.bold && italic == other.italic && color == other.color

    /** A picture that says nothing about its size is shown at a tenth of the frame's height. */
    private const val DEFAULT_PICTURE_HEIGHT = 0.1f

    private const val CENTRE = 0.5f

    /** Where ASS puts a cue that names no place: its foot at 95 % of the frame (Media3's reading of alignment 2). */
    private const val DEFAULT_FOOT = 0.95f
}
