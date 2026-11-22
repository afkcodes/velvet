package codes.afk.velvet.core.designsystem.tv

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import codes.afk.velvet.core.designsystem.icon.PhosphorIcon
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetMotion
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

private val NavHeight = 32.dp
private val NavPadding = 8.dp
private val NavIconPadding = 6.dp
private val NavIconSize = 17.dp
private val UnderlineThickness = 1.5.dp
private val UnderlineInset = 3.dp

/** Pages that are not the current one step back to 60% (6:1 on black, so they still pass). */
private const val NOT_CURRENT_ALPHA = 0.6f

private val NavShadow =
    Shadow(color = VelvetColors.ground.copy(alpha = 0.55f), offset = Offset(0f, 2f), blurRadius = 14f)

/**
 * A page of the TV's top navigation: light type over the artwork, no panel. The [current] page is [VelvetColors.fg],
 * the others 60%, and focus makes a label white and draws an underline in the title's tint. Focus, click and the rest
 * of the D-pad behaviour come from tv-material's `Surface`, whose border and glow are switched off.
 */
@Composable
public fun TvNavLabel(text: String, current: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interactions = remember { MutableInteractionSource() }
    val focused = interactions.collectIsFocusedAsState().value
    val typography = VelvetTheme.typography
    val style = remember(typography) { typography.navLabel.copy(shadow = NavShadow) }
    NavSurface(onClick, current, interactions, modifier.height(NavHeight)) {
        BasicText(
            text,
            modifier = Modifier.padding(horizontal = NavPadding),
            style = style,
            color = { navColor(current, focused) },
        )
    }
}

/**
 * An icon-only page of the TV's top navigation (Search and Settings). [contentDescription] names it for screen readers.
 * The icon is filled while the page is current or focused.
 */
@Composable
public fun TvNavIcon(
    icon: PhosphorIcon,
    contentDescription: String,
    current: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactions = remember { MutableInteractionSource() }
    val focused = interactions.collectIsFocusedAsState().value
    NavSurface(onClick, current, interactions, modifier.height(NavHeight)) {
        VelvetIcon(
            icon,
            contentDescription = contentDescription,
            modifier = Modifier.padding(horizontal = NavIconPadding).size(NavIconSize),
            active = current || focused,
            tint = navColor(current, focused),
        )
    }
}

private fun navColor(current: Boolean, focused: Boolean): Color =
    when {
        focused -> Color.White
        current -> VelvetColors.fg
        else -> VelvetColors.fg.copy(alpha = NOT_CURRENT_ALPHA)
    }

@Composable
private fun NavSurface(
    onClick: () -> Unit,
    current: Boolean,
    interactions: MutableInteractionSource,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val underline =
        animateFloatAsState(
            targetValue = if (interactions.collectIsFocusedAsState().value) 1f else 0f,
            animationSpec = tween(VelvetMotion.FastMillis, easing = VelvetMotion.standardEasing),
            label = "underline",
        )
    val tint = VelvetTheme.tint.tint
    Surface(
        onClick = onClick,
        modifier = modifier.semantics { selected = current },
        shape = ClickableSurfaceDefaults.shape(VelvetShapes.pill),
        colors = transparentColors(),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1f, pressedScale = 1f),
        border = noBorder(),
        glow = noGlow(),
        interactionSource = interactions,
    ) {
        Box(Modifier.underline(underline, tint), contentAlignment = Alignment.Center) { content() }
    }
}

/** The focus underline: 1.5 dp (3 px at 1080p) in the title's tint, growing from the middle. Drawn, never laid out. */
private fun Modifier.underline(progress: State<Float>, tint: Color): Modifier = drawBehind {
    val fraction = progress.value
    if (fraction <= 0f) return@drawBehind
    val thickness = UnderlineThickness.toPx()
    val width = (size.width - 2 * NavPadding.toPx()) * fraction
    drawRoundRect(
        color = tint,
        topLeft = Offset((size.width - width) / 2f, size.height - UnderlineInset.toPx() - thickness),
        size = Size(width, thickness),
        cornerRadius = CornerRadius(thickness / 2f),
    )
}

@Composable
private fun transparentColors() =
    ClickableSurfaceDefaults.colors(
        containerColor = Color.Transparent,
        contentColor = Color.Transparent,
        focusedContainerColor = Color.Transparent,
        focusedContentColor = Color.Transparent,
        pressedContainerColor = Color.Transparent,
        pressedContentColor = Color.Transparent,
        disabledContainerColor = Color.Transparent,
        disabledContentColor = Color.Transparent,
    )
