package codes.afk.velvet.core.designsystem.component

import androidx.compose.animation.core.Animatable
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.motion.Css
import codes.afk.velvet.core.designsystem.motion.Feels
import codes.afk.velvet.core.designsystem.motion.rememberEased
import codes.afk.velvet.core.designsystem.phone.PressSource
import codes.afk.velvet.core.designsystem.theme.VelvetColors

private val Inset = 3.dp
private const val TRACK_MS = 300
private const val THUMB_INK_MS = 250
private const val THUMB_WIDTH_MS = 220
private const val OFF_TRACK_ALPHA = .2f

/** An on thumb pressed widens by 6 dp: it moves back as far, so its right edge stays where it was. */
private val PressedWidening = 6.dp

/**
 * How big a switch is: [Small] is Uta's (44 by 26, a 20 dp thumb), on TV; [Large] is the phone pages' (`.tog`: 50 by
 * 30, a 24 dp thumb, white 16 % off with a Bone 85 % thumb).
 */
public enum class SwitchSize(
    internal val width: Dp,
    internal val height: Dp,
    internal val thumb: Dp,
    internal val offTrack: Color,
    internal val offThumb: Color,
) {
    Small(44.dp, 26.dp, 20.dp, VelvetColors.fg.copy(alpha = OFF_TRACK_ALPHA), VelvetColors.fg),
    Large(50.dp, 30.dp, 24.dp, VelvetColors.switchOff, VelvetColors.switchThumbOff);

    /** How far the thumb travels from off to on. */
    internal val travel: Dp
        get() = width - thumb - Inset * 2
}

/**
 * On or off, as big as [size]: white with a page-coloured thumb when on, quiet with a light thumb off. It moves as
 * Uta's switch does: the thumb goes across on `Feels.Bounce`, the track turns over .3 s and the thumb's ink over .25 s,
 * and while its row is pressed ([press]) the thumb widens by 6 dp over .22 s, an on thumb keeping its right edge. All
 * in one draw lambda: a change redraws it and recomposes nothing per frame.
 *
 * It takes no touches of its own: a switch is pressed through the row that names it.
 */
@Composable
public fun VelvetSwitch(
    on: Boolean,
    modifier: Modifier = Modifier,
    press: PressSource? = null,
    size: SwitchSize = SwitchSize.Small,
) {
    var pressed by remember { mutableStateOf(false) }
    if (press != null) {
        DisposableEffect(press) {
            press.onPress = { pressed = it }
            onDispose { press.onPress = null }
        }
    }
    val travel = remember { Animatable(if (on) 1f else 0f) }
    LaunchedEffect(on, pressed) {
        val target =
            when {
                !on -> 0f
                pressed -> 1f - PressedWidening / size.travel
                else -> 1f
            }
        travel.animateTo(target, Feels.Bounce.spec())
    }
    val track = rememberEased(if (on) 1f else 0f, TRACK_MS, Css.Ease)
    val ink = rememberEased(if (on) 1f else 0f, THUMB_INK_MS, Css.Ease)
    val wide = rememberEased(if (pressed) 1f else 0f, THUMB_WIDTH_MS, Css.Ease)
    Spacer(
        modifier
            .size(size.width, size.height)
            .semantics { toggleableState = ToggleableState(on) }
            .drawBehind {
                drawRoundRect(
                    lerp(size.offTrack, VelvetColors.action, track.value),
                    cornerRadius = CornerRadius(this.size.height / 2f),
                )
                val inset = Inset.toPx()
                val thumb = size.thumb.toPx()
                val width = thumb + PressedWidening.toPx() * wide.value
                drawRoundRect(
                    color = lerp(size.offThumb, VelvetColors.onAction, ink.value),
                    topLeft = Offset(inset + size.travel.toPx() * travel.value, inset),
                    size = Size(width, thumb),
                    cornerRadius = CornerRadius(thumb / 2f),
                )
            }
    )
}
