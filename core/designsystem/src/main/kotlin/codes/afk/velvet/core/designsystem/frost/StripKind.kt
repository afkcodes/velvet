package codes.afk.velvet.core.designsystem.frost

import androidx.compose.ui.graphics.Brush

/** Where content softens as it reaches the chrome: not glass, a band of the page blurred a little and faded out. */
internal enum class StripKind {
    /** `.sbar`: under the clock, solid at the top and clear at its foot. */
    Top,

    /** `.fade`: under the tab bar, solid at the bottom and clear at its top. */
    Bottom,
}

/** The ink of a strip of [kind] at [at] (0 at its top, 1 at its foot), with its mask applied. Pure. */
internal fun stripInkAlpha(kind: StripKind, at: Float): Float =
    when (kind) {
        StripKind.Top -> Frost.TOP_STRIP_INK * (1f - at) * topMask(at)
        StripKind.Bottom -> {
            val up = 1f - at
            val ramp =
                if (up <= Frost.FADE_INK_MID_AT) {
                    Frost.FADE_INK_BOTTOM + (Frost.FADE_INK_MID - Frost.FADE_INK_BOTTOM) * up / Frost.FADE_INK_MID_AT
                } else {
                    Frost.FADE_INK_MID * (1f - up) / (1f - Frost.FADE_INK_MID_AT)
                }
            ramp * bottomMask(up)
        }
    }

private fun topMask(at: Float): Float =
    if (at <= Frost.TOP_STRIP_SOLID_TO) 1f else (1f - at) / (1f - Frost.TOP_STRIP_SOLID_TO)

private fun bottomMask(up: Float): Float = if (up <= Frost.FADE_SOLID_TO) 1f else (1f - up) / (1f - Frost.FADE_SOLID_TO)

/** Where the product of a ramp and a mask is sampled: it bends at the mask's and the ramp's knees. */
private val InkStops = listOf(0f, .1f, .2f, .3f, .4f, .45f, .5f, .55f, .6f, .7f, .8f, .9f, 1f)

/** The ink of a strip of [kind], shown at [share] (0 to 1). */
internal fun inkBrush(kind: StripKind, share: Float): Brush {
    val ink = if (kind == StripKind.Top) Frost.Ground else Frost.FadeInk
    return Brush.verticalGradient(
        *InkStops.map { at -> at to ink.copy(alpha = stripInkAlpha(kind, at) * share) }.toTypedArray()
    )
}
