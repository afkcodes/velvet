package codes.afk.velvet.core.navigation.stage

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import codes.afk.velvet.core.designsystem.motion.Poses

/**
 * The page the chrome belongs to now: the highest page on screen that carries it, a tab root or a page that keeps the
 * tab bar ([PageSlot.carriesChrome]). Null when none is (a page that hides the bar has come to rest over every one),
 * and the chrome is not placed at all. Allocates nothing: it is read while drawing.
 */
internal fun StageState.chromeRoot(): PageSlot? {
    val pages = stack
    for (z in pages.lastIndex downTo lowestShown.coerceAtLeast(0)) {
        if (pages[z].carriesChrome) return pages[z]
    }
    return null
}

/**
 * Where the chrome stands for [root]: where the page over it has pushed it. Never the root's own arrival: a page that
 * keeps the tab bar comes in under the bar, which holds still.
 */
private fun StageState.chromeX(root: PageSlot, widthPx: Float, underPx: Float): Float {
    val over = root.above
    val above = if (reduced || over == null || over.crossFades) 0f else over.arrival.value
    return pageX(arrival = 1f, above = above, widthPx = widthPx, underPx = underPx)
}

/** The page coming over the chrome's root, or going from it; null when the root is on top. */
internal fun StageState.chromeCover(): PageSlot? = chromeRoot()?.let { stack.getOrNull(zOf(it) + 1) }

/**
 * The chrome of the tab roots (the phone's tab bar and the strip under it), drawn over the stage as though it were part
 * of the root page it stands on. A page pushed over a root comes over the chrome too: the chrome goes to −118 dp with
 * the root, under the same dim and the pushed page's shadow, and is cut at that page's edge; a pop brings it back the
 * same way, under the finger on a back swipe. A page that keeps the tab bar ([StageMetadata.keepsTabBar]) comes in
 * under the chrome instead, which holds still, and then carries it as a root does. On a tab change it stays where it
 * is. It stays outside the pages the glass reads, so the glass never reads itself. Put it on a box the size of the
 * stage.
 */
public fun Modifier.stageChrome(state: StageState): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout(placeable.width, placeable.height) {
        // Read in placement: the chrome comes and goes with its root and composes nothing for it.
        if (state.chromeRoot() != null) placeable.place(0, 0)
    }
}
    .graphicsLayer { chromeLayer(state) }
    .drawWithContent { drawChrome(state) }

/** Where the chrome stands: with its root. Under a page that only fades over its root, it fades with it. */
private fun GraphicsLayerScope.chromeLayer(state: StageState) {
    val root = state.chromeRoot()
    val cover = state.chromeCover()
    val fades = cover != null && state.fadesOver(cover)
    translationX = if (root == null) 0f else state.chromeX(root, size.width, Poses.UnderX.toPx())
    alpha = if (cover != null && fades) 1f - cover.fade.value.coerceIn(0f, 1f) else 1f
    compositingStrategy = if (cover != null && !fades) CompositingStrategy.Offscreen else CompositingStrategy.Auto
}

/** [cover] only fades over what is under it: under reduced motion, or a page that cross-fades. */
private fun StageState.fadesOver(cover: PageSlot): Boolean = reduced || cover.crossFades

/** The chrome cut at the edge of the page coming over it, under that page's dim and shadow. */
private fun ContentDrawScope.drawChrome(state: StageState) {
    val root = state.chromeRoot()
    val cover = state.chromeCover()
    if (root == null || cover == null || state.fadesOver(cover)) {
        drawContent()
        return
    }
    val x = state.chromeX(root, size.width, Poses.UnderX.toPx())
    val edge = state.pageXOf(cover, size.width, Poses.UnderX.toPx()) - x
    val arrival = cover.arrival.value
    clipRect(right = edge) {
        this@drawChrome.drawContent()
        if (arrival > 0f && arrival < 1f) {
            drawRect(Color.Black, alpha = pushDim(arrival, Poses.PUSH_DIM), blendMode = BlendMode.SrcAtop)
            translate(left = -x) { drawPushShadow(arrival, BlendMode.SrcAtop) }
        }
    }
}

/** The chrome takes no touch while its root is not the page on top: it is going under, or coming back. */
public fun Modifier.stageChromeTouch(state: StageState): Modifier =
    pointerInput(state) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (state.chromeRoot()?.isTop != true) event.changes.forEach { it.consume() }
            }
        }
    }
