package codes.afk.velvet.feature.player.ui

import android.content.res.Resources
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import codes.afk.velvet.feature.player.ChapterUi
import codes.afk.velvet.feature.player.R
import kotlinx.collections.immutable.ImmutableList

/** The gap a chapter's start cuts in the seek bar's line, through the played part and the buffer alike. */
private val ChapterGap = 2.dp

/**
 * Draws [bar], the seek bar's line (its track, buffer and played part, from [top], [height] tall), with a gap where
 * each of [chapters] starts on a video [durationMs] long: no new colour, the film shows through. A chapter at the very
 * start or end cuts nothing, and nothing is cut while the length is unknown. The thumb is drawn after, whole. Allocates
 * nothing: it runs in the bar's draw.
 */
internal inline fun DrawScope.withChapterGaps(
    chapters: ImmutableList<ChapterUi>,
    durationMs: Long?,
    top: Float,
    height: Float,
    bar: DrawScope.() -> Unit,
) {
    val duration = durationMs?.takeIf { it > 0 }
    if (duration == null || chapters.isEmpty()) return bar()
    val half = ChapterGap.toPx() / 2f
    val canvas = drawContext.canvas
    canvas.save()
    for (index in chapters.indices) {
        val x = size.width * (chapters[index].startMs.toFloat() / duration)
        if (x - half > 0f && x + half < size.width)
            canvas.clipRect(x - half, top, x + half, top + height, ClipOp.Difference)
    }
    bar()
    canvas.restore()
}

/** The title of the chapter [positionMs] is in, when the file names it; null before the first and for one unnamed. */
internal fun chapterTitleAt(chapters: ImmutableList<ChapterUi>, positionMs: Long): String? =
    chapters.lastOrNull { it.startMs <= positionMs }?.title

/** A chapter's name in a list: its own, else its place, "Chapter 3" for the one at [index] 2. */
internal fun ChapterUi.name(index: Int, resources: Resources): String =
    title ?: resources.getString(R.string.player_chapter_number, index + 1)
