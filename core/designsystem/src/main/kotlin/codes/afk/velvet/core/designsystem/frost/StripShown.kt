package codes.afk.velvet.core.designsystem.frost

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

/** Once the page has moved this far, the status bar's strip fades in (`scrollTop > 40` in the mocks), over 250 ms. */
private val StripAfter = 40.dp
private const val STRIP_FADE_MILLIS = 250

/**
 * How much of the status bar's strip ([StatusBarStrip]) shows over a page that scrolls in [list]: none at the top, all
 * once the page has moved, faded between. Read while drawing: the strip fades without recomposing the page.
 */
@Composable
public fun rememberStripShown(list: LazyListState): () -> Float = rememberStripShown {
    if (list.firstVisibleItemIndex > 0) Int.MAX_VALUE else list.firstVisibleItemScrollOffset
}

/**
 * The same for a page that has moved [scrolled] pixels (a scrolling column, or a grid while its header shows). It is
 * read in a derived state: scrolling past the point is the only thing that recomposes, and only once.
 */
@Composable
public fun rememberStripShown(scrolled: () -> Int): () -> Float {
    val after = with(LocalDensity.current) { StripAfter.roundToPx() }
    val current = rememberUpdatedState(scrolled)
    val moved = remember(after) { derivedStateOf { current.value() > after } }
    val shown = animateFloatAsState(if (moved.value) 1f else 0f, tween(STRIP_FADE_MILLIS), label = "statusStrip")
    return remember(shown) { { shown.value } }
}
