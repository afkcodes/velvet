package codes.afk.velvet.core.designsystem.motion

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/**
 * What stood for something giving way to it: a picture over its card, data over its placeholder. Uta's numbers: 180 ms,
 * an ease-out cubic. A picture already in memory has nothing to give way to and shows at once.
 */
public object Arrives {
    public const val MS: Int = 180

    /** Typed as the tween it is, so a caller that needs a finite spec (a cross-fade) can take one. */
    public fun <T> fade(): TweenSpec<T> = tween(MS, easing = Css.EaseOutCubic)
}

/**
 * Rows landing where their placeholders stood, each after the one above: a soft cascade, done in about half a second
 * over eight rows (Uta's `RowsArrive`).
 */
public object RowsArrive {
    /** Past the eighth, a row comes with the eighth. */
    private const val MOST_ROWS = 8

    public const val STEP_MS: Int = 35
    public const val FADE_MS: Int = 240
    public val Easing: Easing = Css.Ease

    /** How much of row [index] shows [elapsedMs] after the rows landed, 0 to 1. Pure. */
    public fun shown(index: Int, elapsedMs: Long): Float {
        val into = (elapsedMs - index.coerceAtMost(MOST_ROWS - 1) * STEP_MS).toFloat() / FADE_MS
        return Easing.transform(into.coerceIn(0f, 1f))
    }

    /** How long the whole cascade takes, past which every row is whole. */
    public const val TOTAL_MS: Long = (MOST_ROWS - 1) * STEP_MS + FADE_MS.toLong()
}

/** How far each kind of surface goes when pressed (Uta's `PressScale`). See `Pressable` for how it gets there. */
public object PressScale {
    /** An icon button, a glass circle or capsule, a button, a pill. */
    public const val CONTROL: Float = .9f

    /** The play button. */
    public const val PLAY: Float = .91f

    /** A tab. */
    public const val TAB: Float = .93f

    /** A card, a poster. */
    public const val TILE: Float = .965f

    /** A row pressed whole, its picture and words together: an episode. */
    public const val TRACK: Float = .98f

    /** What does not move when pressed: a row, which washes instead (`rowPress`). */
    public const val NONE: Float = 1f

    /** Every press goes down in this long, on [Css.EaseOut]; it comes back on [Feels.Press]. */
    public const val DOWN_MS: Int = 90

    /** The scale at [pressed] (0 at rest, 1 fully down) of a surface that goes down to [target]. */
    public fun scaleAt(pressed: Float, target: Float): Float = 1f - pressed * (1f - target)
}

/**
 * One list's rows coming in where their placeholders stood, top to bottom, on one clock ([RowsArrive]): a row's fade
 * belongs to the moment the answer landed, not to the row, so a row scrolled away and back goes on from where the clock
 * is, and once it has run no row fades again. The time is read only in a layer's block: nothing recomposes for it.
 */
@Stable
public class RowCascade {
    private var elapsedMs by mutableLongStateOf(DONE)

    /** Set as the rows are first composed, so their first frame is the cascade's first and not a flash of them all. */
    private var pending = false

    /** How much of row [index] shows. Read in a layer's block. */
    public fun shown(index: Int): Float =
        when {
            pending -> 0f
            elapsedMs == DONE -> 1f
            else -> RowsArrive.shown(index, elapsedMs)
        }

    internal fun hold() {
        pending = true
    }

    internal suspend fun run() {
        try {
            val start = withFrameNanos { it }
            pending = false
            elapsedMs = 0L
            while (elapsedMs < RowsArrive.TOTAL_MS) elapsedMs = withFrameNanos { (it - start) / NANOS_PER_MS }
        } finally {
            pending = false
            elapsedMs = DONE
        }
    }

    private companion object {
        const val DONE = -1L
        const val NANOS_PER_MS = 1_000_000L
    }
}

/** A [RowCascade] that runs each time [arrived] becomes true: the list's rows took their placeholders' place. */
@Composable
public fun rememberRowCascade(arrived: Boolean): RowCascade {
    val cascade = remember { RowCascade() }
    val last = remember { BooleanArray(1) }
    if (arrived && !last[0]) cascade.hold()
    last[0] = arrived
    LaunchedEffect(arrived) { if (arrived) cascade.run() }
    return cascade
}

/** Row [index] of [cascade]: its opacity, a property a frame while the rows come in. */
public fun Modifier.cascadeRow(cascade: RowCascade, index: Int): Modifier = graphicsLayer {
    alpha = cascade.shown(index)
}
