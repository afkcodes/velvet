package codes.afk.velvet.core.designsystem.phone

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** How big a moment's pill ([LightPill], [FrostPill]) is: the player mock's `.pill2`. */
public enum class PillSize(internal val height: Dp, internal val side: Dp) {
    /** The centred cards' pills: 46 tall, 22 each side, 15 semibold. */
    Large(46.dp, 22.dp),

    /** The up-next card's, two sharing a row: 40 tall, 16 each side, 14 semibold. */
    Small(40.dp, 16.dp),
}
