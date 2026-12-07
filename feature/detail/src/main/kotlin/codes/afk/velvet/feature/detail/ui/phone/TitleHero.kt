package codes.afk.velvet.feature.detail.ui.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.motion.arrivesWhen
import codes.afk.velvet.core.designsystem.phone.GlassCircleButton
import codes.afk.velvet.core.designsystem.phone.PlayPill
import codes.afk.velvet.core.designsystem.phone.QuietPill
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.ui.HeroLogo
import codes.afk.velvet.core.ui.R as UiR
import codes.afk.velvet.core.ui.TitleLogoHeight
import codes.afk.velvet.core.ui.TitleLogoWidth
import codes.afk.velvet.core.ui.hasSettled
import codes.afk.velvet.core.ui.rememberHeroLogo
import codes.afk.velvet.core.ui.sources.NothingLine
import codes.afk.velvet.core.ui.sources.SourceBadges
import codes.afk.velvet.feature.detail.DetailActions
import codes.afk.velvet.feature.detail.DetailUiState
import codes.afk.velvet.feature.detail.PlayStatus
import codes.afk.velvet.feature.detail.PlayUi
import codes.afk.velvet.feature.detail.R
import codes.afk.velvet.feature.detail.TitleAction
import codes.afk.velvet.feature.detail.TitleUi
import kotlinx.collections.immutable.ImmutableList

// The mock's `.tcopy`: the words stand 66 dp above the hero's foot, 20 in from its sides, centred, where Home's do.
private val WordsBottom = 66.dp
private val WordsSide = 20.dp
private val KickerToLogo = 12.dp
private val LogoToLine = 12.dp
private val LineGap = 5.dp
private val RateGap = 3.dp
private val Star = 13.dp
private val LineToBadges = 9.dp
private val BadgesToActions = 16.dp
private val ActionGap = 14.dp
private val ActionsToLine = 12.dp
private val ResumeGap = 10.dp
private val ResumeBar = 64.dp
private val ResumeBarHeight = 3.dp
private val ResumeTrack = VelvetColors.track

/**
 * The hero's words, still as Home's are: the kicker, the logo, the rating and facts, the quality badges, Sources, Play
 * and My List, and what Play plays, standing where Home's hero stands its words. The item is as tall as the hero less
 * the story's pull, so the story starts in the hero's fade as Home's first row does; the hero itself is 540 dp. Where
 * the words begin is reported to [words], which the art's blur is anchored to, once they stand where they will stay:
 * the logo's shape is known, and the badges' row keeps its place whether or not they have come. The glass buttons frost
 * [stage].
 */
@Composable
internal fun TitleHero(
    page: DetailUiState.Loaded,
    actions: DetailActions,
    stage: Backdrop,
    words: WordsTop,
    onSources: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val logo = page.title.logo?.let { rememberHeroLogo(it, TitleLogoWidth, TitleLogoHeight) }
    val settled = logo?.hasSettled() != false
    SideEffect { words.settle(settled) }
    Box(modifier.fillMaxWidth().pulledInto(StoryPull).height(HeroHeight)) {
        Column(
            Modifier.align(Alignment.BottomCenter)
                .padding(start = WordsSide, end = WordsSide, bottom = WordsBottom)
                .fillMaxWidth()
                .onPlaced { words.place(with(density) { it.positionInParent().y.toDp() }) }
                .testTag("detail:words"),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BasicText(page.title.kicker.uppercase(), style = VelvetTheme.typography.eyebrow)
            Logo(page.title, logo, Modifier.padding(top = KickerToLogo))
            ByLine(page.title, Modifier.padding(top = LogoToLine))
            if (page.badgeRow) BadgeRow(page.badges, Modifier.padding(top = LineToBadges))
            HeroActions(page, actions, stage, onSources, Modifier.padding(top = BadgesToActions))
            page.play?.let { UnderPlay(it, actions, Modifier.padding(top = ActionsToLine)) }
        }
    }
}

/** The title's logo, or its name where it has none or it cannot be loaded. */
@Composable
private fun Logo(title: TitleUi, painter: Painter?, modifier: Modifier = Modifier) {
    // Drawn once it is known whether the logo needs its light silhouette, so a dark logo never shows dark. A title
    // with no logo, or one that cannot be loaded, is known not to.
    HeroLogo(
        title.logo,
        title.logoIsDark == true,
        title.name,
        maxWidth = TitleLogoWidth,
        maxHeight = TitleLogoHeight,
        name = {
            BasicText(title.name, style = VelvetTheme.typography.heroTitle.copy(textAlign = TextAlign.Center))
        },
        modifier = modifier.alpha(if (title.logoIsDark == null) 0f else 1f),
        painter = painter,
    )
}

