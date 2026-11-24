package codes.afk.velvet.feature.detail.ui.phone

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.SectionHeader
import codes.afk.velvet.core.designsystem.component.SectionHeadingLine
import codes.afk.velvet.core.designsystem.focus.CardKind
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.icon.RemixIcon
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.motion.PressScale
import codes.afk.velvet.core.designsystem.phone.GlassCircleButton
import codes.afk.velvet.core.designsystem.phone.MinimumTouchTarget
import codes.afk.velvet.core.designsystem.phone.phoneCardHeight
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.theme.mockHeight
import codes.afk.velvet.core.ui.ArtworkDecoding
import codes.afk.velvet.core.ui.PhoneArtTile
import codes.afk.velvet.core.ui.rememberArtwork
import codes.afk.velvet.feature.detail.AboutUi
import codes.afk.velvet.feature.detail.DetailActions
import codes.afk.velvet.feature.detail.EpisodeProgress
import codes.afk.velvet.feature.detail.EpisodeUi
import codes.afk.velvet.feature.detail.MoreUi
import codes.afk.velvet.feature.detail.R

// `.about`: 18 under the hero, 20 to the sides; the story clamped to three lines, "More" 4 under it, the facts 16
// under.
private val AboutTop = 18.dp
private val AboutSide = 20.dp
private const val OVERVIEW_LINES = 3
private val MoreGap = 4.dp
private val FactsTop = 16.dp
private val FactGap = 7.dp
private val FactLabel = 72.dp
private val FactLabelGap = 12.dp

// `.sec` and `.eps`: a section 32 under the last, 16 to the sides; the episodes 16 under it, 16 apart.
internal val SectionTop = 32.dp
internal val SectionSide = 16.dp
private val EpisodesTop = 16.dp
internal val EpisodeGap = 16.dp
private val StillWidth = 140.dp
private val StillHeight = 79.dp
private val StillToWords = 12.dp
private val TitleTop = 1.dp
private val NumberGap = 6.dp
private val MetaTop = 2.dp
private val StoryTop = 3.dp
private const val STORY_LINES = 2
private val BarInset = 8.dp
private val BarHeight = 3.dp
private val SeenInset = 6.dp
private val Seen = 20.dp
private const val WATCHED_STILL = .5f
// `.ep .epsrc`: 36 across with an 18 glyph, centred on the 79 dp still, in a 48 dp target.
private val SourcesSize = 36.dp
private val SourcesGlyph = 18.dp
private val SourcesBleed = (MinimumTouchTarget - SourcesSize) / 2
private val RailTop = 14.dp
private val RailGap = 12.dp

/** `.about`: the story, "More" to read all of it, and the facts in two columns. */
@Composable
internal fun About(about: AboutUi, modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    var clamped by rememberSaveable { mutableStateOf(false) }
    Column(modifier.fillMaxWidth().padding(start = AboutSide, end = AboutSide, top = AboutTop)) {
        about.overview?.let { story ->
            BasicText(
                story,
                Modifier.testTag("detail:overview"),
                style = VelvetTheme.typography.overview,
                maxLines = if (open) Int.MAX_VALUE else OVERVIEW_LINES,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { if (!open) clamped = it.hasVisualOverflow },
            )
            if (clamped) {
                BasicText(
                    stringResource(if (open) R.string.detail_read_less else R.string.detail_read_more),
                    Modifier.padding(top = MoreGap).pressable({ open = !open }).testTag("btn:read"),
                    style = VelvetTheme.typography.link,
                )
            }
        }
        if (about.facts.isNotEmpty()) {
            // The label's column grows with the font, so a larger font never breaks "Director" in two.
            val labelWidth = FactLabel * LocalDensity.current.fontScale.coerceAtLeast(1f)
            Column(Modifier.padding(top = FactsTop), verticalArrangement = Arrangement.spacedBy(FactGap)) {
                about.facts.forEach { fact ->
                    Row {
                        BasicText(fact.label, Modifier.width(labelWidth), style = VelvetTheme.typography.factLabel)
                        Spacer(Modifier.width(FactLabelGap))
                        BasicText(fact.value, Modifier.weight(1f), style = VelvetTheme.typography.factValue)
                    }
                }
            }
        }
    }
}

/** The space between the heading and the first episode. */
@Composable internal fun EpisodesTopGap() = Spacer(Modifier.height(EpisodesTop))

/**
 * `.ep`: an episode as Uta's track rows, a still instead of a sleeve. Watched: the still at half and a check; under
 * way: a bar on the still and the time left in place of its date; [notice] (no add-on has it) in place of either.
 */
