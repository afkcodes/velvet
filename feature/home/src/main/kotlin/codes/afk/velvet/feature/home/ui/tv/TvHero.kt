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
import codes.afk.velvet.core.designsystem.component.ButtonStyle
import codes.afk.velvet.core.designsystem.icon.RemixIcon
import codes.afk.velvet.core.designsystem.perf.PerfSwitch
import codes.afk.velvet.core.designsystem.perf.PerfSwitches
import codes.afk.velvet.core.designsystem.theme.VelvetMotion
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.TvButton
import codes.afk.velvet.core.designsystem.tv.TvCircleIconButton
import codes.afk.velvet.core.ui.FactsLine
import codes.afk.velvet.core.ui.LogoImage
import codes.afk.velvet.feature.home.HeroUi
import codes.afk.velvet.feature.home.HomeActions
import codes.afk.velvet.feature.home.R
import codes.afk.velvet.feature.home.ui.eyebrowOrResume

private val HeroWidth = 400.dp
private val HeroTop = 84.dp
private val LogoBox = 300.dp to 96.dp

// Eyebrow, logo, facts and three lines of plot with their gaps: a fixed height, so the buttons below never move.
private val TextHeight = 232.dp
private const val OVERVIEW_LINES = 3
private const val TITLE_LINES = 2

/**
 * The hero of the TV's Home: the text of the title in focus at the left over the shade, and Play and Details under it.
 * The text cross-fades as focus moves; the buttons stay put (they take focus through [play]: it is where focus starts,
 * where Up from the first row goes, and where Down from the top bar goes). While the viewer is [browsing] the rows,
 * which then stand where the plot and the buttons are, those two fade out and nothing else moves. [hero] null leaves
 * the space empty.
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
            label = "heroDetail",
        )
    Column(modifier.padding(start = VelvetSpacing.tvEdge, top = HeroTop).width(HeroWidth)) {
        WordsFade(hero, Modifier.height(TextHeight)) { title ->
            // Off only in the profile build's TV Home bisect (tools/tv-home-bisect.md).
            if (title != null && PerfSwitches.isOn(PerfSwitch.HeroText)) HeroText(title, plotAlpha = { shown.value })
        }
        if (hero != null) {
            Actions(
                hero,
                actions,
                play,
                rows,
                Modifier.padding(top = VelvetSpacing.lg).graphicsLayer { alpha = shown.value },
            )
        }
    }
}

/** The title's kicker, logo and facts, and its plot at [plotAlpha] (it fades while the rows are browsed). */
@Composable
private fun HeroText(hero: HeroUi, plotAlpha: () -> Float) {
    val typography = VelvetTheme.typography
    Column(verticalArrangement = Arrangement.spacedBy(VelvetSpacing.md)) {
        hero.eyebrowOrResume()?.let { BasicText(it.uppercase(), style = typography.eyebrow) }
        LogoImage(
            hero.logo,
            hero.logoIsDark,
            hero.name,
            LogoBox.first,
            LogoBox.second,
            name = {
                BasicText(
                    hero.name,
                    modifier = Modifier.height(LogoBox.second),
                    style = typography.pageTitle,
                    maxLines = TITLE_LINES,
                    overflow = TextOverflow.Ellipsis,
                )
            },
        )
        if (hero.facts.isNotEmpty()) FactsLine(hero.facts)
        hero.overview?.let {
            BasicText(
                it,
                Modifier.graphicsLayer {
                    alpha = plotAlpha()
                    // Lines of words do not overlap: each drawn at the alpha is the plot faded, with no buffer.
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                },
                style = typography.body,
                maxLines = OVERVIEW_LINES,
                overflow = TextOverflow.Ellipsis,
            )
        }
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
        horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TvButton(
            text = hero.resumeLabel ?: stringResource(R.string.home_play),
            onClick = {
                if (hero.resumeVideoId != null) actions.onResume(hero.type, hero.resumeVideoId)
                else actions.onPlayTitle(hero.type, hero.titleId)
            },
            modifier = Modifier.focusRequester(play).testTag("home:play"),
            style = ButtonStyle.Primary,
            icon = RemixIcon.Play,
            detail = hero.timeLeft,
        )
        TvButton(
            text = stringResource(R.string.home_details),
            onClick = { actions.onOpenTitle(hero.type, hero.titleId) },
            modifier = Modifier.testTag("home:details"),
            icon = RemixIcon.Info,
        )
        actions.onToggleWatchlist?.let { toggle ->
            TvCircleIconButton(
                if (hero.onWatchlist) RemixIcon.Check else RemixIcon.Plus,
                stringResource(
                    if (hero.onWatchlist) R.string.home_remove_from_watchlist else R.string.home_add_to_watchlist
                ),
                { toggle(hero.type, hero.titleId) },
                Modifier.testTag("home:watchlist"),
                active = hero.onWatchlist,
            )
        }
    }
}

private fun KeyEvent.isDown(): Boolean = type == KeyEventType.KeyDown && key == Key.DirectionDown
