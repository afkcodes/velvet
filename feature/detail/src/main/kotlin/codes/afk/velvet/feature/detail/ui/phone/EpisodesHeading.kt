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
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.phone.GlassSegments
import codes.afk.velvet.core.designsystem.phone.Segment
import codes.afk.velvet.core.designsystem.phone.SegmentsSurface
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.detail.DetailActions
import codes.afk.velvet.feature.detail.EpisodesUi
import codes.afk.velvet.feature.detail.R
import kotlinx.collections.immutable.toImmutableList

/** The least space between "Episodes" and the seasons beside it. */
private val SeasonsGap = 12.dp

/**
 * The episodes' heading: "Episodes", and the seasons at the right in a small piece of frost over the page when there
 * are several. The heading keeps its width and the seasons have the rest: up to three are segments there, more (or a
 * font too large for them) are the seasons' picker, "Season 2 ⌄", whose sheet says what each season holds.
 */
@Composable
internal fun EpisodesHeading(
    episodes: EpisodesUi,
    actions: DetailActions,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth().padding(start = SectionSide, end = SectionSide, top = SectionTop),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        BasicText(stringResource(R.string.detail_episodes), style = VelvetTheme.typography.sectionTitle)
        if (episodes.seasons.size > 1) {
            val resources = LocalResources.current
            val seasons =
                remember(episodes.seasons, resources) {
                    episodes.seasons
                        .map {
                            val plural = R.plurals.detail_season_episodes
                            Segment(
                                it.number.toString(),
                                it.label,
                                detail = resources.getQuantityString(plural, it.episodes, it.episodes),
                            )
                        }
                        .toImmutableList()
                }
            GlassSegments(
                seasons,
                selected = episodes.season.toString(),
                onSelect = { actions.onSeason(it.toInt()) },
                surface = SegmentsSurface.OnPage(backdrop),
                title = stringResource(R.string.detail_seasons),
                modifier = Modifier.padding(start = SeasonsGap).weight(1f, fill = false).testTag("detail:seasons"),
            )
        }
    }
}
