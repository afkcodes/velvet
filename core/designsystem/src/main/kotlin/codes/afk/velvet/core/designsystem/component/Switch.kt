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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.motion.Css
import codes.afk.velvet.core.designsystem.motion.Feels
import codes.afk.velvet.core.designsystem.motion.rememberEased
import codes.afk.velvet.core.designsystem.phone.PressSource
import codes.afk.velvet.core.designsystem.theme.VelvetColors

private val SwitchWidth = 44.dp
private val SwitchHeight = 26.dp
private val Thumb = 20.dp
private val ThumbPressed = 26.dp
private val Inset = 3.dp
private val TravelOn = 18.dp
private const val TRACK_MS = 300
private const val THUMB_INK_MS = 250
private const val THUMB_WIDTH_MS = 220
private const val OFF_TRACK_ALPHA = .2f

/** An on thumb pressed moves back 12 of its 18 dp, so its right edge stays where it was as it widens. */
private const val ON_PRESSED_SHARE = 12f / 18f

/**
 * On or off: 44 by 26, white with a page-coloured thumb when on, white 20 % with a white thumb off. It moves as Uta's
 * switch does: the thumb goes across on `Feels.Bounce`, the track turns over .3 s and the thumb's ink over .25 s, and
 * while its row is pressed ([press]) the thumb widens to 26 over .22 s, an on thumb keeping its right edge. All in one
 * draw lambda: a change redraws it and recomposes nothing per frame.
 *
 * It takes no touches of its own: a switch is pressed through the row that names it.
 */
@Composable
public fun VelvetSwitch(on: Boolean, modifier: Modifier = Modifier, press: PressSource? = null) {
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
                pressed -> ON_PRESSED_SHARE
                else -> 1f
            }
        travel.animateTo(target, Feels.Bounce.spec())
    }
    val track = rememberEased(if (on) 1f else 0f, TRACK_MS, Css.Ease)
    val ink = rememberEased(if (on) 1f else 0f, THUMB_INK_MS, Css.Ease)
    val wide = rememberEased(if (pressed) 1f else 0f, THUMB_WIDTH_MS, Css.Ease)
    Spacer(
        modifier
            .size(SwitchWidth, SwitchHeight)
            .semantics { toggleableState = ToggleableState(on) }
            .drawBehind {
                val off = VelvetColors.fg.copy(alpha = OFF_TRACK_ALPHA)
                drawRoundRect(
                    lerp(off, VelvetColors.action, track.value),
                    cornerRadius = CornerRadius(size.height / 2f),
                )
                val inset = Inset.toPx()
                val thumb = Thumb.toPx()
                val width = thumb + (ThumbPressed.toPx() - thumb) * wide.value
                drawRoundRect(
                    color = lerp(VelvetColors.fg, VelvetColors.onAction, ink.value),
                    topLeft = Offset(inset + TravelOn.toPx() * travel.value, inset),
                    size = Size(width, thumb),
                    cornerRadius = CornerRadius(thumb / 2f),
                )
            }
    )
}
