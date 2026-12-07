package codes.afk.velvet.feature.home.ui.tv

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.hanji.ButtonKind
import codes.afk.velvet.core.designsystem.hanji.TvCircleButton
import codes.afk.velvet.core.designsystem.hanji.TvPillButton
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.theme.VelvetMotion
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.ui.FactsLine
import codes.afk.velvet.core.ui.HomeLogo
import codes.afk.velvet.feature.home.HeroUi
import codes.afk.velvet.feature.home.HomeActions
import codes.afk.velvet.feature.home.R
import codes.afk.velvet.feature.home.ui.eyebrowOrResume

// `.th-words`: 48 in, 80 down, 440 wide. Its eyebrow (14), the logo's box 12 under it (52, at most 300 wide), the
// facts 10 under that (18), two lines of plot 8 under those (40): a fixed height, so the buttons 14 under it never move.
private val WordsTop = 80.dp
private val WordsWidth = 440.dp
private val EyebrowHeight = 14.dp
private val LogoTop = 12.dp
private val LogoWidth = 300.dp
private val LogoHeight = 52.dp
private val FactsTop = 10.dp
private val FactsHeight = 18.dp
private val PlotTop = 8.dp
private val PlotHeight = 40.dp
private val WordsHeight =
    EyebrowHeight + LogoTop + LogoHeight + FactsTop + FactsHeight + PlotTop + PlotHeight
private val ActionsTop = 14.dp
private val ActionGap = 12.dp
private val CircleGlyph = 22.dp
private const val PLOT_LINES = 2
private const val NAME_LINES = 2

/** Words over the picture that are not the title are its ink at 80 % (`.on-art .soft`). */
private const val SOFT = .8f

/** A button's words and the buttons' own dark do not overlap a neighbour's: they fade with no buffer of their own. */
private val NoBuffer = CompositingStrategy.ModulateAlpha

/**
 * The hero of the TV's Home (`.th-words`): the title's eyebrow, logo, facts and two lines of plot at the left of the
 * stage, and Play (Resume), Details and My List under them. The words cross-fade as the hero follows the card focus
 * rests on; the buttons stay put (they take focus through [play]: it is where focus starts, where Up from the first row
 * goes, and where Down from the top bar goes). While the viewer is [browsing] the rows, the buttons step aside (the
 * mock's `.th-follow`) and nothing else moves. [hero] null leaves the space empty.
 */
@Composable
internal fun TvHero(
    hero: HeroUi?,
    actions: HomeActions,
    play: FocusRequester,
    rows: FocusRequester,
    browsing: Boolean,
    modifier: Modifier = Modifier,
) {
    val shown =
        animateFloatAsState(
            targetValue = if (browsing) 0f else 1f,
            animationSpec = tween(VelvetMotion.DimMillis, easing = VelvetMotion.standardEasing),
            label = "heroActions",
        )
    Column(modifier.padding(start = VelvetSpacing.tvEdge, top = WordsTop).width(WordsWidth)) {
        WordsFade(hero, Modifier.height(WordsHeight)) { title -> if (title != null) HeroWords(title) }
        if (hero != null) {
            Actions(
                hero,
                actions,
                play,
                rows,
                Modifier.padding(top = ActionsTop).graphicsLayer {
                    alpha = shown.value
                    compositingStrategy = NoBuffer
                },
            )
        }
    }
}

/** The title's eyebrow, logo (or name), facts and plot, each in its own fixed room. */
@Composable
private fun HeroWords(hero: HeroUi) {
    val type = VelvetTheme.type
    val title = VelvetTheme.colors.onScrim
    val soft = title.copy(alpha = SOFT)
    Column {
        BasicText(
            hero.eyebrowOrResume()?.uppercase().orEmpty(),
            Modifier.height(EyebrowHeight),
            style = type.eyebrow,
            color = { soft },
            maxLines = 1,
        )
        HomeLogo(
            hero.logo,
            hero.name,
            LogoWidth,
            LogoHeight,
            name = {
                BasicText(
                    hero.name,
                    style = type.title,
                    color = { title },
                    maxLines = NAME_LINES,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            modifier = Modifier.padding(top = LogoTop).testTag("home:logo"),
        )
        FactsLine(hero.facts, Modifier.padding(top = FactsTop).height(FactsHeight), type.meta, soft)
        BasicText(
            hero.overview.orEmpty(),
            Modifier.padding(top = PlotTop).height(PlotHeight),
            style = type.story,
            color = { soft },
            maxLines = PLOT_LINES,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun Actions(
    hero: HeroUi,
    actions: HomeActions,
    play: FocusRequester,
    rows: FocusRequester,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.onPreviewKeyEvent { event -> event.isDown() && rows.requestFocus() },
        horizontalArrangement = Arrangement.spacedBy(ActionGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TvPillButton(
            text = hero.resumeLabel ?: stringResource(R.string.home_play),
            onClick = {
                if (hero.resumeVideoId != null) actions.onResume(hero.type, hero.resumeVideoId)
                else actions.onPlayTitle(hero.type, hero.titleId)
            },
            modifier = Modifier.focusRequester(play).testTag("home:play"),
            kind = ButtonKind.Over,
            icon = VelvetGlyph.Play,
            value = hero.resumeCode ?: hero.timeLeft,
        )
        TvPillButton(
            text = stringResource(R.string.home_details),
            onClick = { actions.onOpenTitle(hero.type, hero.titleId) },
            modifier = Modifier.testTag("home:details"),
            kind = ButtonKind.Over,
            icon = VelvetGlyph.Info,
        )
        actions.onToggleWatchlist?.let { toggle ->
            TvCircleButton(
                if (hero.onWatchlist) VelvetGlyph.Check else VelvetGlyph.Plus,
                stringResource(
                    if (hero.onWatchlist) R.string.home_remove_from_watchlist else R.string.home_add_to_watchlist
                ),
                { toggle(hero.type, hero.titleId) },
                Modifier.testTag("home:watchlist"),
                glyph = CircleGlyph,
                active = hero.onWatchlist,
            )
        }
    }
}

private fun KeyEvent.isDown(): Boolean = type == KeyEventType.KeyDown && key == Key.DirectionDown
