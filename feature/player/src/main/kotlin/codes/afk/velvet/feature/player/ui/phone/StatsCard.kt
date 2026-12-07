package codes.afk.velvet.feature.player.ui.phone

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.hanji.overFill
import codes.afk.velvet.core.designsystem.theme.VelvetRadius
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.player.PlayerActions
import codes.afk.velvet.feature.player.R
import codes.afk.velvet.feature.player.StatRow
import codes.afk.velvet.feature.player.StatSection
import java.util.Locale
import kotlin.math.min
import kotlinx.collections.immutable.ImmutableList

// `.stats`: 70 from the top, as far in as the controls, Hanji's large radius, padding 12 / 16 / 14; names 92 wide, 10
// before their values,
// rows 4 apart, 6 under the label. It reaches down to 24 above the foot (clear of the gesture area) and scrolls inside
// itself; each section's name stands 12 above it and 4 above its first row.
//
// 400 wide, not the mock's 330: at 330 nearly every value wraps to two lines on the POCO, at 400 most fit on one, and
// the 873 dp screen keeps more than half its picture clear (the architect's design decision, delegated by the owner,
// 2026-11-25). In a window too narrow for that, the card takes at most half the room right of its margin.
private val StatsTop = 70.dp
private val StatsFoot = 24.dp
private val StatsWidth = 400.dp
private val StatsRadius = VelvetRadius.lg
private val StatsShape = RoundedCornerShape(StatsRadius)
private val StatsPadTop = 12.dp
private val StatsPadSide = 16.dp
private val StatsPadFoot = 14.dp
private val StatNameWidth = 92.dp
private val StatGap = 10.dp
private val StatRowGap = 4.dp
private val StatsLabelBelow = 6.dp
private val SectionAbove = 12.dp
private val SectionBelow = 4.dp

/**
 * Stats for nerds (`.stats`): a quiet card carrying its own dark over the film, its sections under their names, each
 * line's name and its value in DM Mono. As tall as the screen lets it be, it scrolls inside itself ([scroll], kept by
 * the caller while the card comes and goes): a drag on it moves it, never the film's brightness, volume or place. A tap
 * on it is the film's: it brings the controls.
 */
@Composable
internal fun StatsCard(
    sections: ImmutableList<StatSection>,
    scroll: ScrollState,
    actions: PlayerActions,
    modifier: Modifier = Modifier,
) {
    val type = VelvetTheme.type
    val colors = VelvetTheme.colors
    Column(
        modifier
            .padding(start = EdgeStart, top = StatsTop, bottom = StatsFoot)
            .statsWidth()
            .overFill(StatsRadius, hairline = true)
            .clip(StatsShape)
            .pointerInput(actions) { detectTapGestures { actions.controls.onToggleControls() } }
            .verticalScroll(scroll)
            .padding(start = StatsPadSide, end = StatsPadSide, top = StatsPadTop, bottom = StatsPadFoot)
            .testTag("player:stats")
    ) {
        BasicText(
            stringResource(R.string.player_stats).uppercase(Locale.ROOT),
            style = type.smallEyebrow,
            color = { colors.fgDim },
        )
        sections.forEachIndexed { index, section ->
            key(section.name) {
                Spacer(Modifier.height(if (index == 0) StatsLabelBelow else SectionAbove))
                BasicText(section.name.uppercase(Locale.ROOT), style = type.smallEyebrow, color = { colors.fgDim })
                Spacer(Modifier.height(SectionBelow))
                StatRows(section.rows)
            }
        }
    }
}

/**
 * [StatsWidth], or half the room right of the card's margin where that is less, so a narrow window keeps most of its
 * picture clear. Decided as it is laid out, from the room it is given.
 */
private fun Modifier.statsWidth(): Modifier = layout { measurable, constraints ->
    val room = if (constraints.hasBoundedWidth) constraints.maxWidth / 2 else Int.MAX_VALUE
    val width = min(StatsWidth.roundToPx(), room)
    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
}

@Composable
private fun StatRows(rows: ImmutableList<StatRow>) {
    val type = VelvetTheme.type
    val colors = VelvetTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(StatRowGap)) {
        rows.forEach { row ->
            key(row.label) {
                Row(horizontalArrangement = Arrangement.spacedBy(StatGap)) {
                    BasicText(row.label, Modifier.width(StatNameWidth), style = type.sub, color = { colors.fgDim })
                    BasicText(
                        row.value,
                        style = type.fileName,
                        color = { colors.onScrim },
                        overflow = TextOverflow.Ellipsis,
                        maxLines = row.maxLines,
                    )
                }
            }
        }
    }
}
