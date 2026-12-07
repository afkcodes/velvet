package codes.afk.velvet.feature.detail.ui.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.focus.CardKind
import codes.afk.velvet.core.designsystem.focus.TvCardScope
import codes.afk.velvet.core.designsystem.hanji.ProgressBar
import codes.afk.velvet.core.designsystem.hanji.SectionHeader
import codes.afk.velvet.core.designsystem.hanji.SegmentsSize
import codes.afk.velvet.core.designsystem.hanji.TvSegmentedChoice
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.theme.VelvetRadius
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.TvCard
import codes.afk.velvet.core.designsystem.tv.TvCardRow
import codes.afk.velvet.core.designsystem.tv.tvWidth
import codes.afk.velvet.core.ui.TvPosterCard
import codes.afk.velvet.core.ui.rememberCardArtwork
import codes.afk.velvet.core.ui.rememberHaloArt
import codes.afk.velvet.feature.detail.DetailActions
import codes.afk.velvet.feature.detail.EpisodeProgress
import codes.afk.velvet.feature.detail.EpisodeUi
import codes.afk.velvet.feature.detail.EpisodesUi
import codes.afk.velvet.feature.detail.MoreUi
import codes.afk.velvet.feature.detail.R
import kotlinx.collections.immutable.toImmutableList

// The TV series mock's `.ts-head` and `.ep`: "Episodes" and the seasons 20 apart; a still's tick 24 across, 8 in; its
// bar 10 in from the sides and foot over a foot shade of 45 %; the caption 9 under the still, the number 6 before the
// title.
private val HeadGap = 20.dp
private val Tick = 24.dp
private val TickGlyph = 14.dp
private val TickInset = 8.dp
private val BarInset = 10.dp
private const val FOOT_SHADE = .45f
private const val FOOT_SHADE_ALPHA = .72f
private val CaptionTop = 9.dp
private val NumberGap = 6.dp
private const val WATCHED = "Watched"

/**
 * "Episodes", the seasons as Hanji's segmented choice (the one shown on the accent's tint), and the season's episodes
 * in a row of 16:9 stills: OK plays one with its best release, a long press of OK asks for its sources ([onSources]).
 * [focus] enters the row on the episode it last had focus on.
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
        heading = { EpisodesHead(episodes, actions) },
    ) { index ->
        val episode = episodes.episodes[index]
        TvEpisodeCard(
            episode,
            onClick = { actions.onPlayEpisode(episode.videoId) },
            onLongClick = { onSources(episode.videoId) },
        )
    }
}

@Composable
private fun EpisodesHead(episodes: EpisodesUi, actions: DetailActions) {
    val colors = VelvetTheme.colors
    Row(
        Modifier.padding(horizontal = VelvetSpacing.tvEdge),
        horizontalArrangement = Arrangement.spacedBy(HeadGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(stringResource(R.string.detail_episodes), style = VelvetTheme.type.heading, color = { colors.fg })
        if (episodes.seasons.size > 1) {
            val seasons = episodes.seasons
            val labels = remember(seasons) { seasons.map { it.label }.toImmutableList() }
            TvSegmentedChoice(
                labels,
                chosen = seasons.indexOfFirst { it.number == episodes.season }.coerceAtLeast(0),
                onChoose = { actions.onSeason(seasons[it].number) },
                modifier = Modifier.testTag("detail:seasons"),
                size = SegmentsSize.Small,
            )
        }
    }
}

/**
 * `.ep`: a still with a tick for an episode watched and the accent's bar for the one under way, its number and title
 * under it and when it came out; the one under way in the ink, the others dim.
 */
