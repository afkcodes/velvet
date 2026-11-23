package codes.afk.velvet.core.designsystem.motion

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer

/**
 * The parts of a page, which enter one after another as the page is pushed: Uta's `enter`. Each of the first
 * [Poses.PARTS_THAT_ENTER] parts rises [Poses.PartRise] and fades in on [Feels.Soft], [Poses.PART_STEP_MS] after the
 * one before.
 *
 * **One clock for all of them.** Entering writes one number a frame, and each part works out its own place from it in
 * its own layer's block, so an entrance composes nothing and allocates nothing. Between entrances nothing runs.
 *
 * The page stage says when: a pushed page enters after [Poses.PARTS_WAIT_MS]. A page nobody tells stays as it is, so a
 * part on a tab's root is simply there.
 *
 * @param entering start with the parts hidden, for a page whose entrance is about to begin, so its first frame does not
 *   show them.
 */
@Stable
public class PageParts(entering: Boolean = false) {
    private var elapsedMs by mutableLongStateOf(if (entering) HELD else AT_REST)
    private var waitMs = Poses.PARTS_WAIT_MS

    /** A part of the page is moving: something in it is redrawn this frame. */
    public val moving: Boolean
        get() = elapsedMs != AT_REST

    /** How much of part [index] shows, 0 to 1. Read in a layer's block. */
    public fun shown(index: Int): Float = partEntrance(index, elapsedMs, waitMs)

    /** How far part [index] still has to rise, as a share of [Poses.PartRise]. Read in a layer's block. */
    public fun rise(index: Int): Float = if (elapsedMs == HELD) 0f else 1f - partEntrance(index, elapsedMs, waitMs)

    /** The parts come in after [wait] ms. Whatever ends this leaves them where they rest. */
    public suspend fun enter(wait: Int) {
        waitMs = wait
        elapsedMs = 0L
        try {
            val start = withFrameMillis { it }
            val total = entranceMs(wait)
            while (true) {
                val at = withFrameMillis { it } - start
                if (at >= total) break
                elapsedMs = at
            }
        } finally {
            elapsedMs = AT_REST
        }
    }

    /** The parts are where they rest, at once: for reduced motion, and for a page left mid-entrance. */
    public fun rest() {
        elapsedMs = AT_REST
    }

    private companion object {
        fun entranceMs(wait: Int): Long =
            wait + (Poses.PARTS_THAT_ENTER - 1) * Poses.PART_STEP_MS + (Feels.Soft.settleSeconds * MS).toLong()
    }
}

/** How far part [index] has come at [elapsedMs]: nothing until its own delay, then [Feels.Soft]. Pure. */
internal fun partEntrance(index: Int, elapsedMs: Long, waitMs: Int): Float {
    val since = elapsedMs - (waitMs + index * Poses.PART_STEP_MS)
    return when {
        elapsedMs == AT_REST || index >= Poses.PARTS_THAT_ENTER -> 1f
        elapsedMs == HELD || since <= 0L -> 0f
        else -> Feels.Soft.at(since / MS).coerceIn(0f, 1f)
    }
}

private const val AT_REST = -1L
private const val HELD = -2L
private const val MS = 1_000f

/** The parts of the page being composed. Null where no stage tells a page when to enter: a part there simply stands. */
public val LocalPageParts: ProvidableCompositionLocal<PageParts?> = staticCompositionLocalOf { null }

/**
 * Marks this as part [index] of its page. Only the first [Poses.PARTS_THAT_ENTER] enter, as in Uta, so a later one
 * costs nothing.
 *
 * @param wordsOnly it holds only words with no layer of their own: they fade draw by draw
 *   ([CompositingStrategy.ModulateAlpha]), with no offscreen pass and no edge to clip a tall glyph's tail.
 */
@Composable
public fun Modifier.pagePart(index: Int, wordsOnly: Boolean = false): Modifier {
    val parts = LocalPageParts.current
    if (parts == null || index >= Poses.PARTS_THAT_ENTER) return this
    return graphicsLayer {
        if (wordsOnly) compositingStrategy = CompositingStrategy.ModulateAlpha
        alpha = parts.shown(index)
        translationY = parts.rise(index) * Poses.PartRise.toPx()
    }
}
