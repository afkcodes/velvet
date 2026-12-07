package codes.afk.velvet.feature.detail.ui.phone

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.focus.CardKind
import codes.afk.velvet.core.designsystem.hanji.ButtonKind
import codes.afk.velvet.core.designsystem.hanji.CircleButton
import codes.afk.velvet.core.designsystem.hanji.ProgressBar
import codes.afk.velvet.core.designsystem.hanji.SectionHeader
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.motion.PressScale
import codes.afk.velvet.core.designsystem.phone.MinimumTouchTarget
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.ui.PhoneArtTile
import codes.afk.velvet.core.ui.rememberArtwork
import codes.afk.velvet.feature.detail.EpisodeProgress
import codes.afk.velvet.feature.detail.EpisodeUi
import codes.afk.velvet.feature.detail.FactUi
import codes.afk.velvet.feature.detail.MoreUi
import codes.afk.velvet.feature.detail.R
import kotlinx.collections.immutable.ImmutableList

// `.pt-facts` and `.vv-facts`: 20 under the story, a hairline over them and under each, the label 92 wide and 12 from
// what it names, 11 over and under each line.
private val FactsTop = 20.dp
private val FactLabel = 92.dp
private val FactGap = 12.dp
private val FactPadding = 11.dp

// A section 30 under what is above it (`.pt-sec`), 20 in; a rail 14 under its heading, its tiles 12 apart.
internal val SectionTop = 30.dp
private val RailTop = 14.dp
private val RailGap = 12.dp

// An episode: a 140 x 79 still at Hanji's art radius, its words 12 to its right; a tick 20 across 6 in for one watched,
// the accent's bar 8 in for one under way; Sources a 36 dp circle with an 18 dp glyph, centred on the still, in a 48 dp
// target. Episodes stand 16 apart, 16 under their heading.
internal val EpisodeGap = 16.dp
private val EpisodesTop = 16.dp
private val StillWidth = 140.dp
private val StillHeight = 79.dp
private val StillToWords = 12.dp
private val TitleTop = 1.dp
private val NumberGap = 6.dp
private val MetaTop = 2.dp
private val StoryTop = 3.dp
private const val STORY_LINES = 2
private val BarInset = 8.dp
private val TickInset = 6.dp
private val Tick = 20.dp
private val TickGlyph = 12.dp
private val SourcesSize = 36.dp
private val SourcesGlyph = 18.dp
private val SourcesBleed = (MinimumTouchTarget - SourcesSize) / 2

/** `.vv-facts`: the people and the genres, a label and what it names on each line, hairlines between. */
@Composable
internal fun Facts(facts: ImmutableList<FactUi>, modifier: Modifier = Modifier) {
    if (facts.isEmpty()) return
    val colors = VelvetTheme.colors
    val type = VelvetTheme.type
    // The label's column grows with the font, so a larger font never breaks "Director" in two.
    val labelWidth = FactLabel * LocalDensity.current.fontScale.coerceAtLeast(1f)
    Column(modifier.fillMaxWidth().padding(start = PageSide, end = PageSide, top = FactsTop).testTag("detail:facts")) {
        facts.forEachIndexed { index, fact ->
            Row(
                Modifier.fillMaxWidth()
                    .then(if (index == 0) Modifier.hairlines(colors.line) else Modifier.hairlineUnder(colors.line))
                    .padding(vertical = FactPadding)
            ) {
                BasicText(
                    fact.label,
                    Modifier.width(labelWidth).alignByBaseline(),
                    style = type.factLabel,
                    color = {
                        colors.fgDim
                    },
                )
                Spacer(Modifier.width(FactGap))
                BasicText(
                    fact.value,
                    Modifier.weight(1f).alignByBaseline(),
                    style = type.factValue,
                    color = {
                        colors.fg
                    },
                )
            }
        }
    }
}

/** A hairline under what this draws, across it. */
private fun Modifier.hairlineUnder(color: Color): Modifier = drawBehind {
    val line = 1.dp.toPx()
    val y = size.height - line / 2f
    drawLine(color, Offset(0f, y), Offset(size.width, y), line)
}

/** The space between the heading and the first episode. */
@Composable internal fun EpisodesTopGap() = Spacer(Modifier.height(EpisodesTop))

/**
 * An episode: its still with a tick when watched and the accent's bar when under way, its number and title, the time
 * left or when it came out and how long it is ([notice], no add-on has it, in place of either), two lines of its story,
 * and its Sources at the end. A tap plays it, a long press raises its sources.
 */