@Composable
private fun TvEpisodeCard(episode: EpisodeUi, onClick: () -> Unit, onLongClick: () -> Unit) {
    val width = CardKind.Wide.tvWidth
    TvCard(
        artwork = rememberCardArtwork(episode.still, width, width / CardKind.Wide.aspectRatio),
        contentDescription = episode.title,
        onClick = onClick,
        modifier = Modifier.testTag("episode:${episode.videoId}"),
        onLongClick = onLongClick,
        kind = CardKind.Wide,
        halo = rememberHaloArt(episode.still),
        label = { EpisodeCaption(episode, this) },
    ) {
        when (val progress = episode.progress) {
            EpisodeProgress.Watched -> WatchedTick(Modifier.align(Alignment.TopEnd))
            is EpisodeProgress.InProgress -> {
                Spacer(Modifier.matchParentSize().footShade())
                ProgressBar(
                    { progress.fraction },
                    Modifier.align(Alignment.BottomCenter).padding(BarInset).fillMaxWidth(),
                    onPicture = true,
                )
            }
            EpisodeProgress.Unwatched -> Unit
        }
    }
}

/** `.watched`: a 24 dp circle of the dark controls carry over a picture, with the check. */
@Composable
private fun WatchedTick(modifier: Modifier = Modifier) {
    val colors = VelvetTheme.colors
    Box(
        modifier.padding(TickInset).size(Tick).drawBehind { drawCircle(colors.over) },
        contentAlignment = Alignment.Center,
    ) {
        VelvetIcon(VelvetGlyph.Check, null, Modifier.size(TickGlyph), tint = colors.onScrim)
    }
}

/**
 * `.vv-scrim-foot` under the bar: black from 72 % at the foot to clear, over the lowest 45 % of the still, its lower
 * corners rounded as the art's (a TV card draws no clip).
 */
private fun Modifier.footShade(): Modifier = drawWithCache {
    val top = size.height * (1f - FOOT_SHADE)
    val brush =
        Brush.verticalGradient(
            listOf(Color.Transparent, Color.Black.copy(alpha = FOOT_SHADE_ALPHA)),
            startY = top,
            endY = size.height,
        )
    val corner = CornerRadius(VelvetRadius.sm.toPx())
    val foot =
        Path().apply {
            addRoundRect(
                RoundRect(
                    0f,
                    top,
                    size.width,
                    size.height,
                    bottomRightCornerRadius = corner,
                    bottomLeftCornerRadius = corner,
                )
            )
        }
    onDrawBehind { drawPath(foot, brush) }
}

/**
 * "4 Twice Born" and "38 min left · 9 Dec 2024" (`.name`, `.sub`): the one under way in the ink, the others dim; the
 * title turns the exact accent while its [card] has focus.
 */
@Composable
private fun EpisodeCaption(episode: EpisodeUi, card: TvCardScope) {
    val colors = VelvetTheme.colors
    val type = VelvetTheme.type
    val going = episode.progress as? EpisodeProgress.InProgress
    val ink = if (going != null) colors.fg else colors.fgDim
    val name = remember(card, ink) { card.nameInk(ink) }
    Column(Modifier.padding(top = CaptionTop)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicText(episode.number.toString(), style = type.number, color = { colors.fgDim })
            Spacer(Modifier.width(NumberGap))
            BasicText(
                episode.title,
                style = type.cardTitle,
                color = name,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        episodeSub(episode)?.let { BasicText(it, style = type.sub, color = { ink }, maxLines = 1) }
    }
}

/** What a TV episode card says under its title: "Watched · 18 Nov 2024", "38 min left · 9 Dec 2024", "16 Dec 2024". */
private fun episodeSub(episode: EpisodeUi): String? {
    val first =
        when (val progress = episode.progress) {
            EpisodeProgress.Watched -> WATCHED
            is EpisodeProgress.InProgress -> progress.timeLeft
            EpisodeProgress.Unwatched -> null
        }
    return listOfNotNull(first, episode.aired ?: episode.meta).joinToString(" · ").ifEmpty { null }
}

/** "More Drama" on TV: the genre's posters in a row (Home's cards, as they are). */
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
