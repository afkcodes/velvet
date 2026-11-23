package codes.afk.velvet.core.designsystem.component

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * One layer of the flowing blur ([FlowingBlurArt]): the art's own blur of [sigma] (a CSS `blur()`, a standard
 * deviation) with [saturation], faded in from clear at [clearAt] to whole at [wholeAt], both measured down from where
 * the blur begins.
 */
@Immutable
public class BlurBand(
    public val sigma: Dp,
    public val clearAt: Dp,
    public val wholeAt: Dp,
    public val saturation: Float = 1f,
)

/** The mock's five layers (`.pb.b1` to `.b5`): each stronger and starting lower, so there is no band and no edge. */
public val HeroBlurBands: List<BlurBand> =
    listOf(
        BlurBand(2.dp, 0.dp, 54.dp),
        BlurBand(5.dp, 32.dp, 97.dp),
        BlurBand(10.dp, 65.dp, 140.dp),
        BlurBand(18.dp, 108.dp, 194.dp, saturation = 1.1f),
        BlurBand(30.dp, 162.dp, 270.dp, saturation = 1.15f),
    )

/**
 * `.lowshade`, under the hero's words: Ink at 0 from [ClearAbove] above where the blur begins, [FIRST] at [FirstBelow]
 * below it, [SECOND] at [SecondBelow] and [FOOT] at the hero's foot. Drawn live ([FlowingBlurArt]) and baked
 * ([HeroArtBase.bakeLook]) from these.
 */
internal object LowShade {
    val ClearAbove: Dp = 60.dp
    val FirstBelow: Dp = 40.dp
    val SecondBelow: Dp = 150.dp
    const val FIRST: Float = .22f
    const val SECOND: Float = .42f
    const val FOOT: Float = .55f
}
