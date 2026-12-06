package codes.afk.velvet.core.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.Dp
import codes.afk.velvet.core.designsystem.perf.PerfSwitch
import codes.afk.velvet.core.designsystem.perf.PerfSwitches
import codes.afk.velvet.core.designsystem.theme.VelvetMotion
import kotlinx.coroutines.flow.collectLatest

/** The stack scrolls only to pin the focused row, never because a card asks to be brought into view. */
@OptIn(ExperimentalFoundationApi::class)
private val PinRowsOnly =
    object : BringIntoViewSpec {
        override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = 0f
    }

/**
 * The stack of [rowCount] rows under a TV screen's hero. While the viewer browses the rows ([TvRowsState.isBrowsing]),
 * focus moving to a row glides it to [browsingInset] from the top of the screen, high enough that the whole of a
 * focused card and its light show, and the rows above it fade out (as in the prototype), so they never cross the hero
 * text. While focus is on the hero ([TvRowsState.rest]) the first row stands at [restInset], peeking under it. Up from
 * the first row calls [navRequester] to reach the hero; [contentRequester] puts focus back on the card the user left.
 * The stack is as tall as the screen so that the light of a focused card is never clipped.
 *
 * [row] draws row `index`; it is a `TvCardRow` (so it keeps its own place) or any other focusable content.
 */
@Composable
public fun TvRows(
    rowCount: Int,
    rowKey: (Int) -> Any,
    state: TvRowsState,
    restInset: Dp,
    browsingInset: Dp,
    navRequester: FocusRequester,
    contentRequester: FocusRequester,
    modifier: Modifier = Modifier,
    row: @Composable (index: Int) -> Unit,
) {
    LaunchedEffect(state) {
        // Latest: a new target replaces a glide still under way, and a glide cut short by an instant scroll (focus
        // restored to a row) never stops the stack from following focus.
        snapshotFlow { state.pinnedItem }.collectLatest { state.list.animateScrollToItem(it) }
    }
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
                    .focusRestorer(),
            state = state.list,
            contentPadding = PaddingValues(top = browsingInset),
        ) {
            // The room above the first row at rest: pinned to the top of the stack, it puts the first row at restInset.
            item(key = REST_KEY, contentType = REST_KEY) { Spacer(Modifier.height(restInset - browsingInset)) }
            items(rowCount, key = rowKey, contentType = { ROW_CONTENT_TYPE }) { index ->
                FocusTracked(index, state) { row(index) }
            }
            // Room after the last row, so that it too can be pinned at browsingInset.
            item(key = END_KEY, contentType = END_KEY) { Spacer(Modifier.fillParentMaxHeight()) }
        }
    }
}

private const val REST_KEY = "tv-rows:rest"
private const val END_KEY = "tv-rows:end"
private const val ROW_CONTENT_TYPE = "row"
private const val PAST_ROW_ALPHA = 0f

/** Tells [state] when focus enters row [index], and fades the row out while focus is on a later one. */
@Composable
private fun FocusTracked(index: Int, state: TvRowsState, content: @Composable () -> Unit) {
    val past by remember(index, state) { derivedStateOf { index < state.focusedRow } }
    val alpha =
        animateFloatAsState(
            targetValue = if (past) PAST_ROW_ALPHA else 1f,
            animationSpec = tween(VelvetMotion.DimMillis, easing = VelvetMotion.standardEasing),
            label = "pastRow",
        )
    Box(
        Modifier.onFocusChanged { if (it.hasFocus) state.focusedRow = index }
            .graphicsLayer {
                // Without the fade (only in the profile build's TV Home bisect, tools/tv-home-bisect.md) a row goes and
                // comes back at once.
                this.alpha =
                    if (PerfSwitches.isOn(PerfSwitch.RowsFade)) alpha.value else if (past) PAST_ROW_ALPHA else 1f
            }
    ) {
        content()
    }
}
