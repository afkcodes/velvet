package codes.afk.velvet.core.designsystem.phone

import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * How big a moment's pill ([LightPill], [FrostPill]) is: the player mock's `.pill2`. Each is laid out in a 48 dp
 * target, the drawing at [alignment] in it, and [bleed] is how much taller than the drawing that is: what a parent
 * gives up of its own gap or padding so that the drawing stays where the mock puts it.
 */
public enum class PillSize(internal val height: Dp, internal val side: Dp, internal val alignment: Alignment) {
    /**
     * The centred cards' pills: 46 tall, 22 each side, 15 semibold. They end their card, which cannot grow without
     * moving everything on it, so their target grows upward only.
     */
    Large(46.dp, 22.dp, Alignment.BottomCenter),

    /**
     * The up-next card's, two sharing a row: 40 tall, 16 each side, 14 semibold. The card's padding gives room all
     * round.
     */
    Small(40.dp, 16.dp, Alignment.Center);

    public val bleed: Dp
        get() = MinimumTouchTarget - height
}
