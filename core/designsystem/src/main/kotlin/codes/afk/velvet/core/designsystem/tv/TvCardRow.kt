package codes.afk.velvet.core.designsystem.tv

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.offset
import codes.afk.velvet.core.designsystem.focus.CardKind
import codes.afk.velvet.core.designsystem.focus.CardLightReach
import codes.afk.velvet.core.designsystem.focus.CardPlace
import codes.afk.velvet.core.designsystem.focus.LocalCardPlace
import codes.afk.velvet.core.designsystem.focus.RowFocus
import codes.afk.velvet.core.designsystem.focus.RowScroller
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing

/** A row scrolls only by focus: whatever a focused card asks of its scroll container is answered with no movement. */
@OptIn(ExperimentalFoundationApi::class)
private val NoBringIntoView =
    object : BringIntoViewSpec {
        override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = 0f
    }

/**
 * A row of [count] cards on TV (`.th-rail`), with an optional [heading] above it, the cards 14 dp under it
 * ([VelvetSpacing.tvRowHeadingGap]) and [CardKind.tvGap] apart. [card] draws the card at an index, with a `TvCard`; it
 * never says where the card is in the row.
 *
 * The row scrolls on its own: the focused card is pinned to the left edge as focus moves (as far as the end of the row
 * allows), in one glide of the standard curve. The row remembers where focus was ([focusRestorer]), and
 * [focusRequester] lets the screen move focus into it. Every card has a [key] (so focus survives a refresh) and the row
 * is as wide as its parent, with [edgePadding] before the first card, because it must not clip: it leaves the reach of
 * a focused card's light above and below, and draws the light into it.
 */
@Composable
public fun TvCardRow(
    count: Int,
    key: (index: Int) -> Any,
    modifier: Modifier = Modifier,
    kind: CardKind = CardKind.Poster,
    focusRequester: FocusRequester? = null,
    edgePadding: Dp = VelvetSpacing.tvEdge,
    heading: (@Composable () -> Unit)? = null,
    card: @Composable (index: Int) -> Unit,
) {
    val state = rememberLazyListState()
    val extent = with(LocalDensity.current) { (kind.tvWidth + kind.tvGap).toPx() }
    val row = remember(state, extent) { RowFocus(RowScroller(state, extent)) }
    LaunchedEffect(row) { row.follow() }
    val rowFocus = focusRequester ?: remember { FocusRequester() }
    Column(modifier) {
        if (heading != null) Box(Modifier.downIntoRow(rowFocus)) { heading() }
        CompositionLocalProvider(LocalBringIntoViewSpec provides NoBringIntoView) {
            LazyRow(
                modifier = Modifier.focusRequester(rowFocus).focusRestorer().keepRoomBeyondBounds(),
                state = state,
                contentPadding = PaddingValues(horizontal = edgePadding, vertical = CardLightReach),
                horizontalArrangement = Arrangement.spacedBy(kind.tvGap),
            ) {
                items(count, key = key, contentType = { kind }) { index ->
                    val place = remember(row, index) { CardPlace(row, index) }
                    CompositionLocalProvider(LocalCardPlace provides place) { card(index) }
                }
            }
        }
    }
}

/**
 * Down from a control in the heading (a title page's seasons) goes into the row, onto the card it remembers: the row's
 * room for light reaches up past such a control, so the D-pad's search for what lies below it would find no row.
 */
private fun Modifier.downIntoRow(row: FocusRequester): Modifier = onPreviewKeyEvent { event ->
    event.type == KeyEventType.KeyDown && event.key == Key.DirectionDown && row.requestFocus()
}

/**
 * The room for light is padding inside the row's bounds (a lazy row clips to them), but the layout keeps only the
 * mock's gap between the heading and the cards at rest, above them and as much below, so the bounds reach beyond what
 * the row reports to its parent: a focused card grows into that gap, and its light spills over the heading and whatever
 * is under the row, never cut. As much room below as above keeps Up from what stands under the row finding it (and its
 * remembered card); Down from a control in the heading, which the room reaches past, is led into it ([downIntoRow]).
 */
private fun Modifier.keepRoomBeyondBounds(): Modifier = layout { measurable, constraints ->
    val room = (CardLightReach - VelvetSpacing.tvRowHeadingGap).roundToPx()
    // The row is measured with the room it will not report as its own, or a parent's limit would cut its padding.
    val placeable = measurable.measure(constraints.offset(vertical = room * 2))
    layout(placeable.width, placeable.height - room * 2) { placeable.place(0, -room) }
}
