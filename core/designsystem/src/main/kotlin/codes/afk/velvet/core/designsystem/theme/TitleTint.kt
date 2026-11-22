package codes.afk.velvet.core.designsystem.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * The accent of one title, sampled from its artwork by the data layer (never computed while composing).
 *
 * It is spent only on the focus glow, the primary button and progress. [deep] is the darker companion used for the
 * spill behind hero text.
 */
@Immutable
public data class TitleTint(public val tint: Color, public val deep: Color) {
    public companion object {
        /** Used until a title's own tint is known, and on screens that have no title. */
        public val Default: TitleTint = TitleTint(tint = Color(0xFFE8E8EA), deep = Color(0xFF2A2A2E))
    }
}

/**
 * [target] as a tint that cross-fades over [VelvetMotion.TintMillis] when it changes, like the prototype's `--tint`
 * transition. Pass the result to [VelvetTheme]; only the theme's call site recomposes while it fades.
 */
@Composable
public fun animateTitleTint(target: TitleTint): TitleTint {
    val spec = tween<Color>(VelvetMotion.TintMillis, easing = VelvetMotion.standardEasing)
    val tint = animateColorAsState(target.tint, spec, label = "tint").value
    val deep = animateColorAsState(target.deep, spec, label = "tintDeep").value
    return TitleTint(tint, deep)
}

/**
 * The tint of the title the screen is about; set it with [VelvetTheme] and read it with `VelvetTheme.tint`. It is a
 * [State] so that a card can read it while drawing: a new title then redraws the cards that glow in its tint, instead
 * of recomposing every card on every focus move.
 */
internal val LocalTitleTint =
    staticCompositionLocalOf<State<TitleTint>> {
        object : State<TitleTint> {
            override val value: TitleTint = TitleTint.Default
        }
    }