@Composable
internal fun EpisodeRow(
    episode: EpisodeUi,
    notice: String?,
    stage: Backdrop?,
    onPlay: () -> Unit,
    onSources: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // The button's 48 dp target takes 6 dp each side of its 36 dp drawing out of the words' gap and the row's end.
    val bleed = if (episode.isOut) SourcesBleed else 0.dp
    Row(
        modifier
            .fillMaxWidth()
            .padding(start = SectionSide, end = SectionSide - bleed)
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
                    style = VelvetTheme.typography.episodeOverview,
                    maxLines = STORY_LINES,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        // `.epsrc`: centred on the still's middle, whatever the words need beneath it; an episode not out has nothing.
        if (episode.isOut) {
            Spacer(Modifier.width(StillToWords - SourcesBleed))
            GlassCircleButton(
                RemixIcon.Layers,
                stringResource(R.string.detail_episode_sources, episode.number),
                onSources,
                stage,
                Modifier.padding(top = (StillHeight - MinimumTouchTarget) / 2)
                    .testTag("episode:sources:${episode.videoId}"),
                diameter = SourcesSize,
                glyph = SourcesGlyph,
                touchTarget = MinimumTouchTarget,
            )
        }
    }
}

@Composable
private fun EpisodeStill(episode: EpisodeUi) {
    Box(Modifier.size(StillWidth, StillHeight).clip(VelvetShapes.art).background(VelvetColors.card)) {
        val watched = episode.progress == EpisodeProgress.Watched
        episode.still?.let { still ->
            Image(
                rememberArtwork(still, StillWidth, StillHeight, ArtworkDecoding.Backdrop, arrives = true),
                contentDescription = null,
                modifier = Modifier.fillMaxSize().alpha(if (watched) WATCHED_STILL else 1f),
                contentScale = ContentScale.Crop,
            )
        }
        (episode.progress as? EpisodeProgress.InProgress)?.let {
            StillBar(it.fraction, Modifier.align(Alignment.BottomCenter))
        }
        if (watched) {
            VelvetIcon(
                RemixIcon.Watched,
                null,
                Modifier.align(Alignment.TopEnd).padding(SeenInset).size(Seen),
                tint = VelvetColors.fg,
            )
        }
    }
}

@Composable
private fun StillBar(fraction: Float, modifier: Modifier = Modifier) {
    Box(
        modifier
            .padding(BarInset)
            .fillMaxWidth()
            .height(BarHeight)
            .clip(VelvetShapes.pill)
            .background(VelvetColors.track)
    ) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(fraction.coerceIn(0f, 1f)).background(VelvetColors.fg))
    }
}

@Composable
private fun EpisodeTitle(episode: EpisodeUi) {
    val number = VelvetColors.fg3
    Row {
        BasicText(episode.number.toString(), style = VelvetTheme.typography.episodeTitle.copy(color = number))
        Spacer(Modifier.width(NumberGap))
        BasicText(
            episode.title,
            style = VelvetTheme.typography.episodeTitle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun EpisodeMeta(episode: EpisodeUi, notice: String?, modifier: Modifier = Modifier) {
    val meta = VelvetTheme.typography.meta
    val left = (episode.progress as? EpisodeProgress.InProgress)?.timeLeft
    val text =
        when {
            notice != null -> buildAnnotatedString { append(notice) }
            left != null ->
                buildAnnotatedString {
                    withStyle(SpanStyle(color = VelvetColors.fg, fontWeight = FontWeight.SemiBold)) { append(left) }
                }
            else -> buildAnnotatedString { append(episode.meta.orEmpty()) }
        }
    if (text.isNotEmpty()) BasicText(text, modifier, style = meta, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/** "More Drama": the posters of the genre, in a row that scrolls sideways; "See all" when the app has the page. */
@Composable
internal fun MoreRail(more: MoreUi, actions: DetailActions, seeAll: Boolean, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().mockHeight(SectionTop + SectionHeadingLine + RailTop + CardKind.Poster.phoneCardHeight)
    ) {
        SectionHeader(
            more.heading,
            Modifier.padding(start = SectionSide, end = SectionSide, top = SectionTop),
            seeAllLabel = stringResource(R.string.detail_see_all).takeIf { seeAll },
            onSeeAll = { actions.onSeeAll(more.seeAll) }.takeIf { seeAll },
        )
        LazyRow(
            Modifier.padding(top = RailTop).testTag("detail:more"),
            contentPadding = PaddingValues(horizontal = SectionSide),
            horizontalArrangement = Arrangement.spacedBy(RailGap),
        ) {
            items(more.titles, key = { it.id }, contentType = { CardKind.Poster }) { title ->
                PhoneArtTile(title, onClick = { actions.onOpenTitle(title) })
            }
        }
    }
}
