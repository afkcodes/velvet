package codes.afk.velvet.core.designsystem.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.ButtonColors
import codes.afk.velvet.core.designsystem.component.ButtonStyle
import codes.afk.velvet.core.designsystem.component.phoneButtonColors
import codes.afk.velvet.core.designsystem.icon.PhosphorIcon
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

// 52 dp is above the 48 dp minimum touch target.
private val ButtonHeight = 52.dp
private val ButtonPadding = 18.dp
private val ButtonGap = 10.dp
private val GlyphSize = 22.dp

/**
 * A pill button for the phone: a [text] label with an optional [icon] before it and a [detail] after it ("1 h 38 min").
 * [ButtonStyle.Primary] is the title's tint with the icon filled; [ButtonStyle.Secondary] is translucent white. It
 * sinks a little while pressed. Make it fill a row with `Modifier.weight` or `fillMaxWidth`.
 */
@Composable
public fun PhonePillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: ButtonStyle = ButtonStyle.Secondary,
    icon: PhosphorIcon? = null,
    detail: String? = null,
) {
    val colors = rememberColors(style)
    PhoneButtonBox(
        onClick = onClick,
        colors = colors,
        shape = VelvetShapes.pill,
        modifier = modifier.height(ButtonHeight),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = ButtonPadding),
            horizontalArrangement = Arrangement.spacedBy(ButtonGap, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                VelvetIcon(
                    icon,
                    contentDescription = null,
                    modifier = Modifier.size(GlyphSize),
                    active = style == ButtonStyle.Primary,
                    tint = colors.content,
                )
            }
            BasicText(text, style = VelvetTheme.typography.button, color = { colors.content })
            if (detail != null) {
                BasicText(
                    detail,
                    style = VelvetTheme.typography.buttonDetail,
                    color = { colors.content.copy(alpha = 0.8f) },
                )
            }
        }
    }
}

/**
 * A circle button for the phone with only an [icon]. [contentDescription] says what it does, for screen readers: there
 * is no visible label.
 */
@Composable
public fun PhoneCircleIconButton(
    icon: PhosphorIcon,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: ButtonStyle = ButtonStyle.Secondary,
) {
    val colors = rememberColors(style)
    PhoneButtonBox(
        onClick = onClick,
        colors = colors,
        shape = VelvetShapes.circle,
        modifier = modifier.size(ButtonHeight),
    ) {
        VelvetIcon(
            icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(GlyphSize),
            active = style == ButtonStyle.Primary,
            tint = colors.content,
        )
    }
}

@Composable
private fun rememberColors(style: ButtonStyle): ButtonColors {
    val tint = VelvetTheme.tint.tint
    return remember(style, tint) { phoneButtonColors(style, tint) }
}

/** The pressable, shaped, filled box both phone buttons are made of. */
@Composable
private fun PhoneButtonBox(
    onClick: () -> Unit,
    colors: ButtonColors,
    shape: Shape,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val interactions = remember { MutableInteractionSource() }
    val scale = rememberPressScale(interactions)
    Row(
        modifier = modifier.pressScale(scale).clip(shape).background(colors.container).tappable(interactions, onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        content()
    }
}
