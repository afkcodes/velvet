package codes.afk.velvet.core.designsystem.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.frost.frostGlass
import codes.afk.velvet.core.designsystem.icon.RemixIcon
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.motion.popOnChange
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes

private val CircleSize = 48.dp
private val CircleGlyph = 22.dp
private val CapsuleSize = 44.dp
private val CapsuleInset = 2.dp

/** The capsule takes touches 2 dp past its edge all round, so its target is 48 dp. */
private val CapsuleTarget = 48.dp
private val CapsuleGlyph = 21.dp

/** Uta's like pops from .6 of its size. */
private const val LIKE_POP_FROM = .6f

/**
 * A round button of frost over artwork (48 dp, the hero's Info and My List): its [icon] in the chrome's Bone, the line
 * at rest and the fill while [active] (a saved title) or under the finger. It goes down to 90 % when pressed, as Uta's
 * controls do. [backdrop] is what it frosts; [tracks] is read while drawing, for a button that moves across it (a
 * pager's page). [contentDescription] says what it does: there is no visible label. [popKey] pops the glyph from .6 on
 * `Feels.Press` each time it changes, never at first: Uta's like, for My List. [haptic] for the affirmative actions.
 * [diameter] is 48 on a hero, 44 in a top row (a title page's Back and ⋯).
 */
@Composable
public fun GlassCircleButton(
    icon: RemixIcon,
    contentDescription: String,
    onClick: () -> Unit,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    tracks: (() -> Unit)? = null,
    popKey: Any? = null,
    haptic: Boolean = false,
    diameter: Dp = CircleSize,
) {
    val source = remember { PressSource() }
    val pressed = rememberPressed(source)
    Box(
        modifier
            .pressable(onClick, haptic = haptic, contentDescription = contentDescription, source = source)
            .size(diameter)
            .frostGlass(backdrop, tracks = tracks),
        contentAlignment = Alignment.Center,
    ) {
        VelvetIcon(
            icon,
            null,
            Modifier.size(CircleGlyph).popOnChange(popKey, LIKE_POP_FROM),
            tint = VelvetColors.chrome,
            active = active || pressed.value,
        )
    }
}

/**
 * A button in a small capsule of frost (44 dp, padding 2), the top row's Settings: a 40 dp circle whose [icon] is Bone,
 * the line at rest and the fill under the finger, when the circle also lights with the chrome's 10 %. It goes down to
 * 90 % when pressed. It is laid out 48 dp square, the capsule centred in it, so the whole of a thumb's target answers;
 * place it 2 dp further out than the capsule should stand.
 */
@Composable
public fun GlassCapsuleButton(
    icon: RemixIcon,
    contentDescription: String,
    onClick: () -> Unit,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
) {
    val source = remember { PressSource() }
    val pressed = rememberPressed(source)
    Box(
        modifier.size(CapsuleTarget).pressable(onClick, contentDescription = contentDescription, source = source),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(CapsuleSize)
                .frostGlass(backdrop)
                .padding(CapsuleInset)
                .background(if (pressed.value) VelvetColors.chromeOn else Color.Transparent, VelvetShapes.circle),
            contentAlignment = Alignment.Center,
        ) {
            VelvetIcon(icon, null, Modifier.size(CapsuleGlyph), tint = VelvetColors.fg, active = pressed.value)
        }
    }
}
