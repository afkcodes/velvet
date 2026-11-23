package codes.afk.velvet.core.designsystem.motion

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Where a page stands in a transition, and the numbers of the back gesture: Uta's poses. The screen's width is the real
 * width, so it is not here; everything else is as Uta writes it.
 */
public object Poses {
    /** The page under a push. */
    public val UnderX: Dp = (-118).dp

    /** The dim over the page under a push. */
    public const val PUSH_DIM: Float = .26f

    /** A tab's body, either side of its place. */
    public val TabX: Dp = 16.dp

    /** A pushed page's shadow on the one under it: `-18px 0 44px -10px rgba(0, 0, 0, .5)`. */
    public val PushShadowX: Dp = 18.dp
    public val PushShadowBlur: Dp = 44.dp
    public val PushShadowSpread: Dp = 10.dp
    public const val PUSH_SHADOW_ALPHA: Float = .5f

    /** How far out from the screen's edge, as a share of the width, a page's shadow is gone. */
    public const val PUSH_SHADOW_FADE: Float = .12f

    /** How many parts of a page enter after a push, how far each rises and how far apart they start. */
    public const val PARTS_THAT_ENTER: Int = 8
    public val PartRise: Dp = 16.dp
    public const val PART_STEP_MS: Int = 26

    /** The wait before the first part. */
    public const val PARTS_WAIT_MS: Int = 40

    /** An edge swipe goes back past this far, or this fast in dp per millisecond. */
    public val BackOutDistance: Dp = 130.dp
    public const val BACK_OUT_SPEED: Float = .45f

    /** A finger's speed: the old reading's share, and the new one's. */
    public const val SPEED_KEEP: Float = .55f
    public const val SPEED_TAKE: Float = .45f

    /** A body's rest, in dp. */
    public const val BODY_REST_DP: Float = .05f
}
