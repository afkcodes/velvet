package codes.afk.velvet.feature.home.ui.phone

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.paint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.flight.CoverOrigin
import codes.afk.velvet.core.designsystem.flight.FlightKey
import codes.afk.velvet.core.designsystem.flight.rememberCoverOrigin
import codes.afk.velvet.core.designsystem.hanji.PageDots
import codes.afk.velvet.core.designsystem.motion.Feels
import codes.afk.velvet.core.designsystem.motion.PressScale
import codes.afk.velvet.core.designsystem.motion.arrival
import codes.afk.velvet.core.designsystem.motion.rememberArrivedAfter
import codes.afk.velvet.core.designsystem.phone.PressSource
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.ui.rememberArtwork
import codes.afk.velvet.core.ui.rememberHeroLookPrewarm
import codes.afk.velvet.feature.home.HeroUi
import codes.afk.velvet.feature.home.HomeActions
import codes.afk.velvet.feature.home.R
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.filterNotNull

/** `.ph-hero`: 540 dp from the top of the screen; 552 on the light paper, where it ends straight. */
internal val HeroHeight = 540.dp
internal val PaperHeroHeight = 552.dp

/** The hero's art is cut at `object-position: 34% 28%`. */
private val HeroAlignment = BiasAlignment(horizontalBias = -.32f, verticalBias = -.44f)

/** `.ph-dots`: the page dots at the hero's foot (14 dp up on the light paper), 18 under the buttons. */
private val PaperFoot = 14.dp
private val DotsHeight = 6.dp
internal val DotsGap = 18.dp

/** The pages composed either side of those in view, so a swipe brings in a page already drawn. */
private const val PAGES_READY_BESIDE = 1

// `.top`: 132 dp of black at 55 % fading out; `.foot`: the lower 68 %, black at .8, .78 at 36 %, .6 at 62 %, then
// clear;
// `.ground-fade` (not on the light paper): the lower 22 %, the ground to 22 % of it, then clear.
private val TopShade = 132.dp
private const val TOP_SHADE = .55f
private const val FOOT_SHARE = .68f
private val FootStops = arrayOf(0f to .8f, .36f to .78f, .62f to .6f, 1f to 0f)
private const val GROUND_SHARE = .22f
private const val GROUND_SOLID = .22f

/** How tall the hero is on this paper, and how far up from its foot its dots stand. */
@Stable internal class HeroFrame(val height: Dp, val foot: Dp, val fadesIntoGround: Boolean)

/** The hero's frame on the current paper: the dark papers' 540 fading into the ground, the light one's 552 ending. */
@Composable
internal fun rememberHeroFrame(): HeroFrame {
    val dark = VelvetTheme.colors.isDark
    return remember(dark) {
        if (dark) HeroFrame(HeroHeight, 0.dp, fadesIntoGround = true)
        else HeroFrame(PaperHeroHeight, PaperFoot, fadesIntoGround = false)
    }
}

/**
 * Each hero's art as a flight's end, by hero: the page opening its title takes its picture through this ([take]), and
 * it flies into the title page's hero.
 */
@Stable
internal class HeroOrigins {
    private val origins = HashMap<String, CoverOrigin>()

    fun put(key: String, origin: CoverOrigin) {
        origins[key] = origin
    }

    fun remove(key: String, origin: CoverOrigin) {
        if (origins[key] === origin) origins.remove(key)
    }

    /** Hero [key]'s page opens its title: its picture flies into the title's hero. */
    fun take(key: String) {
        origins[key]?.take()
    }
}

/**
 * The phone's hero (`.ph-hero`), the list's first item: a pager of [heroes], each page its title's picture full bleed
 * under the shades and its words and buttons at the foot ([HeroCopy]); over the pages the top row (the Velvet mark and
 * Settings), under the status bar, and the page dots at the foot. It stays dark on every paper (`StageTheme`, the
 * caller's): on a dark paper it fades into the ground, on the light one it ends straight. While the phone is [offline]
 * and Home shows what it remembers, a pill under the top row says so.
 *
 * A page let go settles on `Feels.Nav` with the finger's speed; the words move with their page, the dots follow the
 * pager while drawing. A page opening its title gives the title page its art ([origins]).
 */
@Composable
internal fun PhoneHero(
    heroes: ImmutableList<HeroUi>,
    pager: PagerState,
    actions: HomeActions,
    origins: HeroOrigins,
    frame: HeroFrame,
    modifier: Modifier = Modifier,
    offline: Boolean = false,
) {
    // The page the pager rests on is shown: the ViewModel then learns what its releases carry, for the badges.
    val shown = rememberUpdatedState(heroes)
    LaunchedEffect(pager, actions) {
        snapshotFlow { shown.value.getOrNull(pager.settledPage)?.key }.filterNotNull().collect(actions::onHeroShown)
    }
    Box(modifier.fillMaxWidth().height(frame.height).testTag("home:hero")) {
        // The pager can be a frame behind a list that just got shorter: a page past its end draws nothing. The pages
        // either side are composed before they come into view, so a swipe's first frame has their picture, logo and
        // words, decoded at the size they are drawn, and composes nothing.
        HorizontalPager(
            pager,
            Modifier.fillMaxSize(),
            beyondViewportPageCount = PAGES_READY_BESIDE,
            flingBehavior = PagerDefaults.flingBehavior(pager, snapAnimationSpec = Feels.Nav.spec()),
            key = { heroes.getOrNull(it)?.key ?: it },
        ) { page ->
            heroes.getOrNull(page)?.let { HeroPage(it, actions, origins, frame) }
        }
        PhoneTopRow(actions, Modifier.align(Alignment.TopStart))
        if (offline) OfflineBanner(actions, Modifier.align(Alignment.TopCenter))
        if (heroes.size > 1) {
            PageDots(
                heroes.size,
                { pager.currentPage + pager.currentPageOffsetFraction },
                Modifier.align(Alignment.BottomCenter).padding(bottom = frame.foot).testTag("home:dots"),
            )
        }
    }
}

