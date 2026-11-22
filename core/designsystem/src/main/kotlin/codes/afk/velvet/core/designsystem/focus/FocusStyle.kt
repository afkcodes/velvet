package codes.afk.velvet.core.designsystem.focus

import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.Dp

/** The two card shapes of the design. [focusGain] is the `k` that scales how much a focused card grows. */
public enum class CardKind(public val aspectRatio: Float, public val focusGain: Float) {
    /** A 2:3 poster; grows by the full amount. */
    Poster(aspectRatio = 2f / 3f, focusGain = 1f),

    /** A 16:9 card (continue watching, episodes); grows half as much, because it is already large. */
    Wide(aspectRatio = 16f / 9f, focusGain = 0.5f),
}

/** Where a focused card grows from: [Start] for the card pinned to a row's left edge, [Center] everywhere else. */
public object CardPivot {
    public val Center: TransformOrigin = TransformOrigin.Center
    public val Start: TransformOrigin = TransformOrigin(pivotFractionX = 0f, pivotFractionY = 0.5f)
}

/**
 * How focus looks on a card: scale and light, never a border. Projector ([ProjectorFocusStyle]) is the one in use;
 * Loupe and Depth are further implementations, and picking one is the single `focusStyle` argument of `VelvetTheme`.
 *
 * Every read of an animated value happens in a draw, layout or graphics-layer lambda, so moving focus never recomposes
 * a card.
 */
@Stable
public interface FocusStyle {
    /**
     * How far, beyond a card's bounds, a focused card's scale and light reach. A row must leave this much room around
     * its cards (padding that no container clips) so that glows are never cut.
     */
    public val reach: Dp

    /**
     * Creates, and remembers, the effect for one card. It follows [interactions] (focus) and the screen's spotlight
     * (whether any card on screen is focused), and draws [artwork] as light. [pivot] is where the card grows from.
     */
    @Composable
    public fun rememberCardEffect(
        interactions: InteractionSource,
        kind: CardKind,
        artwork: Painter,
        pivot: TransformOrigin,
    ): CardFocusEffect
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
}

/** The focus style of the current theme. */
internal val LocalFocusStyle = staticCompositionLocalOf<FocusStyle> { ProjectorFocusStyle }
