package codes.afk.velvet.core.navigation.stage

import androidx.navigation3.runtime.NavKey

/** How one place gives way to another. */
internal enum class PageChange {
    /** A page opened on the root it was asked from. */
    Push,

    /** A page closed, by back or under a back gesture's finger. */
    Pop,

    /** Another root chosen: by the tab bar, by back at a tab's root, or the first run giving way to the tabs. */
    Tab,
}

/**
 * The change from [from] to [to], by where they sit. A change of root is a tab change, however deep either is; within a
 * root, shallower is a pop, and deeper or a different page at the same depth is a push.
 */
internal fun changeFrom(from: Placed, to: Placed): PageChange =
    when {
        from.root != to.root -> PageChange.Tab
        to.depth < from.depth -> PageChange.Pop
        else -> PageChange.Push
    }

/** Which side a tab's body comes in from: `1` from the right, for a root further along [roots]. */
internal fun tabDirection(from: NavKey, to: NavKey, roots: List<NavKey>): Int =
    if (roots.indexOf(to) >= roots.indexOf(from)) 1 else -1

/**
 * What a back gesture answered with does: a key press, and a swipe past the distance or the speed, go back; a swipe let
 * go short of both returns, even though the system would have let it go.
 *
 * @param movedDp how far the finger took the page; nothing at all, or null, is a key.
 * @param speed the finger, in dp per millisecond.
 */
internal fun backGoesOut(movedDp: Float?, speed: Float, outDp: Float, outSpeed: Float): Boolean =
    movedDp == null || movedDp == 0f || movedDp > outDp || speed > outSpeed

/**
 * Where a page stands at [arrival] (0 off to the right, 1 in place), with the page pushed over it at [above]: the whole
 * width to nothing, and nothing to [underPx]. In pixels. Pure.
 */
internal fun pageX(arrival: Float, above: Float, widthPx: Float, underPx: Float): Float =
    (1f - arrival) * widthPx + above * underPx

/** The dim over the page under a push, as the page above has arrived. Pure. */
internal fun pushDim(arrival: Float, dim: Float): Float = dim * arrival.coerceIn(0f, 1f)

/**
 * How much of a pushed page's shadow is cast at [arrival]. A page just off the right edge would still cast it back onto
 * the screen, so it goes over the last [fade] of the way out and comes over the first of the way in. Pure.
 */
internal fun pushShadowShare(arrival: Float, fade: Float): Float = (arrival / fade).coerceIn(0f, 1f)
