package codes.afk.velvet.feature.player

import codes.afk.velvet.core.model.PictureFit

/**
 * Half way between Fit and Fill: a pinch let go of slowly goes to the side it is on, and passing it is felt as a tick.
 */
internal const val PINCH_SNAP = .5f

/** Fingers parting or closing at least this fast, in dp per millisecond, decide by their speed: a sheet's flick. */
internal const val PINCH_FLICK = .5f

/**
 * A pinch travels at least as far as a picture this many times larger would take it. A film nearly the screen's shape
 * (2.39:1 on a 20:9 screen: Fill is 1.08 times Fit) would otherwise switch with the fingers barely moving.
 */
private const val LEAST_REACH = 1.15f

/** Fill is worth pinching to when it draws the picture at least this much larger: less is a pixel of rounding. */
private const val WORTH_PINCHING = 1.01f

/**
 * How far a pinch takes the picture when Fill draws it [reach] times as large as Fit; null when there is no way to go.
 */
internal fun pinchTravel(reach: Float): Float? = reach.takeIf { it >= WORTH_PINCHING }?.coerceAtLeast(LEAST_REACH)

/**
 * Where a pinch has the picture, between Fit (0) and Fill (1): it stood at [start], the fingers are now [spread] times
 * as far apart as they were, and the whole way is [travel] times larger. The picture grows as the fingers part, and
 * never goes past either end.
 */
internal fun pinchProgress(start: Float, spread: Float, travel: Float): Float =
    ((pinchSize(start, travel) * spread - 1f) / (travel - 1f)).coerceIn(0f, 1f)

/**
 * How fast the picture goes between Fit and Fill, in whole ways a second, when the fingers are spreading at
 * [spreadPerSecond] of their first distance a second.
 */
internal fun pinchVelocity(start: Float, spreadPerSecond: Float, travel: Float): Float =
    pinchSize(start, travel) * spreadPerSecond / (travel - 1f)

/** The picture's size at [progress], in Fit's. */
private fun pinchSize(progress: Float, travel: Float): Float = 1f + progress * (travel - 1f)

/**
 * What a pinch let go of at [progress] settles on: the nearer of the two, or the way the fingers were going when they
 * went at least [PINCH_FLICK] fast ([speed], in dp per millisecond, parting positive).
 */
internal fun pinchSettlesOn(progress: Float, speed: Float): PictureFit =
    when {
        speed >= PINCH_FLICK -> PictureFit.Fill
        speed <= -PINCH_FLICK -> PictureFit.Fit
        progress >= PINCH_SNAP -> PictureFit.Fill
        else -> PictureFit.Fit
    }

/** Whether going from one place between Fit and Fill to another passes half way. */
internal fun passesSnap(from: Float, to: Float): Boolean = (from >= PINCH_SNAP) != (to >= PINCH_SNAP)
