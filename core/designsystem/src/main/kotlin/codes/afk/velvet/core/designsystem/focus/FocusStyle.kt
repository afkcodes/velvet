package codes.afk.velvet.core.designsystem.focus

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The two card shapes of the design. [focusGain] is the `k` that scales how much a focused card grows. */
public enum class CardKind(public val aspectRatio: Float, public val focusGain: Float) {
    /** A 2:3 poster; grows by the full amount. */
    Poster(aspectRatio = 2f / 3f, focusGain = 1f),

    /** A 16:9 card (continue watching, episodes); grows half as much, because it is already large. */
    Wide(aspectRatio = 16f / 9f, focusGain = 0.5f),
}

/** Where a focused card grows from: [Start] for the card pinned to a row's left edge, [Center] everywhere else. */
internal object CardPivot {
    val Center: TransformOrigin = TransformOrigin.Center
    val Start: TransformOrigin = TransformOrigin(pivotFractionX = 0f, pivotFractionY = 0.5f)
}

/**
 * How focus looks on a card: scale and light, never a border. Projector ([ProjectorFocusStyle]), Loupe
 * ([LoupeFocusStyle]) and Depth ([DepthFocusStyle]) are the three in the design; picking one is the single `focusStyle`
 * argument of `VelvetTheme`, and features never know which is active. A new style is a new class of this interface.
 *
 * Every read of an animated value happens in a draw, layout or graphics-layer lambda, so moving focus never recomposes
 * a card and nothing is allocated per frame.
 */
@Stable
public interface FocusStyle {
    /**
     * How far, beyond a card's bounds, a focused card's scale and light reach. A row must leave this much room around
     * its cards (padding that no container clips) so that glows are never cut.
     */
    public val reach: Dp

    /** How much bigger, as a fraction of its size, a focused card with `focusGain` 1 is at its largest. */
    public val peakGrowth: Float

    /**
     * How far a card is moved sideways from where a plain row puts it, because it sits [offset] places from the focused
     * card (negative to its left, positive to its right, fractional while focus is moving). Loupe opens room around the
     * focused card this way; the other styles leave the row alone.
     */
    public fun displacement(offset: Float): Dp = 0.dp

    /**
     * Creates, and remembers, the effect for one card, which follows [slot] (its place in a row, and its focus). A
     * style that lights the card with its own colours reads them from [halo] when there is one (the [artwork] is then
     * in graphics memory and cannot be read), else from the [artwork].
     */
    @Composable
    public fun rememberCardEffect(kind: CardKind, artwork: Painter, halo: HaloArt?, slot: CardSlot): CardFocusEffect
}

/**
 * The modifiers that dress one card, applied outermost first. A card composable applies each to a different node, so
 * that light can leave the card's clip while the artwork stays clipped.
 */
@Stable
public interface CardFocusEffect {
    /** On the card's outermost element: lifts a focused card above its siblings so no neighbour covers its light. */
    public val lift: Modifier

    /** On the artwork's box, outside its clip: scale about the pivot, and the light behind the card. */
    public val frame: Modifier

    /** On the artwork's box, inside the frame: clips to the card shape and dims or sparkles the artwork. */
    public val surface: Modifier

    /** On text that sits under the card: stays readable while the card dims. */
    public val label: Modifier

    /** On the card's logo, inside the artwork's box: the layer that floats forward in styles that do that. */
    public val logo: Modifier
}

/**
 * Where a card is: its place in a row (so a style can tell how far it is from the focused card) and whether it has
 * focus. `TvCard` makes one for every card; nothing else needs to.
 */
@Stable
public class CardSlot internal constructor(internal val place: CardPlace?, internal val focused: State<Boolean>) {
    /** Where a card that gains focus grows from: its left edge when the row pins it there, otherwise its middle. */
    internal fun pivotOnFocus(): TransformOrigin =
        if (place != null && place.row.pinnedAt(place.index)) CardPivot.Start else CardPivot.Center
}

/** The focus style of the current theme. */
internal val LocalFocusStyle = staticCompositionLocalOf<FocusStyle> { ProjectorFocusStyle }
