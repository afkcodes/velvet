package codes.afk.velvet.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.focus.focusLerp
import codes.afk.velvet.core.designsystem.hanji.TvRowInks
import codes.afk.velvet.core.designsystem.motion.Css
import codes.afk.velvet.core.designsystem.motion.rememberEased
import codes.afk.velvet.core.designsystem.phone.PressSource
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

/** The knob stands 3 dp in from the track's edge (`--pad`). */
private val Pad = 3.dp
private val Hairline = 1.dp

/** Pressed, the knob stretches toward where it is going, to 1.27 times its width (`.hj-toggle:active::after`). */
private const val STRETCH = 0.27f

/** The knob travels on Hanji's snappy spring, clamped: it never overshoots its track. */
private const val TRAVEL_DAMPING = 1f
private const val TRAVEL_STIFFNESS = 380f

/** The track's and the knob's colours change over Hanji's base duration. */
private const val INK_MS = 180

/** How big a switch is (Hanji's Toggle): [Small] is `.hj-toggle.sm`, [Large] its default. */
public enum class SwitchSize(internal val width: Dp, internal val height: Dp, internal val knob: Dp) {
    /** 38 by 24, an 18 dp knob. */
    Small(38.dp, 24.dp, 18.dp),

    /** 46 by 28, a 22 dp knob: a settings row's. */
    Large(46.dp, 28.dp, 22.dp);

    /** How far the knob travels from off to on. */
    internal val travel: Dp
        get() = width - knob - Pad * 2
}

/**
 * On or off, as big as [size] (Hanji's Toggle, `.hj-toggle`): off, the second surface under a hairline with a knob in
 * the quiet ink; on, the accent with a knob in the ink that reads on it. The knob travels on a clamped spring, the
 * colours turn over 180 ms, and while its row is pressed ([press]) the knob stretches toward where it would go, an on
 * knob keeping its right edge. All of it is read while drawing: a change redraws it and recomposes nothing per frame.
 * In a TV row of words, pass the row's [inks]: as the row fills with the accent, an on switch turns inside out (a track
 * in the label's ink, a knob in the accent) so it does not vanish into the fill.
 *
 * It takes no touches of its own: a switch is pressed through the row that names it.
 */
@Composable
public fun VelvetSwitch(
    on: Boolean,
    modifier: Modifier = Modifier,
    press: PressSource? = null,
    size: SwitchSize = SwitchSize.Small,
    inks: TvRowInks? = null,
) {
    var pressed by remember { mutableStateOf(false) }
    if (press != null) {
        DisposableEffect(press) {
            press.onPress = { pressed = it }
            onDispose { press.onPress = null }
        }
    }
    val travel = remember { Animatable(if (on) 1f else 0f) }
    LaunchedEffect(on) { travel.animateTo(if (on) 1f else 0f, spring(TRAVEL_DAMPING, TRAVEL_STIFFNESS)) }
    val ink = rememberEased(if (on) 1f else 0f, INK_MS, Css.EaseOut)
    val stretch = rememberEased(if (pressed) 1f else 0f, INK_MS, Css.EaseOut)
    val colors = VelvetTheme.colors
    Spacer(
        modifier
            .size(size.width, size.height)
            .semantics { toggleableState = ToggleableState(on) }
            .drawWithCache {
                val corner = CornerRadius(this.size.height / 2f)
                val half = Hairline.toPx() / 2f
                val line = Stroke(Hairline.toPx())
                val pad = Pad.toPx()
                val knob = size.knob.toPx()
                val reach = size.travel.toPx()
                onDrawBehind {
                    val turned = ink.value
                    val lit = inks?.turned?.invoke() ?: 0f
                    val onTrack = if (inks == null) colors.accent else focusLerp(colors.accent, inks.onFill, lit)
                    val onKnob = if (inks == null) colors.onAccent else focusLerp(colors.onAccent, colors.accent, lit)
                    drawRoundRect(lerp(colors.surface2, onTrack, turned), cornerRadius = corner)
                    if (turned < 1f) {
                        drawRoundRect(
                            colors.line,
                            topLeft = Offset(half, half),
                            size = Size(this.size.width - 2 * half, this.size.height - 2 * half),
                            cornerRadius = CornerRadius(corner.x - half),
                            style = line,
                            alpha = 1f - turned,
                        )
                    }
                    val width = knob * (1f + STRETCH * stretch.value)
                    // An on knob grows leftward: its right edge stays where the travel put it.
                    val left = pad + reach * travel.value - (width - knob) * travel.value
                    drawRoundRect(
                        lerp(colors.fgMute, onKnob, turned),
                        topLeft = Offset(left, pad),
                        size = Size(width, knob),
                        cornerRadius = CornerRadius(knob / 2f),
                    )
                }
            }
    )
}
