package codes.afk.velvet.core.designsystem.tv

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import codes.afk.velvet.core.designsystem.component.ButtonLabel
import codes.afk.velvet.core.designsystem.component.ButtonStyle
import codes.afk.velvet.core.designsystem.component.container
import codes.afk.velvet.core.designsystem.component.content
import codes.afk.velvet.core.designsystem.focus.tvFocusLift
import codes.afk.velvet.core.designsystem.icon.RemixIcon
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes

private val ButtonHeight = 46.dp
private val TwoLineHeight = 52.dp
private val ButtonPadding = 24.dp
private val ButtonIconSize = 17.dp
private val RoundSize = 40.dp
private val RoundGlyph = 20.dp

/**
 * A button for TV: [text] with an optional [icon] before it and an optional [detail] line under it ("31 min left").
 * [ButtonStyle.Primary] is the one white button; [ButtonStyle.Secondary] is white at 14 %. A pill (ADR 0008: buttons
 * are pills), 46 dp tall, 52 with a detail and still a pill. Focus grows it to 1.07 with a soft shadow of the same
 * shape, never a border; click and long-press come from tv-material's `Surface`. The icon is the fill while the button
 * is focused or [active] (a toggle that is on). While [busy] (Play looking for a release) Uta's spinner takes the
 * icon's place and the button keeps its size.
 */
@Composable
public fun TvButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: ButtonStyle = ButtonStyle.Secondary,
    icon: RemixIcon? = null,
    detail: String? = null,
    active: Boolean = false,
    busy: Boolean = false,
) {
    TvButtonSurface(
        onClick = onClick,
        fill = style.container(),
        shape = VelvetShapes.pill,
        modifier = modifier.height(if (detail != null) TwoLineHeight else ButtonHeight),
    ) { focused ->
        Box(Modifier.fillMaxHeight(), contentAlignment = Alignment.Center) {
            ButtonLabel(
                text = text,
                style = style,
                iconSize = ButtonIconSize,
                modifier = Modifier.padding(horizontal = ButtonPadding),
                icon = icon,
                detail = detail,
                active = active || focused,
                busy = busy,
            )
        }
    }
}

/**
 * A square icon button for TV (46 dp, radius 12). [contentDescription] says what it does: there is no label. The icon
 * is the fill while the button is focused or [active] (a toggle that is on, such as a saved watchlist).
 */
@Composable
public fun TvIconButton(
    icon: RemixIcon,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: ButtonStyle = ButtonStyle.Secondary,
    active: Boolean = false,
) {
    TvButtonSurface(
        onClick = onClick,
        fill = style.container(),
        shape = VelvetShapes.button,
        modifier = modifier.size(ButtonHeight),
    ) { focused ->
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            VelvetIcon(
                icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(ButtonIconSize + 1.dp),
                active = active || focused,
                tint = style.content(),
            )
        }
    }
}

/**
 * A 46 dp circle button for TV with only an [icon], for controls over video, in the fill of [style]. The icon is the
 * fill while the button is focused. [onLongClick], when given, is what holding OK does (the screen shows its hint).
 */
@Composable
public fun TvCircleIconButton(
    icon: RemixIcon,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: ButtonStyle = ButtonStyle.Secondary,
    onLongClick: (() -> Unit)? = null,
) {
    TvButtonSurface(
        onClick = onClick,
        fill = style.container(),
        shape = VelvetShapes.circle,
        modifier = modifier.size(ButtonHeight),
        onLongClick = onLongClick,
    ) { focused ->
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            VelvetIcon(
                icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(ButtonIconSize + 1.dp),
                active = focused,
                tint = style.content(),
            )
        }
    }
}

/** A round icon button for TV, 40 dp over artwork by default. The icon is the fill while the button is focused. */
@Composable
public fun TvRoundButton(
    icon: RemixIcon,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = RoundSize,
) {
    TvButtonSurface(
        onClick = onClick,
        fill = VelvetColors.overArt,
        shape = VelvetShapes.circle,
        modifier = modifier.size(size),
    ) { focused ->
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            VelvetIcon(
                icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(RoundGlyph),
                active = focused,
            )
        }
    }
}

/**
 * The tv-material `Surface` every TV button shares: Velvet's fill, Marquee's focus lift, no border, no glow. [content]
 * is told whether the button is focused, so its icon can switch to the fill. [onLongClick] is a held OK's.
 */
@Composable
internal fun TvButtonSurface(
    onClick: () -> Unit,
    fill: Color,
    shape: Shape,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    content: @Composable BoxScope.(focused: Boolean) -> Unit,
) {
    val interactions = remember { MutableInteractionSource() }
    val focused = interactions.collectIsFocusedAsState().value
    Surface(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier.tvFocusLift(interactions, shape),
        shape = ClickableSurfaceDefaults.shape(shape),
        colors =
            ClickableSurfaceDefaults.colors(
                containerColor = fill,
                contentColor = Color.Unspecified,
                focusedContainerColor = fill,
                focusedContentColor = Color.Unspecified,
                pressedContainerColor = fill,
                pressedContentColor = Color.Unspecified,
                disabledContainerColor = fill,
                disabledContentColor = Color.Unspecified,
            ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1f, pressedScale = 1f),
        border = noBorder(),
        glow = noGlow(),
        interactionSource = interactions,
    ) {
        content(focused)
    }
}
