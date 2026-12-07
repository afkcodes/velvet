package codes.afk.velvet.feature.detail.ui.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.SectionHeader
import codes.afk.velvet.core.designsystem.focus.CardKind
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.TvCard
import codes.afk.velvet.core.designsystem.tv.TvCardRow
import codes.afk.velvet.core.designsystem.tv.TvLiftSurface
import codes.afk.velvet.core.designsystem.tv.tvWidth
import codes.afk.velvet.core.ui.TvPosterCard
import codes.afk.velvet.core.ui.rememberArtwork
import codes.afk.velvet.core.ui.rememberHaloArt
import codes.afk.velvet.feature.detail.DetailActions
import codes.afk.velvet.feature.detail.EpisodeProgress
import codes.afk.velvet.feature.detail.EpisodeUi
import codes.afk.velvet.feature.detail.EpisodesUi
import codes.afk.velvet.feature.detail.MoreUi
import codes.afk.velvet.feature.detail.R

// The TV mock's `.eph` and `.ep`: the heading and the seasons 16 apart; a still's bar 10 in, its check 7 in.
private val HeadingGap = 16.dp
private val SegmentHeight = 28.dp
private val SegmentSide = 13.dp
private val SegmentGap = 4.dp
private val BarInset = 10.dp
private val BarHeight = 3.dp
private val SeenInset = 7.dp
private val Seen = 20.dp
private val CaptionTop = 8.dp
private val NumberGap = 5.dp

/**
 * "Episodes", the seasons as pills that take focus, and the season's episodes in a row of stills: OK plays one with its
 * best release, a long press of OK asks for its sources ([onSources]). [focus] enters the row on the episode it last
 * had focus on.
 */
@Composable
internal fun TvEpisodes(
    episodes: EpisodesUi,
    actions: DetailActions,
    focus: FocusRequester,
    onSources: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    TvCardRow(
        count = episodes.episodes.size,
        key = { episodes.episodes[it].videoId },
        modifier = modifier.testTag("row:episodes"),
        kind = CardKind.Wide,
        focusRequester = focus,
        heading = {
            Row(
                Modifier.padding(horizontal = VelvetSpacing.tvEdge),
                horizontalArrangement = Arrangement.spacedBy(HeadingGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(stringResource(R.string.detail_episodes), style = VelvetTheme.typography.sectionTitle)
                if (episodes.seasons.size > 1) TvSeasons(episodes, actions)
            }
        },
    ) { index ->
        val episode = episodes.episodes[index]
        TvEpisodeCard(
            episode,
            onClick = { actions.onPlayEpisode(episode.videoId) },
            onLongClick = {
                onSources(episode.videoId)
            },
        )
    }
}

@Composable
private fun TvSeasons(episodes: EpisodesUi, actions: DetailActions) {
    Row(horizontalArrangement = Arrangement.spacedBy(SegmentGap)) {
        episodes.seasons.forEach { season ->
            val chosen = season.number == episodes.season
            TvLiftSurface(
                onClick = { actions.onSeason(season.number) },
                shape = VelvetShapes.pill,
                modifier = Modifier.testTag("segment:${season.number}"),
            ) {
                val label = VelvetTheme.typography.segment
                Box(
                    Modifier.then(
                            if (chosen) Modifier.background(VelvetColors.chromeOn, VelvetShapes.pill) else Modifier
                        )
                        .height(SegmentHeight)
                        .padding(horizontal = SegmentSide),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(
                        season.label,
                        style =
                            if (chosen) label.copy(color = VelvetColors.chrome, fontWeight = FontWeight.SemiBold)
                            else label,
                    )
                }
            }
        }
    }
}

/** A still with a bar for an episode under way and a check for one watched, its number and title under it. */
@Composable
private fun TvEpisodeCard(episode: EpisodeUi, onClick: () -> Unit, onLongClick: () -> Unit) {
    val width = CardKind.Wide.tvWidth
    val watched = episode.progress == EpisodeProgress.Watched
    TvCard(
        artwork = rememberArtwork(episode.still, width, width / CardKind.Wide.aspectRatio),
        contentDescription = episode.title,
        onClick = onClick,
        modifier = Modifier.testTag("episode:${episode.videoId}"),
        onLongClick = onLongClick,
        kind = CardKind.Wide,
        halo = rememberHaloArt(episode.still),
        label = {
            Row(Modifier.padding(top = CaptionTop)) {
                val type = VelvetTheme.typography.episodeTitle
                BasicText(episode.number.toString(), style = type.copy(color = VelvetColors.fg3))
                Spacer(Modifier.width(NumberGap))
                BasicText(episode.title, style = type, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
    ) {
        if (watched) {
            Box(Modifier.matchParentSize().background(VelvetColors.overArt))
            VelvetIcon(VelvetGlyph.Watched, null, Modifier.align(Alignment.TopEnd).padding(SeenInset).size(Seen))
        }
        (episode.progress as? EpisodeProgress.InProgress)?.let { going ->
            Box(
                Modifier.align(Alignment.BottomCenter)
                    .padding(BarInset)
                    .fillMaxWidth()
                    .height(BarHeight)
                    .clip(VelvetShapes.pill)
                    .background(VelvetColors.track)
            ) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(going.fraction.coerceIn(0f, 1f)).background(VelvetColors.fg))
            }
        }
    }
}

/** "More Drama" on TV: the genre's posters in a row. */
@Composable
internal fun TvMoreRow(more: MoreUi, actions: DetailActions, modifier: Modifier = Modifier) {
    TvCardRow(
        count = more.titles.size,
        key = { more.titles[it].id },
        modifier = modifier.testTag("row:more"),
        heading = { SectionHeader(more.heading, Modifier.padding(horizontal = VelvetSpacing.tvEdge)) },
    ) { index ->
        val title = more.titles[index]
        TvPosterCard(title, onClick = { actions.onOpenTitle(title) })
    }
}
