package codes.afk.velvet.core.designsystem.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.frost.frostGlass
import codes.afk.velvet.core.designsystem.icon.RemixIcon
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes

private val CircleSize = 48.dp
private val CircleGlyph = 22.dp
private val CapsuleSize = 44.dp
private val CapsuleInset = 2.dp

/** The capsule takes touches 2 dp past its edge all round, so its target is 48 dp. */
private val CapsuleTarget = 48.dp
private val CapsuleGlyph = 21.dp

/**
 * A round button of frost over artwork (48 dp, the hero's Info and My List): its [icon] in the chrome's Bone, the line
 * at rest and the fill while [active] (a saved title) or under the finger, when it also sinks to 92 %. [backdrop] is
 * what it frosts; [tracks] is read while drawing, for a button that moves across it (a pager's page).
 * [contentDescription] says what it does: there is no visible label.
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
) {
    val interactions = remember { MutableInteractionSource() }
    val scale = rememberPressScale(interactions, PressScales.GLASS_CIRCLE, PressScales.MILLIS)
    val pressed = interactions.collectIsPressedAsState().value
    Box(
        modifier
            .pressScale(scale)
            .size(CircleSize)
            .frostGlass(backdrop, tracks = tracks)
            .tappable(interactions, onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        VelvetIcon(icon, null, Modifier.size(CircleGlyph), tint = VelvetColors.chrome, active = active || pressed)
    }
}

/**
 * A button in a small capsule of frost (44 dp, padding 2), the top row's Settings: a 40 dp circle whose [icon] is Bone,
 * the line at rest and the fill under the finger, when the circle also lights with the chrome's 10 %. It is laid out 48
 * dp square, the capsule centred in it, so the whole of a thumb's target answers; place it 2 dp further out than the
 * capsule should stand.
 */
@Composable
public fun GlassCapsuleButton(
    icon: RemixIcon,
    contentDescription: String,
    onClick: () -> Unit,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
) {
    val interactions = remember { MutableInteractionSource() }
    val pressed = interactions.collectIsPressedAsState().value
    Box(
        modifier.size(CapsuleTarget).tappable(interactions, onClick).semantics {
            this.contentDescription = contentDescription
        },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(CapsuleSize)
                .frostGlass(backdrop)
                .padding(CapsuleInset)
                .background(if (pressed) VelvetColors.chromeOn else Color.Transparent, VelvetShapes.circle),
            contentAlignment = Alignment.Center,
        ) {
            VelvetIcon(icon, null, Modifier.size(CapsuleGlyph), tint = VelvetColors.fg, active = pressed)
        }
    }
}
