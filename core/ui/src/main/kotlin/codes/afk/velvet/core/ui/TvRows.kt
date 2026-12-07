package codes.afk.velvet.core.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.VelvetMotion
import kotlinx.coroutines.flow.collectLatest

/** The stack scrolls only to pin the focused row, never because a card asks to be brought into view. */
@OptIn(ExperimentalFoundationApi::class)
private val PinRowsOnly =
    object : BringIntoViewSpec {
        override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = 0f
    }

/**
 * The stack of [rowCount] rows under a TV screen's hero (`.th-rows`). The row focus is in stands [top] from the top of
 * the screen: focus moving to another row glides it there, and the rows above it fade out, so they never cross the
 * hero's words. While focus is on the hero ([TvRowsState.rest]) the first row stands there. Up from the first row calls
 * [navRequester] to reach the hero; [contentRequester] puts focus back on the card the viewer left. The stack is as
 * tall as the screen so that the light of a focused card is never clipped, and it lays out rows a little past the
 * screen's foot ([BelowTheFoot]): the row under the focused one is off the screen, but there, so Down goes into it onto
 * the card it remembers, as into any row (a row only composed as focus searches for it comes up empty). A row wholly
 * past the screen's foot is laid out but not drawn: nothing of it would show, and a television's frame has no time for
 * a row of cards it never shows.
 *
 * [row] draws row `index`; it is a `TvCardRow` (so it keeps its own place) or any other focusable content.
 */
@Composable
public fun TvRows(
    rowCount: Int,
    rowKey: (Int) -> Any,
    state: TvRowsState,
    top: Dp,
    navRequester: FocusRequester,
    contentRequester: FocusRequester,
    modifier: Modifier = Modifier,
    row: @Composable (index: Int) -> Unit,
) {
    LaunchedEffect(state) {
        // Latest: a new target replaces a glide still under way, and a glide cut short by an instant scroll (focus
        // restored to a row) never stops the stack from following focus.
        snapshotFlow { state.pinnedRow }.collectLatest { state.list.animateScrollToItem(it) }
    }
    val belowPx = with(LocalDensity.current) { BelowTheFoot.roundToPx() }
    CompositionLocalProvider(LocalBringIntoViewSpec provides PinRowsOnly) {
        LazyColumn(
            modifier =
                modifier
                    .onPreviewKeyEvent { event ->
                        val up = event.type == KeyEventType.KeyDown && event.key == Key.DirectionUp
                        up && state.focusedRow == 0 && navRequester.requestFocus()
                    }
                    .onFocusChanged { if (it.hasFocus) state.browse() }
                    .focusRequester(contentRequester)
                    .focusRestorer()
                    .reachBelowTheFoot(),
            state = state.list,
            contentPadding = PaddingValues(top = top),
        ) {
            items(rowCount, key = rowKey, contentType = { ROW_CONTENT_TYPE }) { index ->
                FocusTracked(index, state, belowPx) { row(index) }
            }
            // Room after the last row, so that it too can be pinned at the top.
            item(key = END_KEY, contentType = END_KEY) { Spacer(Modifier.fillParentMaxHeight()) }
        }
    }
}

/** How far past the screen's foot the stack lays out rows: past the gap under the shortest focused row. */
private val BelowTheFoot = 120.dp

/** The stack's rows are laid out [BelowTheFoot] past its foot, which it reports as its own. */
private fun Modifier.reachBelowTheFoot(): Modifier = layout { measurable, constraints ->
    val below = if (constraints.hasBoundedHeight) BelowTheFoot.roundToPx() else 0
    val stack = measurable.measure(constraints.copy(maxHeight = constraints.maxHeight + below))
    layout(stack.width, (stack.height - below).coerceAtLeast(constraints.minHeight)) { stack.place(0, 0) }
}

private const val END_KEY = "tv-rows:end"
private const val ROW_CONTENT_TYPE = "row"
private const val PAST_ROW_ALPHA = 0f

/** A row's words and cards do not overlap one another: it fades drawn straight onto the screen, with no buffer. */
private val NoBuffer = CompositingStrategy.ModulateAlpha

/**
 * Tells [state] when focus enters row [index], fades the row out while focus is on a later one, and draws nothing of it
 * while it stands wholly past the screen's foot (the stack lays out [belowPx] beyond it).
 */
@Composable
private fun FocusTracked(index: Int, state: TvRowsState, belowPx: Int, content: @Composable () -> Unit) {
    val past by remember(index, state) { derivedStateOf { index < state.focusedRow } }
    val unseen by remember(index, state, belowPx) { derivedStateOf { state.isPastTheFoot(index, belowPx) } }
    val alpha =
        animateFloatAsState(
            targetValue = if (past) PAST_ROW_ALPHA else 1f,
            animationSpec = tween(VelvetMotion.DimMillis, easing = VelvetMotion.standardEasing),
            label = "pastRow",
        )
    Box(
        Modifier.onFocusChanged { if (it.hasFocus) state.focusedRow = index }
            .graphicsLayer {
                this.alpha = alpha.value
                compositingStrategy = NoBuffer
            }
            .drawWithContent { if (!unseen) drawContent() }
    ) {
        content()
    }
}

/** Whether row [index] starts at or past the screen's foot, [belowPx] above the foot of the stack's layout. */
private fun TvRowsState.isPastTheFoot(index: Int, belowPx: Int): Boolean {
    val layout = list.layoutInfo
    val row = layout.visibleItemsInfo.firstOrNull { it.index == index } ?: return false
    // Offsets count from the end of the padding above the rows, as the viewport's end does.
    return row.offset >= layout.viewportEndOffset - belowPx
}
