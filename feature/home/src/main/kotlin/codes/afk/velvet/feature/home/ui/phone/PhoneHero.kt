package codes.afk.velvet.feature.home.ui.phone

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
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.QualityBadge
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.icon.RemixIcon
import codes.afk.velvet.core.designsystem.icon.VelvetMark
import codes.afk.velvet.core.designsystem.motion.Feels
import codes.afk.velvet.core.designsystem.motion.PressScale
import codes.afk.velvet.core.designsystem.motion.arrivesWhen
import codes.afk.velvet.core.designsystem.phone.GlassCapsuleButton
import codes.afk.velvet.core.designsystem.phone.GlassCircleButton
import codes.afk.velvet.core.designsystem.phone.PlayPill
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.ui.HeroLogo
import codes.afk.velvet.feature.home.HeroUi
import codes.afk.velvet.feature.home.HomeActions
import codes.afk.velvet.feature.home.R
import codes.afk.velvet.feature.home.ui.eyebrowOrResume
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.filterNotNull

// The copy, from `.copy` and its children in the mock: centred, 20 dp from the sides, its foot 66 dp above the hero's.
private val CopySide = 20.dp
private val CopyFoot = 66.dp
private val LogoTop = 12.dp
private val LogoMaxWidth = 240.dp
private val LogoMaxHeight = 84.dp
private val MetaTop = 12.dp
private val BadgesTop = 9.dp
private val BadgesHeight = 19.dp
private val BadgeGap = 6.dp
private val ActionsTop = 16.dp
private val ActionGap = 14.dp
private const val TITLE_LINES = 2

// The top row (`.top`) is 46 dp tall, 4 dp under the status bar (the mock's 38 under its 34 dp bar), 16 dp in. It is
// laid
// out 1 dp taller each way, so Settings has its 48 dp target, about the same middle.
private val TopRowGap = 3.dp
private val TopRowHeight = 48.dp
private val TopRowSide = 16.dp

/** Settings is laid out 48 dp for the thumb, its 44 dp capsule centred: 2 dp less margin puts the capsule at 16. */
private val TopRowEnd = 14.dp

/** Room round a part that fades as one picture, for the logo's shadow and the Play pill's. */
private val PartRoom = 24.dp

// The words' parts, in the order they come in.
private const val PART_EYEBROW = 0
private const val PART_TITLE = 1
private const val PART_META = 2
private const val PART_BADGES = 3
private const val PART_ACTIONS = 4

/**
 * The hero as the list's first item: a pager of [heroes] whose pages hold the words and buttons (the art is the
 * [stage]'s, drawn behind the list), with the top row over it. The item is as tall as the hero less the first section's
 * pull, so that section starts in the fade; the hero itself draws its full 610 dp.
 *
 * It moves as Uta's crate does: a page let go settles on `Feels.Nav` with the finger's speed, and the words of the page
 * it settles on come in part by part ([HeroWords]).
 */
@Composable
internal fun PhoneHero(
    heroes: ImmutableList<HeroUi>,
    pager: PagerState,
    actions: HomeActions,
    stage: Backdrop,
    modifier: Modifier = Modifier,
) {
    // The page the pager rests on is shown: the ViewModel then learns what its releases carry, for the badges.
    val shown = rememberUpdatedState(heroes)
    LaunchedEffect(pager, actions) {
        snapshotFlow { shown.value.getOrNull(pager.settledPage)?.key }.filterNotNull().collect(actions::onHeroShown)
    }
    val words = rememberHeroWords(pager)
    val tracks = remember<() -> Unit>(pager) { { pager.currentPageOffsetFraction } }
    Box(
        modifier
            .fillMaxWidth()
            .layout { measurable, constraints ->
                val hero = measurable.measure(constraints)
                layout(hero.width, HeroItemHeight.roundToPx()) { hero.place(0, 0) }
            }
            .height(HeroHeight)
            .testTag("home:hero")
    ) {
        // The pager can be a frame behind a list that just got shorter: a page past its end draws nothing.
        HorizontalPager(
            pager,
            Modifier.fillMaxSize(),
            flingBehavior = PagerDefaults.flingBehavior(pager, snapAnimationSpec = Feels.Nav.spec()),
            key = { heroes.getOrNull(it)?.key ?: it },
        ) { page ->
            val place = remember(stage, tracks, words, page) { HeroPlace(stage, tracks, words, page) }
            heroes.getOrNull(page)?.let { HeroPage(it, actions, place) }
        }
        TopRow(actions, stage, Modifier.align(Alignment.TopStart))
    }
}

/** The Velvet mark at the left and Settings, a small capsule of frost, at the right. */
@Composable
private fun TopRow(actions: HomeActions, stage: Backdrop, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(top = TopRowGap, start = TopRowSide, end = TopRowEnd)
            .height(TopRowHeight),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VelvetMark(stringResource(R.string.home_brand), Modifier.testTag("home:mark"))
        GlassCapsuleButton(
            RemixIcon.Settings,
            stringResource(R.string.home_settings),
            actions::onOpenSettings,
            stage,
            Modifier.testTag("home:settings"),
        )
    }
}

