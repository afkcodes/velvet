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
import codes.afk.velvet.core.designsystem.component.LocalSheet
import codes.afk.velvet.core.designsystem.component.SheetChoice
import codes.afk.velvet.core.designsystem.component.SheetChoices
import codes.afk.velvet.core.designsystem.component.SheetContent
import codes.afk.velvet.core.designsystem.component.SheetTitle
import codes.afk.velvet.core.designsystem.hanji.ButtonKind
import codes.afk.velvet.core.designsystem.hanji.ButtonSize
import codes.afk.velvet.core.designsystem.hanji.PillButton
import codes.afk.velvet.core.designsystem.hanji.SegmentedChoice
import codes.afk.velvet.core.designsystem.hanji.SegmentsSize
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.detail.DetailActions
import codes.afk.velvet.feature.detail.EpisodesUi
import codes.afk.velvet.feature.detail.R
import kotlinx.collections.immutable.toImmutableList

/** Up to this many seasons are segments beside "Episodes"; more are a picker that raises them on the sheet. */
private const val SEGMENTS = 3

/** What the seasons' sheet is about. */
private const val SEASONS_SHEET = "seasons"

/**
 * The episodes' heading: "Episodes", and at the right the seasons when there are several: Hanji's small segmented
 * choice, the one shown on the accent's tint, for up to three; for more, a pill with the one shown that raises every
 * season on the sheet, what each holds at its end.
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
        when {
            episodes.seasons.size <= 1 -> Unit
            episodes.seasons.size <= SEGMENTS -> SeasonSegments(episodes, actions)
            else -> SeasonPicker(episodes, actions)
        }
    }
}

@Composable
private fun SeasonSegments(episodes: EpisodesUi, actions: DetailActions) {
    val seasons = episodes.seasons
    val labels = remember(seasons) { seasons.map { it.label }.toImmutableList() }
    SegmentedChoice(
        labels,
        chosen = seasons.indexOfFirst { it.number == episodes.season }.coerceAtLeast(0),
        onChoose = { actions.onSeason(seasons[it].number) },
        modifier = Modifier.testTag("detail:seasons"),
        size = SegmentsSize.Small,
    )
}

/** The season shown in a pill; a tap raises every season on the sheet, the one shown ticked. */
@Composable
private fun SeasonPicker(episodes: EpisodesUi, actions: DetailActions) {
    val sheet = LocalSheet.current
    val resources = LocalResources.current
    val title = stringResource(R.string.detail_seasons)
    val shown = episodes.seasons.firstOrNull { it.number == episodes.season }?.label.orEmpty()
    PillButton(
        shown,
        onClick = {
            val choices =
                episodes.seasons
                    .map { season ->
                        SheetChoice(
                            season.label,
                            onClick = { actions.onSeason(season.number) },
                            selected = season.number == episodes.season,
                            value =
                                resources.getQuantityString(
                                    R.plurals.detail_season_episodes,
                                    season.episodes,
                                    season.episodes,
                                ),
                        )
                    }
                    .toImmutableList()
            sheet?.show(
                SheetContent(head = { SheetTitle(title) }, body = { SheetChoices(choices) }, tag = SEASONS_SHEET)
            )
        },
        modifier = Modifier.testTag("detail:seasons"),
        kind = ButtonKind.Secondary,
        size = ButtonSize.Small,
        icon = VelvetGlyph.ChevronDown,
    )
}
