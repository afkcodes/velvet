package codes.afk.velvet.core.designsystem.tv

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.Surface
import codes.afk.velvet.core.designsystem.component.ButtonColors
import codes.afk.velvet.core.designsystem.component.ButtonStyle
import codes.afk.velvet.core.designsystem.component.tvButtonColors
import codes.afk.velvet.core.designsystem.icon.PhosphorIcon
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

private val ButtonHeight = 38.dp
private val ButtonPadding = 18.dp
private val ButtonGap = 7.dp
private val ButtonIconSize = 15.dp
private val IconButtonGlyphSize = 16.dp
private const val SECONDARY_FOCUS_SCALE = 1.05f
private const val PRIMARY_FOCUS_SCALE = 1.08f
private val PrimaryGlowElevation = 20.dp

/**
 * A pill button for TV: a [text] label with an optional [icon] before it and a [detail] after it ("1 h 38 min").
 *
 * [ButtonStyle.Primary] is the title's tint (dimmed until focused, glowing when focused); [ButtonStyle.Secondary] is
 * translucent white that fills solid when focused. The icon is filled while focused, and always on a primary button.
 * Focus, click and long-press come from tv-material's `Surface`; its border and default glow are switched off.
 */
@Composable
public fun TvPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: ButtonStyle = ButtonStyle.Secondary,
    icon: PhosphorIcon? = null,
    detail: String? = null,
) {
    val interactions = remember { MutableInteractionSource() }
    val focused = interactions.collectIsFocusedAsState().value
    TvButtonSurface(
        onClick = onClick,
        style = style,
        shape = VelvetShapes.pill,
        interactions = interactions,
        modifier = modifier.height(ButtonHeight),
    ) {
        Row(
            modifier = Modifier.fillMaxHeight().padding(horizontal = ButtonPadding),
            horizontalArrangement = Arrangement.spacedBy(ButtonGap, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val content = LocalContentColor.current
            if (icon != null) {
                VelvetIcon(
                    icon,
                    contentDescription = null,
                    modifier = Modifier.size(ButtonIconSize),
                    active = focused || style == ButtonStyle.Primary,
                    tint = content,
                )
            }
            BasicText(text, style = VelvetTheme.typography.button, color = { content })
            if (detail != null) {
                BasicText(detail, style = VelvetTheme.typography.buttonDetail, color = { content.copy(alpha = 0.8f) })
            }
        }
    }
}

/**
 * A circle button for TV with only an [icon]. [contentDescription] says what it does, for screen readers: there is no
 * visible label. The icon is filled while focused.
 */
@Composable
public fun TvCircleIconButton(
    icon: PhosphorIcon,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: ButtonStyle = ButtonStyle.Secondary,
) {
    val interactions = remember { MutableInteractionSource() }
    val focused = interactions.collectIsFocusedAsState().value
    TvButtonSurface(
        onClick = onClick,
        style = style,
        shape = VelvetShapes.circle,
        interactions = interactions,
        modifier = modifier.size(ButtonHeight),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            VelvetIcon(
                icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(IconButtonGlyphSize),
                active = focused || style == ButtonStyle.Primary,
                tint = LocalContentColor.current,
            )
        }
    }
}

/** The tv-material `Surface` both buttons share, with Velvet's colours, scale and glow and no border. */
@Composable
private fun TvButtonSurface(
    onClick: () -> Unit,
    style: ButtonStyle,
    shape: Shape,
    interactions: MutableInteractionSource,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val tint = VelvetTheme.tint.tint
    val colors = remember(style, tint) { tvButtonColors(style, tint) }
    val primary = style == ButtonStyle.Primary
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = ClickableSurfaceDefaults.shape(shape),
        colors = surfaceColors(colors),
        scale =
            ClickableSurfaceDefaults.scale(
                focusedScale = if (primary) PRIMARY_FOCUS_SCALE else SECONDARY_FOCUS_SCALE,
                pressedScale = 1f,
            ),
        border = noBorder(),
        glow = if (primary) ClickableSurfaceDefaults.glow(focusedGlow = Glow(tint, PrimaryGlowElevation)) else noGlow(),
        interactionSource = interactions,
        content = content,
    )
}

@Composable
private fun surfaceColors(colors: ButtonColors) =
    ClickableSurfaceDefaults.colors(
        containerColor = colors.container,
        contentColor = colors.content,
        focusedContainerColor = colors.focusedContainer,
        focusedContentColor = colors.focusedContent,
        pressedContainerColor = colors.focusedContainer,
        pressedContentColor = colors.focusedContent,
        disabledContainerColor = colors.container,
        disabledContentColor = colors.content,
    )
