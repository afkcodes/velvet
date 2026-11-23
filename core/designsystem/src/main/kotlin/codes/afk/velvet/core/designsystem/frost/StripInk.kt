package codes.afk.velvet.core.designsystem.frost

import androidx.compose.ui.graphics.Brush

// `.sbar`: under the clock, the page blurred a little and darkened, solid at the top and clear at its foot. Not glass.

/** The strip's ink at [at] (0 at its top, 1 at its foot), with its mask applied. Pure. */
internal fun stripInkAlpha(at: Float): Float = Frost.TOP_STRIP_INK * (1f - at) * topMask(at)

private fun topMask(at: Float): Float =
    if (at <= Frost.TOP_STRIP_SOLID_TO) 1f else (1f - at) / (1f - Frost.TOP_STRIP_SOLID_TO)

/** Where the product of the ramp and the mask is sampled: it bends at the mask's knee. */
private val InkStops = listOf(0f, .1f, .2f, .3f, .4f, .45f, .5f, .55f, .6f, .7f, .8f, .9f, 1f)

/** The strip's ink, shown at [share] (0 to 1). */
internal fun inkBrush(share: Float): Brush =
    Brush.verticalGradient(
        *InkStops.map { at -> at to Frost.Ground.copy(alpha = stripInkAlpha(at) * share) }.toTypedArray()
    )
