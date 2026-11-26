package codes.afk.velvet.feature.player

import kotlin.math.roundToInt

/** How far a double tap seeks, either way. */
internal const val SEEK_STEP_MS = 10_000L

/** A swipe over this share of the screen's height covers a level's whole range. */
private const val FULL_SWIPE_SHARE = 0.8f

/** A swipe changes a level only when it starts within this share of the width of the left or the right edge. */
private const val EDGE_SHARE = 0.3f
private const val PERCENT = 100
private const val MS_PER_SECOND = 1_000L

/** Which half of the screen a touch is in: a double tap means a different jump on each. */
internal enum class ScreenSide {
    Left,
    Right,
}

internal fun sideOf(x: Float, width: Float): ScreenSide = if (x < width / 2f) ScreenSide.Left else ScreenSide.Right

/** A double tap on the left half goes back, on the right half forward. */
internal fun seekDeltaMs(side: ScreenSide): Long = if (side == ScreenSide.Left) -SEEK_STEP_MS else SEEK_STEP_MS

/**
 * What a vertical swipe starting at [x] changes: the brightness along the left edge, the volume along the right edge,
 * nothing between. A swipe that starts within [backEdgeLeft] or [backEdgeRight] of an edge (where Android's back
 * gesture starts, its system-gesture insets) is the system's: it changes no level, so going back never moves one.
 */
internal fun levelKindAt(x: Float, width: Float, backEdgeLeft: Float = 0f, backEdgeRight: Float = 0f): LevelKind? =
    when {
        x < backEdgeLeft || x > width - backEdgeRight -> null
        x < width * EDGE_SHARE -> LevelKind.Brightness
        x > width * (1f - EDGE_SHARE) -> LevelKind.Volume
        else -> null
    }

/**
 * A level (brightness or volume) after the finger has moved [dragPx] down from where it started, which is when the
 * level was [start]. Up is more. Measured from the start of the drag, so rounding never accumulates.
 */
internal fun levelAfterDrag(start: Float, dragPx: Float, heightPx: Float): Float =
    (start - dragPx / (heightPx * FULL_SWIPE_SHARE)).coerceIn(0f, 1f)

/** How far along a bar [width] wide a touch at [x] is, held inside it. */
internal fun fractionAt(x: Float, width: Float): Float = if (width <= 0f) 0f else (x / width).coerceIn(0f, 1f)

/** The position a fraction of the bar stands for; nothing while the length is unknown. */
internal fun scrubPositionMs(fraction: Float, durationMs: Long?): Long =
    if (durationMs == null) 0L else (durationMs * fraction.toDouble()).toLong()

internal fun percentOf(level: Float): Int = (level * PERCENT).roundToInt()

/** The ripple of repeated taps: another one on the same side adds to the jump, one on the other side starts over. */
internal fun nextSeekHint(previous: GestureUi?, side: ScreenSide): GestureUi.Seek {
    val step = (SEEK_STEP_MS / MS_PER_SECOND).toInt()
    val same = previous as? GestureUi.Seek
    return if (same?.side == side) same.copy(seconds = same.seconds + step) else GestureUi.Seek(side, step)
}