@Composable
internal fun EpisodeRow(
    episode: EpisodeUi,
    notice: String?,
    onPlay: () -> Unit,
    onSources: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // The button's 48 dp target takes 6 dp each side of its 36 dp drawing out of the words' gap and the row's end.
    val bleed = if (episode.isOut) SourcesBleed else 0.dp
    val colors = VelvetTheme.colors
    Row(
        modifier
            .fillMaxWidth()
            .padding(start = PageSide, end = PageSide - bleed)
            .pressable(onPlay, scale = PressScale.TRACK, enabled = episode.isOut, onLongClick = onSources)
            .testTag("episode:${episode.videoId}")
    ) {
        EpisodeStill(episode)
        Spacer(Modifier.width(StillToWords))
        Column(Modifier.weight(1f).padding(top = TitleTop)) {
            EpisodeTitle(episode)
            EpisodeMeta(episode, notice, Modifier.padding(top = MetaTop))
            episode.overview?.let {
                BasicText(
                    it,
                    Modifier.padding(top = StoryTop),
                    style = VelvetTheme.type.sub,
                    color = { colors.fgDim },
                    maxLines = STORY_LINES,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        // Centred on the still's middle, whatever the words need beneath it; an episode not out has nothing.
        if (episode.isOut) {
            Spacer(Modifier.width(StillToWords - SourcesBleed))
            CircleButton(
                VelvetGlyph.Layers,
                stringResource(R.string.detail_episode_sources, episode.number),
                onSources,
                Modifier.padding(top = (StillHeight - MinimumTouchTarget) / 2)
                    .testTag("episode:sources:${episode.videoId}"),
                kind = ButtonKind.Secondary,
                diameter = SourcesSize,
                glyph = SourcesGlyph,
            )
        }
    }
}

@Composable
private fun EpisodeStill(episode: EpisodeUi) {
    val colors = VelvetTheme.colors
    Box(Modifier.size(StillWidth, StillHeight).clip(VelvetShapes.sm).background(colors.surface)) {
        episode.still?.let { still ->
            Image(
                rememberArtwork(still, StillWidth, StillHeight, arrives = true),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
        when (val progress = episode.progress) {
            is EpisodeProgress.InProgress ->
                ProgressBar(
                    { progress.fraction },
                    Modifier.align(Alignment.BottomCenter).padding(BarInset).fillMaxWidth(),
                    onPicture = true,
                )
            EpisodeProgress.Watched ->
                Box(
                    Modifier.align(Alignment.TopEnd).padding(TickInset).size(Tick).drawBehind {
                        drawCircle(colors.over)
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    VelvetIcon(VelvetGlyph.Check, null, Modifier.size(TickGlyph), tint = colors.onScrim)
                }
            EpisodeProgress.Unwatched -> Unit
        }
    }
}

@Composable
private fun EpisodeTitle(episode: EpisodeUi) {
    val colors = VelvetTheme.colors
    val type = VelvetTheme.type
    Row(verticalAlignment = Alignment.CenterVertically) {
        BasicText(episode.number.toString(), style = type.number, color = { colors.fgDim })
        Spacer(Modifier.width(NumberGap))
        BasicText(
            episode.title,
            style = type.cardTitle,
            color = { colors.fg },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun EpisodeMeta(episode: EpisodeUi, notice: String?, modifier: Modifier = Modifier) {
    val colors = VelvetTheme.colors
    val type = VelvetTheme.type.sub
    val left = (episode.progress as? EpisodeProgress.InProgress)?.timeLeft
    when {
        notice != null -> BasicText(notice, modifier, style = type, color = { colors.fgDim }, maxLines = 1)
        left != null ->
            BasicText(left, modifier, style = type.copy(fontWeight = FontWeight.SemiBold), color = { colors.fg })
        else ->
            episode.meta?.let {
                BasicText(
                    it,
                    modifier,
                    style = type,
                    color = { colors.fgDim },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
    }
}

/**
 * "More like this": the genre's tiles (Home's, as they are), in a row that scrolls sideways; "See all" ([onSeeAll])
 * when the app has the page.
 */
@Composable
internal fun MoreRail(
    more: MoreUi,
    onOpen: (MetaPreview) -> Unit,
    onSeeAll: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth()) {
        SectionHeader(
            more.heading,
            Modifier.padding(start = PageSide, end = PageSide, top = SectionTop),
            action = stringResource(R.string.detail_see_all).takeIf { onSeeAll != null },
            onAction = { onSeeAll?.invoke() },
        )
        LazyRow(
            Modifier.padding(top = RailTop).testTag("detail:more"),
            contentPadding = PaddingValues(horizontal = PageSide),
            horizontalArrangement = Arrangement.spacedBy(RailGap),
        ) {
            items(more.titles, key = { it.id }, contentType = { CardKind.Poster }) { title ->
                PhoneArtTile(title, onClick = { onOpen(title) })
            }
        }
    }
}