/**
 * The quality badges' row, which keeps its place before they come and when none do (a line of their type, unseen), so
 * the words above never move for them; they fade in as they land.
 */
@Composable
private fun BadgeRow(badges: ImmutableList<String>, modifier: Modifier = Modifier) {
    Box(modifier) {
        BasicText(" ", style = VelvetTheme.typography.badge)
        SourceBadges(badges, Modifier.arrivesWhen(badges.isNotEmpty()).testTag("detail:badges"))
    }
}

/** `.by`: the star and rating, then the year, the runtime or seasons, and the genre. */
@Composable
private fun ByLine(title: TitleUi, modifier: Modifier = Modifier) {
    val meta = VelvetTheme.typography.heroMeta
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(LineGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        title.rating?.let { rating ->
            Row(horizontalArrangement = Arrangement.spacedBy(RateGap), verticalAlignment = Alignment.CenterVertically) {
                VelvetIcon(VelvetGlyph.Star, null, Modifier.size(Star), tint = VelvetColors.fg)
                BasicText(rating, style = meta.copy(color = VelvetColors.fg, fontWeight = FontWeight.SemiBold))
            }
        }
        val facts = title.facts.joinToString(" · ")
        if (facts.isNotEmpty()) BasicText(if (title.rating != null) "· $facts" else facts, style = meta, maxLines = 1)
    }
}

/** `.gc`: Sources, Play and My List; Play as its status says (looking, or nothing to play). */
@Composable
private fun HeroActions(
    page: DetailUiState.Loaded,
    actions: DetailActions,
    stage: Backdrop,
    onSources: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(ActionGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassCircleButton(
            VelvetGlyph.Layers,
            stringResource(UiR.string.sources_title),
            onSources,
            stage,
            Modifier.testTag("btn:sources"),
        )
        PlayButton(page.play, actions, stage)
        GlassCircleButton(
            if (page.onMyList) VelvetGlyph.Check else VelvetGlyph.Plus,
            stringResource(if (page.onMyList) R.string.detail_remove_from_list else R.string.detail_add_to_list),
            { actions.onAction(TitleAction.ToggleMyList) },
            stage,
            Modifier.testTag("btn:list"),
            active = page.onMyList,
            popKey = page.onMyList,
        )
    }
}

@Composable
private fun PlayButton(play: PlayUi?, actions: DetailActions, stage: Backdrop) {
    val status = play?.status
    when {
        play == null || status == PlayStatus.NothingToPlay ->
            QuietPill(stringResource(R.string.detail_nothing_to_play), stage, Modifier.testTag("btn:play"))
        status is PlayStatus.Finding ->
            PlayPill(
                if (status.slow) stringResource(R.string.detail_still_looking) else play.label,
                onClick = {},
                modifier = Modifier.testTag("btn:play"),
                busy = true,
            )
        else -> PlayPill(play.label, actions::onPlay, Modifier.testTag("btn:play"))
    }
}

/** `.resume`: how far in and what Play plays; with nothing to play, that and Try again. */
@Composable
private fun UnderPlay(play: PlayUi, actions: DetailActions, modifier: Modifier = Modifier) {
    if (play.status == PlayStatus.NothingToPlay) {
        NothingLine(actions::onRetry, modifier)
        return
    }
    val line = play.line ?: return
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(ResumeGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        play.progress?.let { ResumeBar(it) }
        BasicText(line, style = VelvetTheme.typography.resumeLine, maxLines = 1)
    }
}

@Composable
private fun ResumeBar(progress: Float) {
    Box(Modifier.size(ResumeBar, ResumeBarHeight).clip(VelvetShapes.pill).background(ResumeTrack)) {
        Box(Modifier.fillMaxHeight().width(ResumeBar * progress.coerceIn(0f, 1f)).background(VelvetColors.fg))
    }
}

/** Laid out [pull] shorter than it draws, so what follows starts in its fade. */
internal fun Modifier.pulledInto(pull: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout(placeable.width, (placeable.height - pull.roundToPx()).coerceAtLeast(0)) { placeable.place(0, 0) }
}
