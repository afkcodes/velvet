package codes.afk.velvet.core.designsystem.focus

import androidx.compose.runtime.Stable
import androidx.compose.runtime.State

/** The two card shapes of the design, by their art's width over its height. */
public enum class CardKind(public val aspectRatio: Float) {
    /** A 2:3 poster. */
    Poster(aspectRatio = 2f / 3f),

    /** A 16:9 card (continue watching, episodes). */
    Wide(aspectRatio = 16f / 9f),
}

/**
 * Where a card is: its place in a row (so the row can follow the focused card) and whether it has focus. `TvCard` makes
 * one for every card; nothing else needs to.
 */
@Stable
public class CardSlot internal constructor(internal val place: CardPlace?, internal val focused: State<Boolean>)
