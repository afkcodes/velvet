package codes.afk.velvet.core.designsystem.hanji

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

private val CountGap = 8.dp
private val SideGap = 12.dp
private val ChevronGap = 2.dp
private val Chevron = 16.dp

/**
 * A section's head (`.vv-sec`): its [title] (19/24 semibold), an optional [count] in DM Mono after it, dim ("4"), and
 * on the phone an optional [action] at the far end in the accent's words with a chevron ("See all"), which [onAction]
 * answers. The title and the count share a baseline. On TV a section has no action: its rows are reached with the
 * D-pad.
 */
@Composable
public fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    count: String? = null,
    action: String? = null,
    onAction: () -> Unit = {},
) {
    val colors = VelvetTheme.colors
    val type = VelvetTheme.type
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(SideGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f)) {
            BasicText(
                title,
                Modifier.alignByBaseline().weight(1f, fill = false),
                style = type.heading,
                color = { colors.fg },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (count != null) {
                Spacer(Modifier.width(CountGap))
                BasicText(count, Modifier.alignByBaseline(), style = type.mono, color = { colors.fgDim }, maxLines = 1)
            }
        }
        if (action != null) SeeAll(action, onAction)
    }
}

@Composable
private fun SeeAll(action: String, onAction: () -> Unit) {
    val ink = VelvetTheme.colors.accentText
    Row(
        Modifier.pressable(onClick = onAction).padding(vertical = ChevronGap),
        horizontalArrangement = Arrangement.spacedBy(ChevronGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(action, style = VelvetTheme.type.action, color = { ink }, maxLines = 1)
        VelvetIcon(VelvetGlyph.ChevronRight, contentDescription = null, modifier = Modifier.size(Chevron), tint = ink)
    }
}
