package codes.afk.velvet.core.designsystem.hanji

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.motion.PressScale
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.phone.touchTarget
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

/**
 * A pill button on the phone (Hanji's `.hj-btn`, ADR 0020): [text] with an optional [icon] before it and a [value]
 * after it, in the fill of [kind] at [size]. A press scales it (`pressable`), never a ripple; [haptic] only for Play
 * and My List. Over a picture use [ButtonKind.Over], which carries its own dark. While [busy] (saving, checking) the
 * spinner turns where the glyph stands and a press does nothing; the button keeps its size.
 *
 * Where nothing around it leaves a finger room (the player, over a film that takes every other touch), give it a
 * [target]: it is then laid out at least 48 dp tall, drawn at its size where [target] puts it in that room.
 */
@Composable
public fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.Secondary,
    size: ButtonSize = ButtonSize.Regular,
    icon: VelvetGlyph? = null,
    value: String? = null,
    haptic: Boolean = false,
    busy: Boolean = false,
    target: Alignment? = null,
) {
    val colors = VelvetTheme.colors
    val ink = kind.ink(colors)
    val valueInk = if (kind == ButtonKind.Over) ink else ink.copy(alpha = VALUE_ALPHA)
    Box(
        modifier
            .pressable(onClick = onClick, scale = PressScale.CONTROL, haptic = haptic, enabled = !busy)
            .then(if (target != null) Modifier.touchTarget(target) else Modifier)
            .height(size.height)
            .pillFill(kind.fill(colors), kind.line(colors)),
        contentAlignment = Alignment.Center,
    ) {
        PillContent(
            text = text,
            style = size.label(VelvetTheme.type),
            size = size,
            ink = { ink },
            icon = icon,
            value = value,
            valueInk = { valueInk },
            overPicture = kind == ButtonKind.Over,
            glyph = GlyphInk(ink),
            busy = busy,
        )
    }
}

/**
 * A circle button on the phone with only an [icon] (icon-only buttons are circles), [diameter] across with a [glyph]
 * glyph, in the fill of [kind]; [contentDescription] says what it does. It is laid out at least 48 dp for the finger
 * however small it is drawn. The glyph is the solid one when [active] (a saved title); [haptic] only for Play and My
 * List.
 */
@Composable
public fun CircleButton(
    icon: VelvetGlyph,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.Over,
    diameter: Dp = ButtonSize.Regular.height,
    glyph: Dp = 22.dp,
    active: Boolean = false,
    haptic: Boolean = false,
) {
    val colors = VelvetTheme.colors
    Box(
        modifier
            .pressable(
                onClick = onClick,
                scale = PressScale.CONTROL,
                haptic = haptic,
                contentDescription = contentDescription,
            )
            .touchTarget()
            .size(diameter)
            .pillFill(kind.fill(colors), kind.line(colors)),
        contentAlignment = Alignment.Center,
    ) {
        VelvetIcon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(glyph),
            active = active,
            tint = kind.ink(colors),
        )
    }
}