/**
 * One page: the title's picture under its shades, and its words and buttons at the foot; a tap on the picture opens the
 * title, as in the Apple TV app. Nothing shows until the hero is [HeroUi.settled]; then the page fades in over
 * `Arrives`, once, and stays.
 */
@Composable
private fun HeroPage(hero: HeroUi, actions: HomeActions, origins: HeroOrigins, frame: HeroFrame) {
    val arrived = rememberArrivedAfter(placeholder = !hero.settled)
    if (!hero.settled) return
    // As a finger lands, the title page's hero is made ready, so the art flies into its look from the first frame.
    val prewarm = rememberHeroLookPrewarm(hero.backdrop, hero.logo)
    val press = remember(prewarm) { PressSource().apply { onPress = { down -> if (down) prewarm() } } }
    val origin = rememberHeroOrigin(hero, origins)
    val open = {
        origins.take(hero.key)
        actions.onOpenTitle(hero.type, hero.titleId, hero.backdrop)
    }
    Box(
        Modifier.fillMaxSize()
            .arrival(arrived)
            .pressable(
                onClick = open,
                scale = PressScale.NONE,
                clickLabel = stringResource(R.string.home_details),
                source = press,
            )
            .testTag("home:hero:${hero.titleId}")
    ) {
        HeroArt(hero.backdrop, origin, frame)
        HeroCopy(
            hero,
            actions,
            open,
            Modifier.align(Alignment.BottomStart).padding(bottom = frame.foot + DotsHeight + DotsGap),
        )
    }
}

/** [hero]'s art as the start of a flight to its title's page, kept in [origins] while it is composed. */
@Composable
private fun rememberHeroOrigin(hero: HeroUi, origins: HeroOrigins): CoverOrigin {
    val key = remember(hero.type, hero.titleId) { FlightKey(hero.type.value, hero.titleId) }
    val origin = rememberCoverOrigin(key, radius = 0.dp, keepsPlace = true)
    DisposableEffect(origins, hero.key, origin) {
        origins.put(hero.key, origin)
        onDispose { origins.remove(hero.key, origin) }
    }
    return origin
}

/**
 * The title's picture, decoded at the screen's width and the hero's height, under the hero's shades: the top one under
 * the status bar and the top row, the foot one under the words, and on a dark paper the fade into the ground. The
 * shades are one draw over only what they darken, and fly with nothing: the picture flies alone ([origin]).
 *
 * A backdrop is wider than the page and cut to it, so it is drawn inside the page's bounds ([insidePage]): a pager cuts
 * only at its own edges, and uncut, a page's picture spilled across its neighbours as they were swiped in, the next
 * title's picture over the page going and the page going's under the one coming (the owner: "glitches images when
 * swiped").
 */
@Composable
private fun HeroArt(url: String?, origin: CoverOrigin, frame: HeroFrame) {
    val width = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
    val picture = rememberArtwork(url, width, frame.height, arrives = true)
    val ground = VelvetTheme.colors.bg
    Box(Modifier.fillMaxSize().insidePage().heroShades(ground, frame.fadesIntoGround)) {
        Box(
            Modifier.fillMaxSize()
                .then(origin.modifier)
                .paint(picture, sizeToIntrinsics = false, alignment = HeroAlignment, contentScale = ContentScale.Crop)
        )
    }
}

/** What the box holds, drawn inside its bounds: a clip in the draw, with no layer of its own. */
private fun Modifier.insidePage(): Modifier = drawWithContent { clipRect { this@drawWithContent.drawContent() } }

/**
 * The hero's shades over its art (what the box holds), each a gradient over only the part it darkens, built once per
 * size.
 */
private fun Modifier.heroShades(ground: Color, fadesIntoGround: Boolean): Modifier = drawWithCache {
    val top = TopShade.toPx()
    val topShade =
        Brush.verticalGradient(0f to Color.Black.copy(alpha = TOP_SHADE), 1f to Color.Transparent, endY = top)
    val footTop = size.height * (1f - FOOT_SHARE)
    val foot =
        Brush.verticalGradient(
            *FootStops.map { (at, alpha) -> (1f - at) to Color.Black.copy(alpha = alpha) }.reversed().toTypedArray(),
            startY = footTop,
            endY = size.height,
        )
    val groundTop = size.height * (1f - GROUND_SHARE)
    val fade =
        Brush.verticalGradient(
            0f to ground.copy(alpha = 0f),
            (1f - GROUND_SOLID) to ground,
            1f to ground,
            startY = groundTop,
            endY = size.height,
        )
    onDrawWithContent {
        drawContent()
        drawRect(topShade, size = size.copy(height = top))
        drawRect(foot, topLeft = Offset(0f, footTop))
        if (fadesIntoGround) drawRect(fade, topLeft = Offset(0f, groundTop))
    }
}
