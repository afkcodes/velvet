package codes.afk.velvet.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import codes.afk.velvet.core.designsystem.focus.tvFocusLift
import codes.afk.velvet.core.designsystem.phone.pressScale
import codes.afk.velvet.core.designsystem.phone.rememberPressScale
import codes.afk.velvet.core.designsystem.phone.tappable
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.noBorder
import codes.afk.velvet.core.designsystem.tv.noGlow

private val PillHeight = 34.dp
private val PillPadding = 15.dp
private const val COUNT_ALPHA = 0.6f

private fun pillFill(selected: Boolean): Color = if (selected) VelvetColors.action else VelvetColors.pill

private fun pillContent(selected: Boolean): Color = if (selected) VelvetColors.onAction else VelvetColors.fg2

@Composable
private fun PillLabel(text: String, selected: Boolean, count: String?, modifier: Modifier = Modifier) {
    val color = pillContent(selected)
    Row(
        modifier.height(PillHeight).padding(horizontal = PillPadding),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(text, style = VelvetTheme.typography.pill, color = { color })
        if (count != null) {
            BasicText(count, style = VelvetTheme.typography.pill, color = { color.copy(alpha = COUNT_ALPHA) })
        }
    }
}

/**
 * A filter pill on the phone (Watchlist, Season 2): white 10 %, or white with page-coloured text when [selected]. An
 * optional [count] follows the label at 60 %.
 */
@Composable
public fun PhonePill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    count: String? = null,
) {
    val interactions = remember { MutableInteractionSource() }
    val scale = rememberPressScale(interactions)
    PillLabel(
        text,
        selected,
        count,
        modifier
            .pressScale(scale)
            .clip(VelvetShapes.pill)
            .background(pillFill(selected))
            .tappable(interactions, onClick)
            .semantics { this.selected = selected },
    )
}

/** A filter pill on TV: the same pill, lifted by focus (1.07 and a soft shadow). */
@Composable
public fun TvPill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    count: String? = null,
) {
    val interactions = remember { MutableInteractionSource() }
    val fill = pillFill(selected)
    Surface(
        onClick = onClick,
        modifier = modifier.tvFocusLift(interactions, VelvetShapes.pill).semantics { this.selected = selected },
        shape = ClickableSurfaceDefaults.shape(VelvetShapes.pill),
        colors =
            ClickableSurfaceDefaults.colors(
                containerColor = fill,
                contentColor = Color.Unspecified,
                focusedContainerColor = fill,
                focusedContentColor = Color.Unspecified,
                pressedContainerColor = fill,
                pressedContentColor = Color.Unspecified,
            ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1f, pressedScale = 1f),
        border = noBorder(),
        glow = noGlow(),
        interactionSource = interactions,
    ) {
        PillLabel(text, selected, count)
    }
}
