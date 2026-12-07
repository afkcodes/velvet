package codes.afk.velvet.core.designsystem.phone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.frost.frostGlass
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

// `.chip`: a capsule of frost 36 tall, 11 dp before a 17 dp glyph at 52 %, 7 dp to its label, 14 dp after it.
private val ChipHeight = 36.dp
private val ChipStart = 11.dp
private val ChipEnd = 14.dp
private val ChipGap = 7.dp
private val ChipGlyph = 17.dp

// `.gives span`: the same, smaller and not tappable: 30 tall, 9 and 12 dp in, a 16 dp glyph, 6 dp to the label.
private val TagHeight = 30.dp
private val TagStart = 9.dp
private val TagEnd = 12.dp
private val TagGap = 6.dp
private val TagGlyph = 16.dp

/**
 * A chip of frost (`.chip`): a line [icon] at 52 % and [text] in the chrome's Bone, over [backdrop]. A recent search,
 * an alternative to try. It goes down to 90 % when pressed; [onLongClick] is what holding it does, if anything.
 */
@Composable
public fun GlassChip(
    text: String,
    icon: VelvetGlyph,
    onClick: () -> Unit,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
) {
    Row(
        modifier
            .pressable(onClick, onLongClick = onLongClick)
            .height(ChipHeight)
            .frostGlass(backdrop)
            .padding(start = ChipStart, end = ChipEnd),
        horizontalArrangement = Arrangement.spacedBy(ChipGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VelvetIcon(icon, null, Modifier.size(ChipGlyph), tint = VelvetColors.chrome2)
        BasicText(text, style = VelvetTheme.typography.chipLabel, maxLines = 1)
    }
}

/** A small tag of frost that only says something (`.gives span`): what an add-on provides. */
@Composable
public fun GlassTag(text: String, icon: VelvetGlyph, backdrop: Backdrop?, modifier: Modifier = Modifier) {
    Row(
        modifier.height(TagHeight).frostGlass(backdrop).padding(start = TagStart, end = TagEnd),
        horizontalArrangement = Arrangement.spacedBy(TagGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VelvetIcon(icon, null, Modifier.size(TagGlyph), tint = VelvetColors.chrome2)
        BasicText(text, style = VelvetTheme.typography.tagLabel, maxLines = 1)
    }
}
