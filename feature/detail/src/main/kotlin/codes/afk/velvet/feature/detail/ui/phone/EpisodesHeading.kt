package codes.afk.velvet.feature.detail.ui.phone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import codes.afk.velvet.core.designsystem.hanji.PickerSheet
import codes.afk.velvet.core.designsystem.hanji.SegmentedChoice
import codes.afk.velvet.core.designsystem.hanji.SegmentsSize
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.detail.DetailActions
import codes.afk.velvet.feature.detail.EpisodesUi
import codes.afk.velvet.feature.detail.R
import kotlinx.collections.immutable.toImmutableList

/**
 * The episodes' heading: "Episodes", and at the right the seasons when there are several: Hanji's small segmented
 * choice, the one shown on the accent's tint, where they fit beside the heading; where they do not, the seasons'
 * picker, which raises every season on the sheet, what each holds at its end.
 */
@Composable
internal fun EpisodesHeading(episodes: EpisodesUi, actions: DetailActions, modifier: Modifier = Modifier) {
    val colors = VelvetTheme.colors
    Row(
        modifier.fillMaxWidth().padding(start = PageSide, end = PageSide, top = SectionTop),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(stringResource(R.string.detail_episodes), style = VelvetTheme.type.heading, color = { colors.fg })
        if (episodes.seasons.size > 1) Seasons(episodes, actions)
    }
}

@Composable
private fun Seasons(episodes: EpisodesUi, actions: DetailActions) {
    val seasons = episodes.seasons
    val resources = LocalResources.current
    val title = stringResource(R.string.detail_seasons)
    val labels = remember(seasons) { seasons.map { it.label }.toImmutableList() }
    val picker =
        remember(seasons, title, resources) {
            val details = seasons.map {
                resources.getQuantityString(R.plurals.detail_season_episodes, it.episodes, it.episodes)
            }
            PickerSheet(title, details.toImmutableList())
        }
    SegmentedChoice(
        labels,
        chosen = seasons.indexOfFirst { it.number == episodes.season }.coerceAtLeast(0),
        onChoose = { actions.onSeason(seasons[it].number) },
        modifier = Modifier.testTag("detail:seasons"),
        size = SegmentsSize.Small,
        orPicker = picker,
    )
}
