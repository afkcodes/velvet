package codes.afk.velvet.feature.player.ui.phone

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import codes.afk.velvet.feature.player.ChapterJump
import codes.afk.velvet.feature.player.ChaptersUi
import codes.afk.velvet.feature.player.PlayerActions
import codes.afk.velvet.feature.player.R
import codes.afk.velvet.feature.player.ui.name

/**
 * Where the list goes on past an edge, its rows fade out over the half row before it: a row the scroll cuts there is
 * gone before its cut, and a row resting whole at the edge keeps its words, which stand in its middle, legible.
 */
private val EdgeFade = ItemHeight / 2

private const val CHAPTER_ROW = "chapter"

/**
 * Chapters (More's row): the file's chapters, each with its name (its place for one the file leaves unnamed) and where
 * it starts in a column, the one playing lit and ticked. More than five scroll in the popover, which opens with the one
 * playing in the middle. A tap plays from that chapter's start, and the popover goes.
 */
@Composable
internal fun ColumnScope.ChapterChoices(chapters: ChaptersUi, actions: PlayerActions) {
    val resources = LocalResources.current
    PopLabel(stringResource(R.string.player_chapters))
    val list = rememberLazyListState(firstChapterShown(chapters.current, chapters.list.size))
    LazyColumn(
        Modifier.fillMaxWidth().heightIn(max = MostRowsHeight).fadeWhereItGoesOn(list).testTag("player:chapters"),
        list,
    ) {
        itemsIndexed(chapters.list, key = { _, chapter -> chapter.startMs }, contentType = { _, _ -> CHAPTER_ROW }) {
            index,
            chapter ->
            MenuItem(
                chapter.name(index, resources),
                chapter.time,
                on = index == chapters.current,
                onClick = { actions.transport.onChapter(ChapterJump.To(index)) },
                modifier = Modifier.testTag("player:chapter-$index"),
                tickColumn = true,
            )
        }
    }
}

/**
 * The first of the [count] chapters the list shows when it opens: the one playing ([current]) in the middle of its rows
 * where it can be, else the list at that end; from the top before the first chapter.
 */
internal fun firstChapterShown(current: Int?, count: Int): Int =
    if (current == null) 0 else (current - MOST_ROWS / 2).coerceIn(0, (count - MOST_ROWS).coerceAtLeast(0))

/**
 * Where the list goes on past its top or its foot, the rows fade out toward that edge instead of ending on a hard line,
 * so the lit row's light and rounded corners are never cut square; an edge with nothing past it does not fade. The fade
 * deepens with the first half row scrolled past, so it never jumps in. Read while drawing: a scroll recomposes nothing.
 */
private fun Modifier.fadeWhereItGoesOn(list: LazyListState): Modifier = graphicsLayer {
    compositingStrategy = CompositingStrategy.Offscreen
}
    .drawWithCache {
        val fade = EdgeFade.toPx()
        val band = Size(size.width, fade)
        val footTop = size.height - fade
        val top = Brush.verticalGradient(0f to Color.Black, 1f to Color.Transparent, startY = 0f, endY = fade)
        val foot =
            Brush.verticalGradient(0f to Color.Transparent, 1f to Color.Black, startY = footTop, endY = size.height)
        onDrawWithContent {
            drawContent()
            val above = list.pastTop(fade)
            val below = list.pastFoot(fade)
            if (above > 0f) drawRect(top, size = band, alpha = above, blendMode = BlendMode.DstOut)
            if (below > 0f) {
                drawRect(foot, Offset(0f, footTop), band, alpha = below, blendMode = BlendMode.DstOut)
            }
        }
    }

/** How much of [fade] the list has past its top, 0 to 1: whole once a row is out of sight above. */
private fun LazyListState.pastTop(fade: Float): Float =
    if (firstVisibleItemIndex > 0) 1f else (firstVisibleItemScrollOffset / fade).coerceAtMost(1f)

/** How much of [fade] the list has past its foot, 0 to 1: whole while a row is out of sight below. */
private fun LazyListState.pastFoot(fade: Float): Float {
    val info = layoutInfo
    val last = info.visibleItemsInfo.lastOrNull() ?: return 0f
    val past =
        if (last.index < info.totalItemsCount - 1) fade
        else (last.offset + last.size - info.viewportEndOffset).toFloat()
    return (past / fade).coerceIn(0f, 1f)
}
