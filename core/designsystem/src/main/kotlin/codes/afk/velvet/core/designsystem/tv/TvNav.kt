package codes.afk.velvet.core.designsystem.tv

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import codes.afk.velvet.core.designsystem.focus.tvFocusLift
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

private val NavHeight = 34.dp
private val NavPadding = 14.dp
private val NavIconPadding = 7.dp
private val NavIconSize = 20.dp

/**
 * A page of the TV's top bar: a text tab. The [current] page is white, the others secondary text; focus lifts the tab
 * (1.07, a soft shadow and a white 10 % fill), never a border. Focus, click and the rest of the D-pad behaviour come
 * from tv-material's `Surface`.
 */
@Composable
public fun TvNavLabel(text: String, current: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interactions = remember { MutableInteractionSource() }
    NavSurface(onClick, current, interactions, modifier.height(NavHeight)) {
        BasicText(
            text,
            modifier = Modifier.padding(horizontal = NavPadding),
            style = VelvetTheme.typography.navLabel,
            color = { navColor(current) },
        )
    }
}

/**
 * An icon-only page of the TV's top bar (Search and Settings). [contentDescription] names it for screen readers. The
 * icon is the active glyph (the fill) while the page is current or focused, the line otherwise.
 */
@Composable
public fun TvNavIcon(
    icon: VelvetGlyph,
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
            tint = navColor(current),
        )
    }
}

private fun navColor(current: Boolean): Color = if (current) VelvetColors.fg else VelvetColors.fg2

@Composable
private fun NavSurface(
    onClick: () -> Unit,
    current: Boolean,
    interactions: MutableInteractionSource,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier =
            modifier.tvFocusLift(interactions, VelvetShapes.pill, rowFill = true).semantics { selected = current },
        shape = ClickableSurfaceDefaults.shape(VelvetShapes.pill),
        colors = transparentColors(),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1f, pressedScale = 1f),
        border = noBorder(),
        glow = noGlow(),
        interactionSource = interactions,
    ) {
        Box(Modifier.fillMaxHeight(), contentAlignment = Alignment.Center) { content() }
    }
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
