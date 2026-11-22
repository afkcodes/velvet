package codes.afk.velvet.core.designsystem.focus

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.LocalTitleTint

/**
 * Depth: the focused card swings in from the direction you moved (rotateY and rotateX with perspective, 800 ms,
 * settling at `1 + 0.1k`), a sheen crosses it once, its logo floats forward with a drop shadow, and its shadow falls
 * away from the direction of travel. Other cards drop to 70% brightness. There is no border.
 */
public object DepthFocusStyle : FocusStyle {
    // The swing's peak growth below the card, plus the shadow's 23 dp throw and its blur, less the spread.
    override val reach: Dp = 56.dp

    override val peakGrowth: Float = 0.115f

    @Composable
    override fun rememberCardEffect(kind: CardKind, artwork: Painter, slot: CardSlot): CardFocusEffect {
        val spotlight = LocalSpotlight.current
        val travel = LocalTravel.current
        val tint = LocalTitleTint.current
        val effect =
            remember(kind, slot, spotlight, travel, tint) { DepthCardEffect(kind, slot, travel, tint, spotlight) }
        LaunchedEffect(effect) { effect.follow() }
        return effect
    }
}
