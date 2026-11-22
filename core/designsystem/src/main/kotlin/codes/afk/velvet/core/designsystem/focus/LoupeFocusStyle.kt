package codes.afk.velvet.core.designsystem.focus

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.LocalTitleTint

/**
 * Loupe: the row magnifies like a loupe over a contact sheet. The focused card grows to `1 + 0.16k`, its neighbours to
 * `1 + 0.08k` and `1 + 0.025k`, room opens around them (30, 12 and 3 px beside each), cards beyond are dimmed to 62%,
 * and the focused card casts a shadow in the title's tint. Margins and scroll glide together on one curve: no
 * overshoot, about 400 ms a press. There is no border.
 */
public object LoupeFocusStyle : FocusStyle {
    // The scaled card's growth below it, plus the shadow's 22 dp throw and its blur, less the spread.
    override val reach: Dp = 56.dp

    override val peakGrowth: Float = 0.16f

    override fun displacement(offset: Float): Dp = LoupeProfile.displacement(offset).dp

    @Composable
    override fun rememberCardEffect(kind: CardKind, artwork: Painter, slot: CardSlot): CardFocusEffect {
        val tint = LocalTitleTint.current
        val effect = remember(kind, slot, tint) { LoupeCardEffect(kind, slot, tint) }
        if (slot.place == null) LaunchedEffect(effect) { effect.followAlone() }
        return effect
    }
}