/** Where a page's words and buttons stand: the backdrop its glass reads, the pager moving it, and its words' turn. */
@Stable private class HeroPlace(val stage: Backdrop, val tracks: () -> Unit, val words: HeroWords, val page: Int)

/** One page: a tap on the art opens the title, as in the Apple TV app; the words and buttons sit at the foot. */
@Composable
private fun HeroPage(hero: HeroUi, actions: HomeActions, place: HeroPlace) {
    Box(
        Modifier.fillMaxSize()
            .pressable(
                onClick = { actions.onOpenTitle(hero.type, hero.titleId) },
                scale = PressScale.NONE,
                clickLabel = stringResource(R.string.home_details),
            )
            .testTag("home:hero:${hero.titleId}")
    ) {
        HeroCopy(hero, actions, place, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun HeroCopy(hero: HeroUi, actions: HomeActions, place: HeroPlace, modifier: Modifier = Modifier) {
    val words = place.words
    val page = place.page
    Column(
        modifier.fillMaxWidth().padding(start = CopySide, end = CopySide, bottom = CopyFoot),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        hero.eyebrowOrResume()?.let {
            BasicText(
                it.uppercase(),
                Modifier.heroPart(words, page, PART_EYEBROW),
                style = VelvetTheme.typography.eyebrow.copy(textAlign = TextAlign.Center),
            )
        }
        HeroTitle(hero, words, page, Modifier.padding(top = LogoTop))
        hero.meta?.let {
            BasicText(
                it,
                Modifier.padding(top = MetaTop).heroPart(words, page, PART_META).testTag("home:meta"),
                style = VelvetTheme.typography.heroMeta.copy(textAlign = TextAlign.Center),
            )
        }
        Badges(hero.badges, Modifier.padding(top = BadgesTop).heroPart(words, page, PART_BADGES))
        Actions(
            hero,
            actions,
            place,
            Modifier.padding(top = ActionsTop)
                .withRoom(PartRoom, Modifier.heroPart(words, page, PART_ACTIONS, layered = true)),
        )
    }
}

/** The title's logo, or its name where it has none. */
@Composable
private fun HeroTitle(hero: HeroUi, words: HeroWords, page: Int, modifier: Modifier = Modifier) {
    if (hero.logo != null) {
        HeroLogo(
            hero.logo,
            hero.logoIsDark,
            hero.name,
            LogoMaxWidth,
            LogoMaxHeight,
            modifier
                .withRoom(PartRoom, Modifier.heroPart(words, page, PART_TITLE, layered = true))
                .testTag("home:logo"),
        )
    } else {
        BasicText(
            hero.name,
            modifier.heroPart(words, page, PART_TITLE),
            style = VelvetTheme.typography.heroTitle.copy(textAlign = TextAlign.Center),
            maxLines = TITLE_LINES,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * What the best releases carry. The row keeps its height while they are not known yet, so the words above do not move
 * when the badges arrive; they fade in over Uta's `Arrives` as they do.
 */
@Composable
private fun Badges(badges: ImmutableList<String>, modifier: Modifier = Modifier) {
    Row(
        modifier.height(BadgesHeight).arrivesWhen(badges.isNotEmpty()).testTag("home:badges"),
        horizontalArrangement = Arrangement.spacedBy(BadgeGap),
    ) {
        badges.forEach { QualityBadge(it) }
    }
}

/**
 * Info, a circle of frost; Play (or Resume), the white pill; My List, a circle of frost that is on once saved, its
 * glyph popping from .6 as Uta's like does.
 */
@Composable
private fun Actions(hero: HeroUi, actions: HomeActions, place: HeroPlace, modifier: Modifier = Modifier) {
    val play = {
        if (hero.resumeVideoId != null) actions.onResume(hero.type, hero.resumeVideoId)
        else actions.onPlayTitle(hero.type, hero.titleId)
    }
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(ActionGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassCircleButton(
            RemixIcon.Info,
            stringResource(R.string.home_details),
            { actions.onOpenTitle(hero.type, hero.titleId) },
            place.stage,
            Modifier.testTag("home:details"),
            tracks = place.tracks,
        )
        PlayPill(hero.resumeLabel ?: stringResource(R.string.home_play), play, Modifier.testTag("home:play"))
        actions.onToggleWatchlist?.let { toggle ->
            GlassCircleButton(
                if (hero.onWatchlist) RemixIcon.Check else RemixIcon.Plus,
                stringResource(
                    if (hero.onWatchlist) R.string.home_remove_from_watchlist else R.string.home_add_to_watchlist
                ),
                { toggle(hero.type, hero.titleId) },
                place.stage,
                Modifier.testTag("home:watchlist").semantics { toggleableState = ToggleableState(hero.onWatchlist) },
                active = hero.onWatchlist,
                tracks = place.tracks,
                popKey = hero.onWatchlist,
                haptic = true,
            )
        }
    }
}
