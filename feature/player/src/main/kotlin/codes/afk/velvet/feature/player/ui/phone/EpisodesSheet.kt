package codes.afk.velvet.feature.player.ui.phone

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.icon.RemixIcon
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.phone.GlassSegments
import codes.afk.velvet.core.designsystem.phone.Segment
import codes.afk.velvet.core.designsystem.phone.SegmentsSurface
import codes.afk.velvet.core.designsystem.phone.rowPress
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.ui.rememberArtwork
import codes.afk.velvet.feature.player.EpisodeRowUi
import codes.afk.velvet.feature.player.EpisodeState
import codes.afk.velvet.feature.player.EpisodesUi
import codes.afk.velvet.feature.player.PlayerActions
import codes.afk.velvet.feature.player.R
import kotlinx.collections.immutable.toImmutableList

// `.seasons`: 12 under the heading.
private val SeasonsAbove = 12.dp

// `.elist`: 10 under the seasons, rows 4 apart, fading out over its last fifth.
private val ListAbove = 10.dp
private val RowGap = 4.dp
private const val SOLID_TO = .8f

// `.erow`: padding 7 by 8, radius 14, 12 between the still and the words; the one playing lit with a hairline.
private val RowPadV = 7.dp
private val RowPadH = 8.dp
private val RowShape = RoundedCornerShape(14.dp)
private val RowGapInside = 12.dp
private val RowOn = VelvetColors.chrome.copy(alpha = .08f)
private val RowOnLine = VelvetColors.chrome.copy(alpha = .07f)

// `.im`: 112 x 63, radius 8; its progress 6 in from three sides, 3 tall; the watched tick 18, 5 in.
private val StillWidth = 112.dp
private val StillHeight = 63.dp
private val StillEdge = Color.White.copy(alpha = .1f)
private val BarInset = 6.dp
private val BarHeight = 3.dp
private val BarTrack = VelvetColors.fg.copy(alpha = .3f)
private val TickSize = 18.dp
private val TickInset = 5.dp
private const val WATCHED_ALPHA = .5f
private val NumberGap = 6.dp
private val MetaAbove = 2.dp

/**
 * Episodes in the player (the mock's `pl-episodes`): the seasons in a capsule, then the season's episodes as on the
 * title page, the one playing lit with how much is left, the watched ones dimmed and ticked. Choosing one plays it.
 */
@Composable
internal fun ColumnScope.EpisodesPanel(episodes: EpisodesUi, actions: PlayerActions) {
    PanelHeading(stringResource(R.string.player_episodes), actions)
    if (episodes.seasons.size > 1) {
        Spacer(Modifier.height(SeasonsAbove))
        Seasons(episodes, actions)
    }
    Spacer(Modifier.height(ListAbove))
    val playing = episodes.rows.indexOfFirst { it.state == EpisodeState.Playing }
    val list = rememberLazyListState(initialFirstVisibleItemIndex = (playing - 2).coerceAtLeast(0))
    LazyColumn(
        Modifier.weight(1f).fillMaxWidth().fadeAtFoot().testTag("player:episodes"),
        list,
        contentPadding = PaddingValues(bottom = RowGap),
        verticalArrangement = Arrangement.spacedBy(RowGap),
    ) {
        items(episodes.rows, key = { it.videoId }, contentType = { "episode" }) { row ->
            EpisodeRow(row) { actions.moments.onPlayEpisode(row.videoId) }
        }
    }
}

@Composable
private fun Seasons(episodes: EpisodesUi, actions: PlayerActions) {
    val segments = episodes.seasons.map { Segment(it.toString(), stringResource(R.string.player_season, it)) }
    // Inside the panel, whose own glass is between it and the film: a quiet fill on that glass. Five seasons and more
    // are the seasons' picker.
    GlassSegments(
        segments.toImmutableList(),
        episodes.season.toString(),
        { actions.moments.onSelectSeason(it.toInt()) },
        SegmentsSurface.OnGlass,
        stringResource(R.string.player_seasons),
    )
}

/** `mask-image: linear-gradient(to bottom, #000 80%, transparent)`. */
private fun Modifier.fadeAtFoot(): Modifier = graphicsLayer {
    compositingStrategy = CompositingStrategy.Offscreen
}
    .drawWithCache {
        val mask = Brush.verticalGradient(SOLID_TO to Color.Black, 1f to Color.Transparent)
        onDrawWithContent {
            drawContent()
            drawRect(mask, blendMode = BlendMode.DstIn)
        }
    }

@Composable
private fun EpisodeRow(row: EpisodeRowUi, onClick: () -> Unit) {
    val typography = VelvetTheme.typography.player
    val on = row.state == EpisodeState.Playing
    Row(
        Modifier.fillMaxWidth()
            .rowPress(onClick, contentDescription = row.title, contentInset = RowPadH)
            .then(if (on) Modifier.background(RowOn, RowShape).border(1.dp, RowOnLine, RowShape) else Modifier)
            .padding(horizontal = RowPadH, vertical = RowPadV)
            .testTag("player:episode-${row.videoId}"),
        horizontalArrangement = Arrangement.spacedBy(RowGapInside),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EpisodeStill(row)
        Column(Modifier.weight(1f)) {
            Row {
                row.number?.let {
                    BasicText(it.toString(), style = typography.episodeNumber)
                    Spacer(Modifier.width(NumberGap))
                }
                BasicText(row.title, style = typography.episodeTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            row.meta?.let {
                Spacer(Modifier.height(MetaAbove))
                BasicText(it, style = if (on) typography.episodeMetaOn else typography.episodeMeta, maxLines = 1)
            }
        }
    }
}

@Composable
private fun EpisodeStill(row: EpisodeRowUi) {
    val watched = row.state == EpisodeState.Watched
    Box(
        Modifier.size(StillWidth, StillHeight)
            .clip(VelvetShapes.art)
            .background(VelvetColors.card)
            .border(.5.dp, StillEdge, VelvetShapes.art)
    ) {
        Image(
            rememberArtwork(row.thumbnail, StillWidth, StillHeight, arrives = true),
            null,
            Modifier.fillMaxSize().alpha(if (watched) WATCHED_ALPHA else 1f),
            contentScale = ContentScale.Crop,
        )
        if (row.state == EpisodeState.Playing || row.state == EpisodeState.InProgress) {
            Box(
                Modifier.align(Alignment.BottomCenter)
                    .padding(BarInset)
                    .fillMaxWidth()
                    .height(BarHeight)
                    .progress(row.fraction)
            )
        }
        if (watched) {
            VelvetIcon(
                RemixIcon.Watched,
                null,
                Modifier.align(Alignment.TopEnd).padding(TickInset).size(TickSize),
                active = true,
                tint = VelvetColors.fg,
            )
        }
    }
}

private fun Modifier.progress(fraction: Float): Modifier = drawWithContent {
    val corner = CornerRadius(size.height / 2f)
    drawRoundRect(BarTrack, cornerRadius = corner)
    drawRoundRect(VelvetColors.fg, Offset.Zero, Size(size.width * fraction.coerceIn(0f, 1f), size.height), corner)
}
