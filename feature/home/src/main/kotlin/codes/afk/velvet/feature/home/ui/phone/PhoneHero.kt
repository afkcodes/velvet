package codes.afk.velvet.feature.home.ui.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.ArtShades
import codes.afk.velvet.core.designsystem.component.ButtonStyle
import codes.afk.velvet.core.designsystem.component.HeroArt
import codes.afk.velvet.core.designsystem.component.PageDots
import codes.afk.velvet.core.designsystem.component.ShadeEdge
import codes.afk.velvet.core.designsystem.component.artShade
import codes.afk.velvet.core.designsystem.icon.RemixIcon
import codes.afk.velvet.core.designsystem.phone.PhoneButton
import codes.afk.velvet.core.designsystem.phone.PhoneIconButton
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.ui.ArtworkDecoding
import codes.afk.velvet.core.ui.FactsLine
import codes.afk.velvet.core.ui.LogoImage
import codes.afk.velvet.core.ui.rememberArtwork
import codes.afk.velvet.feature.home.HeroUi
import codes.afk.velvet.feature.home.HomeActions
import codes.afk.velvet.feature.home.R
import kotlinx.collections.immutable.ImmutableList

private val LogoBox = 236.dp to 92.dp
private const val TITLE_LINES = 3

// Where the picture is anchored: object-position 64% 28% of the mockup, as an alignment bias (-1 to 1).
private val ArtAlignment = BiasAlignment(horizontalBias = 0.28f, verticalBias = -0.44f)

// The room under the actions that the page dots sit in (the mockup's 20 dp gap and 6 dp dots), 22 dp from the edge.
private val DotsRoom = 26.dp

// The brand sits in the middle of the mockup's 40 dp top bar, 6 dp under the status bar.
private val BrandTop = 12.dp
private val DotsBottom = 22.dp

/**
 * The phone's hero: a pager of [heroes] over full-bleed key art (under the status bar), each with a shade, its eyebrow,
 * logo (or name), facts and the white Play button, and page dots under them. Swiping changes the title. [height] is the
 * mockup's 610 dp, less on a short screen.
 */
@Composable
internal fun PhoneHero(
    heroes: ImmutableList<HeroUi>,
    actions: HomeActions,
    width: Dp,
    height: Dp,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxWidth().height(height).background(VelvetColors.card).testTag("home:hero")) {
        val pager = rememberPagerState { heroes.size }
        HorizontalPager(pager, Modifier.fillMaxSize(), key = { heroes[it].key }) { page ->
            HeroPage(heroes[page], actions, width, height)
        }
        if (heroes.size > 1) {
            PageDots(
                count = heroes.size,
                position = { pager.currentPage + pager.currentPageOffsetFraction },
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = DotsBottom).testTag("home:dots"),
            )
        }
        BasicText(
            stringResource(R.string.home_brand),
            modifier =
                Modifier.align(Alignment.TopStart)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(start = VelvetSpacing.xl, top = BrandTop),
            style = VelvetTheme.typography.brand,
        )
    }
}

@Composable
private fun HeroPage(hero: HeroUi, actions: HomeActions, width: Dp, height: Dp) {
    // Tapping the picture opens the title's page, as in the Apple TV app; the buttons keep their own taps.
    val open = stringResource(R.string.home_details)
    Box(
        Modifier.fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = open,
                onClick = { actions.onOpenTitle(hero.type, hero.titleId) },
            )
            .testTag("home:hero:${hero.titleId}")
    ) {
        hero.backdrop?.let { url ->
            HeroArt(
                rememberArtwork(url, width, height, ArtworkDecoding.Backdrop),
                soft = ArtShades.PhoneSoft,
                modifier = Modifier.fillMaxSize(),
                alignment = ArtAlignment,
            )
        }
        Box(
            Modifier.fillMaxSize()
                .artShade(ShadeEdge.Top, ArtShades.PhoneTop)
                .artShade(ShadeEdge.Bottom, ArtShades.PhoneBottom)
        )
        HeroText(hero, actions, Modifier.align(Alignment.BottomStart))
    }
}

@Composable
private fun HeroText(hero: HeroUi, actions: HomeActions, modifier: Modifier = Modifier) {
    val typography = VelvetTheme.typography
    Column(
        modifier
            .fillMaxWidth()
            .padding(start = VelvetSpacing.xl, end = VelvetSpacing.xl, bottom = DotsRoom + DotsBottom),
        verticalArrangement = Arrangement.spacedBy(VelvetSpacing.md),
    ) {
        hero.eyebrowOrResume()?.let { BasicText(it.uppercase(), style = typography.eyebrow) }
        if (hero.logo != null) {
            LogoImage(hero.logo, hero.logoIsDark, hero.name, LogoBox.first, LogoBox.second)
        } else {
            BasicText(
                hero.name,
                style = typography.pageTitle,
                maxLines = TITLE_LINES,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (hero.facts.isNotEmpty()) FactsLine(hero.facts)
        Actions(hero, actions)
    }
}

@Composable
private fun Actions(hero: HeroUi, actions: HomeActions) {
    val play = {
        if (hero.resumeVideoId != null) actions.onResume(hero.type, hero.resumeVideoId)
        else actions.onPlayTitle(hero.type, hero.titleId)
    }
    // Details on the left, Play (or Resume) in the middle, the watchlist on the right: all 52 dp squircles.
    Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PhoneIconButton(
            RemixIcon.Info,
            stringResource(R.string.home_details),
            { actions.onOpenTitle(hero.type, hero.titleId) },
            Modifier.testTag("home:details"),
        )
        PhoneButton(
            text = hero.resumeLabel ?: stringResource(R.string.home_play),
            onClick = play,
            modifier = Modifier.weight(1f).testTag("home:play"),
            style = ButtonStyle.Primary,
            icon = RemixIcon.Play,
            detail = hero.timeLeft,
        )
        actions.onToggleWatchlist?.let { toggle ->
            PhoneIconButton(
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

/** The hero's eyebrow; a title you are resuming says so ("Continue watching") when it has none of its own. */
@Composable
internal fun HeroUi.eyebrowOrResume(): String? =
    eyebrow ?: if (resumeVideoId != null) stringResource(R.string.home_continue_watching) else null
