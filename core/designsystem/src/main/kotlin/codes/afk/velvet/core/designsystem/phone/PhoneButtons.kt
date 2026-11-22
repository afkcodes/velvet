package codes.afk.velvet.core.designsystem.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.ButtonLabel
import codes.afk.velvet.core.designsystem.component.ButtonStyle
import codes.afk.velvet.core.designsystem.component.container
import codes.afk.velvet.core.designsystem.component.content
import codes.afk.velvet.core.designsystem.icon.PhosphorIcon
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

// 52 dp is above the 48 dp minimum touch target; a button with a second line is 58.
private val ButtonHeight = 52.dp
private val TwoLineHeight = 58.dp
private val ButtonPadding = 20.dp
private val ButtonIconSize = 18.dp
private val SquareGlyph = 22.dp
private val RoundGlyph = 20.dp
private val ActionCircle = 48.dp

/**
 * A button for the phone: [text] with an optional [icon] before it and an optional [detail] line under it ("31 min
 * left"). [ButtonStyle.Primary] is the one white button; [ButtonStyle.Secondary] is white at 14 %. Radius 12, 52 dp
 * tall (58 with a detail). It sinks a little while pressed. Make it fill a row with `Modifier.weight` or
 * `fillMaxWidth`.
 */
@Composable
public fun PhoneButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: ButtonStyle = ButtonStyle.Secondary,
    icon: PhosphorIcon? = null,
    detail: String? = null,
) {
    PhoneButtonBox(
        onClick = onClick,
        fill = style.container(),
        shape = VelvetShapes.button,
        modifier = modifier.height(if (detail != null) TwoLineHeight else ButtonHeight),
    ) {
        ButtonLabel(
            text = text,
            style = style,
            iconSize = ButtonIconSize,
            modifier = Modifier.padding(horizontal = ButtonPadding),
            icon = icon,
            detail = detail,
        )
    }
}

/**
 * A square icon button for the phone (52 dp, radius 12), such as the watchlist next to Play. [contentDescription] says
 * what it does for screen readers: there is no visible label.
 */
@Composable
public fun PhoneIconButton(
    icon: PhosphorIcon,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: ButtonStyle = ButtonStyle.Secondary,
) {
    PhoneButtonBox(
        onClick = onClick,
        fill = style.container(),
        shape = VelvetShapes.button,
        modifier = modifier.size(ButtonHeight),
    ) {
        VelvetIcon(
            icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(SquareGlyph),
            tint = style.content(),
        )
    }
}

/**
 * A round icon button for the phone: 40 dp over artwork (the default), on page colour at 60 %, or any [size].
 * [contentDescription] says what it does.
 */
@Composable
public fun PhoneRoundButton(
    icon: PhosphorIcon,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 40.dp,
) {
    PhoneButtonBox(
        onClick = onClick,
        fill = VelvetColors.overArt,
        shape = VelvetShapes.circle,
        modifier = modifier.size(size),
    ) {
        VelvetIcon(icon, contentDescription = contentDescription, modifier = Modifier.size(RoundGlyph))
    }
}

/**
 * A 52 dp circle button with only an [icon], for controls over video (the player's transport and top row), in the fill
 * of [style]. [contentDescription] says what it does.
 */
@Composable
public fun PhoneCircleIconButton(
    icon: PhosphorIcon,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: ButtonStyle = ButtonStyle.Secondary,
) {
    PhoneButtonBox(
        onClick = onClick,
        fill = style.container(),
        shape = VelvetShapes.circle,
        modifier = modifier.size(ButtonHeight),
    ) {
        VelvetIcon(
            icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(SquareGlyph),
            active = style == ButtonStyle.Primary,
            tint = style.content(),
        )
    }
}

/**
 * A round action of a detail screen's action row: a 48 dp circle on white 14 % with its [label] under it (watchlist,
 * trailer, releases). The icon is filled while [active].
 */
@Composable
public fun PhoneRoundAction(
    icon: PhosphorIcon,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
) {
    val interactions = remember { MutableInteractionSource() }
    val scale = rememberPressScale(interactions)
    Column(
        modifier.pressScale(scale).defaultMinSize(minWidth = ActionCircle).tappable(interactions, onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier.size(ActionCircle).background(VelvetColors.secondary, VelvetShapes.circle),
            contentAlignment = Alignment.Center,
        ) {
            VelvetIcon(icon, contentDescription = null, modifier = Modifier.size(SquareGlyph), active = active)
        }
        BasicText(label, modifier = Modifier.clearAndSetSemantics {}, style = VelvetTheme.typography.caption)
    }
}

/** The pressable, shaped, filled box the phone's buttons are made of. */
@Composable
private fun PhoneButtonBox(
    onClick: () -> Unit,
    fill: Color,
    shape: Shape,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val interactions = remember { MutableInteractionSource() }
    val scale = rememberPressScale(interactions)
    Box(
        modifier.pressScale(scale).clip(shape).background(fill).tappable(interactions, onClick),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
