package codes.afk.velvet.feature.player

import kotlin.math.roundToInt

/** How far a double tap seeks, either way. */
internal const val SEEK_STEP_MS = 10_000L

/** A swipe over this share of the screen's height covers a level's whole range. */
private const val FULL_SWIPE_SHARE = 0.8f
private const val PERCENT = 100
private const val MS_PER_SECOND = 1_000L

/** Which half of the screen a touch is in: gestures mean different things on each. */
internal enum class ScreenSide {
    Left,
    Right,
}

internal fun sideOf(x: Float, width: Float): ScreenSide = if (x < width / 2f) ScreenSide.Left else ScreenSide.Right

/** A double tap on the left half goes back, on the right half forward. */
internal fun seekDeltaMs(side: ScreenSide): Long = if (side == ScreenSide.Left) -SEEK_STEP_MS else SEEK_STEP_MS

/**
 * A level (brightness on the left half, volume on the right) after the finger has moved [dragPx] down from where it
 * started, which is when the level was [start]. Up is more. Measured from the start of the drag, so rounding never
 * accumulates.
 */
internal fun levelAfterDrag(start: Float, dragPx: Float, heightPx: Float): Float =
    (start - dragPx / (heightPx * FULL_SWIPE_SHARE)).coerceIn(0f, 1f)

/** How far along a bar [width] wide a touch at [x] is, held inside it. */
internal fun fractionAt(x: Float, width: Float): Float = if (width <= 0f) 0f else (x / width).coerceIn(0f, 1f)

/** The position a fraction of the bar stands for; nothing while the length is unknown. */
internal fun scrubPositionMs(fraction: Float, durationMs: Long?): Long =
    if (durationMs == null) 0L else (durationMs * fraction.toDouble()).toLong()

internal fun percentOf(level: Float): Int = (level * PERCENT).roundToInt()

/** The ripple of repeated double taps: which side and how many seconds they add up to. */
internal data class SeekHint(val side: ScreenSide, val seconds: Int)

/** Another double tap on the same side adds to the hint; one on the other side starts it over. */
internal fun nextSeekHint(previous: SeekHint?, side: ScreenSide): SeekHint {
    val step = (SEEK_STEP_MS / MS_PER_SECOND).toInt()
    return if (previous?.side == side) previous.copy(seconds = previous.seconds + step) else SeekHint(side, step)
}
