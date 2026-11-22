package codes.afk.velvet.core.designsystem.focus

import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Projector, the recommended focus style: house lights down. Every other card drops to 42% brightness and 65%
 * saturation, the focused card springs to `1 + 0.12k` with a slight overshoot, spills its own colours onto the black (a
 * pre-downscaled, blurred copy of its artwork) and catches one glint as it arrives. There is no border.
 */
public object ProjectorFocusStyle : FocusStyle {
    // A poster grows by 6% of its height at each end, and the halo reaches about a third of a card beyond that.
    override val reach: Dp = 48.dp

    @Composable
    override fun rememberCardEffect(
        interactions: InteractionSource,
        kind: CardKind,
        artwork: Painter,
        pivot: TransformOrigin,
    ): CardFocusEffect {
        val spotlight = LocalSpotlight.current
        // Read inside draw lambdas only: a new painter (the image finished loading) redraws, never recomposes.
        val currentArtwork = rememberUpdatedState(artwork)
        val focused = interactions.collectIsFocusedAsState()
        val effect =
            remember(kind, pivot, spotlight, focused) {
                ProjectorCardEffect(kind, pivot, spotlight, focused, currentArtwork)
            }
        LaunchedEffect(effect) { effect.follow() }
        DisposableEffect(effect) { onDispose(effect::release) }
        return effect
    }
}
