package codes.afk.velvet.core.designsystem.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.frost.frostGlass
import codes.afk.velvet.core.designsystem.motion.PressScale
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import kotlinx.collections.immutable.ImmutableList

// The mock's `.seasons`: a small piece of the tab bar's glass, 36 tall with 3 inside; segments 30 tall, 13 to the side.
private val SwitchHeight = 36.dp
private val SwitchInset = 3.dp
private val SegmentHeight = 30.dp
private val SegmentSide = 13.dp
private val CountGap = 5.dp

/** One choice of a [GlassSegments]: its [label] ("Season 2", "4K") and, when it helps, how many it holds. */
@Immutable public class Segment(public val key: String, public val label: String, public val count: Int? = null)

/**
 * A switch of a few choices in frost (a title's seasons, the sources' resolutions): the chosen one lit with the
 * chrome's 10 % and its label whole and semibold, the others in the chrome at 52 %. A [Segment.count] follows its
 * label, tertiary. [backdrop] is what it frosts.
 */
@Composable
public fun GlassSegments(
    segments: ImmutableList<Segment>,
    selected: String,
    onSelect: (String) -> Unit,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.height(SwitchHeight).frostGlass(backdrop).padding(SwitchInset),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        segments.forEach { segment -> SegmentItem(segment, segment.key == selected, onSelect) }
    }
}

@Composable
private fun SegmentItem(segment: Segment, chosen: Boolean, onSelect: (String) -> Unit) {
    val type = VelvetTheme.typography
    Row(
        Modifier.height(SegmentHeight)
            .pressable({ onSelect(segment.key) }, scale = PressScale.CONTROL, role = Role.Tab)
            .then(if (chosen) Modifier.background(VelvetColors.chromeOn, VelvetShapes.pill) else Modifier)
            .padding(horizontal = SegmentSide)
            .testTag("segment:${segment.key}"),
        horizontalArrangement = Arrangement.spacedBy(CountGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val label =
            if (chosen) type.segment.copy(color = VelvetColors.chrome, fontWeight = FontWeight.SemiBold)
            else type.segment
        BasicText(segment.label, style = label, maxLines = 1)
        segment.count?.let {
            BasicText(it.toString(), style = type.segment.copy(color = VelvetColors.fg3), maxLines = 1)
        }
    }
}
