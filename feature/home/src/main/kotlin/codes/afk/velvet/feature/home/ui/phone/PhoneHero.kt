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
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.PageDots
import codes.afk.velvet.core.designsystem.component.QualityBadge
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.icon.RemixIcon
import codes.afk.velvet.core.designsystem.icon.VelvetMark
import codes.afk.velvet.core.designsystem.motion.Feels
import codes.afk.velvet.core.designsystem.motion.PressScale
import codes.afk.velvet.core.designsystem.motion.arrival
import codes.afk.velvet.core.designsystem.motion.arrivesWhen
import codes.afk.velvet.core.designsystem.motion.rememberArrivedAfter
import codes.afk.velvet.core.designsystem.phone.GlassCapsuleButton
import codes.afk.velvet.core.designsystem.phone.GlassCircleButton
import codes.afk.velvet.core.designsystem.phone.PlayPill
import codes.afk.velvet.core.designsystem.phone.PressSource
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.ui.HeroLogo
import codes.afk.velvet.core.ui.rememberHeroLookPrewarm
import codes.afk.velvet.feature.home.HeroUi
import codes.afk.velvet.feature.home.HomeActions
import codes.afk.velvet.feature.home.R
import codes.afk.velvet.feature.home.ui.eyebrowOrResume
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.filterNotNull

// The copy, from `.copy` and its children in the mock: centred, 20 dp from the sides, its foot 66 dp above the hero's.
private val CopySide = 20.dp
internal val CopyFoot = 66.dp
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

/** The carousel's dots stand this far above the hero's foot: 20 dp under the buttons, clear of the first section. */
private val DotsFoot = 40.dp

/**
 * The hero as the list's first item: a pager of [heroes] whose pages hold the words and buttons (the art is the
 * [stage]'s, drawn behind the list), with the top row over it, and under that, while the phone is [offline] and Home
 * shows what it remembers, a capsule of frost that says so. The item is as tall as the hero less the first section's
 * pull, so that section starts in the fade; the hero itself draws its full 540 dp.
 *
 * A page let go settles on `Feels.Nav` with the finger's speed, as Uta's crate settles its sleeves; the words move with
 * their page. The carousel's dots under the buttons follow the pager while drawing. A page opening its title gives the
 * title page its art ([origins]).
 */
@Composable
internal fun PhoneHero(
    heroes: ImmutableList<HeroUi>,
    pager: PagerState,
    actions: HomeActions,
    stage: Backdrop,
    tops: HeroWordTops,
    origins: HeroOrigins,
    modifier: Modifier = Modifier,
    offline: Boolean = false,
) {
    // The page the pager rests on is shown: the ViewModel then learns what its releases carry, for the badges.
    val shown = rememberUpdatedState(heroes)
    LaunchedEffect(pager, actions) {
        snapshotFlow { shown.value.getOrNull(pager.settledPage)?.key }.filterNotNull().collect(actions::onHeroShown)
    }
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
            val place = remember(stage, tracks, tops, origins) { HeroPlace(stage, tracks, tops, origins) }
            heroes.getOrNull(page)?.let { HeroPage(it, actions, place) }
        }
        TopRow(actions, stage, Modifier.align(Alignment.TopStart))
        if (offline) OfflineBanner(actions, stage, Modifier.align(Alignment.TopCenter))
        if (heroes.size > 1) {
            PageDots(
                heroes.size,
                { pager.currentPage + pager.currentPageOffsetFraction },
                Modifier.align(Alignment.BottomCenter).padding(bottom = DotsFoot).testTag("home:dots"),
            )
        }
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

/**
 * What a page's words and buttons stand on: the backdrop its glass reads, the pager moving it, where words begin, and
 * the art that flies to the title's page.
 */
@Stable
private class HeroPlace(
    val stage: Backdrop,
    val tracks: () -> Unit,
    val tops: HeroWordTops,
    val origins: HeroOrigins,
)

/** Opens [hero]'s title, its art flying to the title's page. */
private fun HeroPlace.openTitle(hero: HeroUi, actions: HomeActions) {
    origins.take(hero.key)
    actions.onOpenTitle(hero.type, hero.titleId, hero.backdrop)
}

/**
 * One page: a tap on the art opens the title, as in the Apple TV app; the words and buttons sit at the foot. Nothing
 * shows until the hero is [HeroUi.settled]; then the page fades in over `Arrives` with its art, once, and stays.
 */
@Composable
private fun HeroPage(hero: HeroUi, actions: HomeActions, place: HeroPlace) {
    val arrived = rememberArrivedAfter(placeholder = !hero.settled)
    if (!hero.settled) return
    // As a finger lands, the title page's hero is made ready, so the art flies into its look from the first frame.
    val prewarm = rememberHeroLookPrewarm(hero.backdrop, hero.logo)
    val press = remember(prewarm) { PressSource().apply { onPress = { down -> if (down) prewarm() } } }
    Box(
        Modifier.fillMaxSize()
            .arrival(arrived)
            .pressable(
                onClick = { place.openTitle(hero, actions) },
                scale = PressScale.NONE,
                clickLabel = stringResource(R.string.home_details),
                source = press,
            )
            .testTag("home:hero:${hero.titleId}")
    ) {
        HeroCopy(hero, actions, place, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun HeroCopy(hero: HeroUi, actions: HomeActions, place: HeroPlace, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    Column(
        modifier
            .onPlaced { place.tops.place(hero.key, with(density) { it.positionInParent().y.toDp() }) }
            .fillMaxWidth()
            .padding(start = CopySide, end = CopySide, bottom = CopyFoot),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        hero.eyebrowOrResume()?.let {
            BasicText(
                it.uppercase(),
                style = VelvetTheme.typography.eyebrow.copy(textAlign = TextAlign.Center),
            )
        }
        HeroTitle(hero, Modifier.padding(top = LogoTop))
        hero.meta?.let {
            BasicText(
                it,
                Modifier.padding(top = MetaTop).testTag("home:meta"),
                style = VelvetTheme.typography.heroMeta.copy(textAlign = TextAlign.Center),
            )
        }
        Badges(hero.badges, hero.badgesKnown)
        Actions(hero, actions, place, Modifier.padding(top = ActionsTop))
    }
}

/** The title's logo, or its name where it has none. */
@Composable
private fun HeroTitle(hero: HeroUi, modifier: Modifier = Modifier) {
    if (hero.logo != null) {
        HeroLogo(
            hero.logo,
            hero.logoIsDark,
            hero.name,
            LogoMaxWidth,
            LogoMaxHeight,
            modifier.testTag("home:logo"),
        )
    } else {
        BasicText(
            hero.name,
            modifier,
            style = VelvetTheme.typography.heroTitle.copy(textAlign = TextAlign.Center),
            maxLines = TITLE_LINES,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * What the best releases carry. The words above stand on the copy's foot, so the row never changes height while its
 * page is on screen (the owner, 2026-11-23: nothing on the hero moves once shown). It keeps its place while the badges
 * are being asked about, and they fade in over Uta's `Arrives` when they land; answered with none, it stays an empty
 * row until the page is next shown, which lays it out without one.
 */
@Composable
private fun Badges(badges: ImmutableList<String>, known: Boolean, modifier: Modifier = Modifier) {
    // Read once, when the page is shown: an answer that comes while it is on screen changes what the row holds, never
    // whether it is there.
    val none = remember { known && badges.isEmpty() }
    if (none) return
    Row(
        modifier.padding(top = BadgesTop).height(BadgesHeight).arrivesWhen(badges.isNotEmpty()).testTag("home:badges"),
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
            { place.openTitle(hero, actions) },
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
