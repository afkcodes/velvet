package codes.afk.velvet.core.designsystem.component

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * How far a list on a sheet fades at an edge it can still be scrolled past ([scrollFade]). A list that opens scrolled
 * to a place stands what it opens at this far under its top, clear of the fade.
 */
public val ScrollFadeLength: Dp = 24.dp

/**
 * Fades a list on a sheet away at an edge it can still be scrolled past, over [ScrollFadeLength], so a row there reads
 * as going on under the edge rather than cut by it; at an edge it has reached it stands whole. The fade comes in with
 * the first [ScrollFadeLength] of scrolling, not at once. Put it on the list's viewport, before `verticalScroll`. Read
 * while drawing: scrolling recomposes nothing.
 */
public fun Modifier.scrollFade(scroll: ScrollState): Modifier =
    edgeFade(before = { scroll.value.toFloat() }, after = { (scroll.maxValue - scroll.value).toFloat() })

/** [scrollFade] for a lazy list: [list]'s first row scrolled past fades its top, a row still to come its foot. */
public fun Modifier.scrollFade(list: LazyListState): Modifier =
    edgeFade(
        before = {
            if (list.firstVisibleItemIndex > 0) Float.MAX_VALUE else list.firstVisibleItemScrollOffset.toFloat()
        },
        after = { if (list.canScrollForward) Float.MAX_VALUE else 0f },
    )

/**
 * The fade itself: how far the list can still go back ([before]) and on ([after]), in pixels, decide how strong each
 * edge's fade is. While it fades the list is a picture of its own, from which each edge's band is taken away, as
 * strongly as that edge fades; a list with nothing to scroll is drawn as it was. The bands are made once for a size, so
 * scrolling allocates nothing.
 */
private fun Modifier.edgeFade(before: () -> Float, after: () -> Float): Modifier = graphicsLayer {
    val fades = before() > 0f || after() > 0f
    compositingStrategy = if (fades) CompositingStrategy.Offscreen else CompositingStrategy.Auto
}
    .drawWithCache {
        val length = ScrollFadeLength.toPx().coerceAtMost(size.height / 2f)
        val band = Size(size.width, length)
        val foot = Offset(0f, size.height - length)
        val top = Brush.verticalGradient(listOf(Color.Black, Color.Transparent), 0f, length)
        val bottom = Brush.verticalGradient(listOf(Color.Transparent, Color.Black), foot.y, size.height)
        onDrawWithContent {
            drawContent()
            if (length <= 0f) return@onDrawWithContent
            val back = (before() / length).coerceIn(0f, 1f)
            val on = (after() / length).coerceIn(0f, 1f)
            if (back > 0f) drawRect(top, size = band, alpha = back, blendMode = BlendMode.DstOut)
            if (on > 0f) drawRect(bottom, topLeft = foot, size = band, alpha = on, blendMode = BlendMode.DstOut)
        }
    }
