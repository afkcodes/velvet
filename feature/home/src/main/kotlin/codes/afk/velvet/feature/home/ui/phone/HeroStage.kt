package codes.afk.velvet.feature.home.ui.phone

import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.FlowingBlurArt
import codes.afk.velvet.core.designsystem.flight.CoverOrigin
import codes.afk.velvet.core.designsystem.flight.FlightKey
import codes.afk.velvet.core.designsystem.flight.rememberCoverOrigin
import codes.afk.velvet.core.designsystem.frost.Room
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.ui.ArtworkDecoding
import codes.afk.velvet.core.ui.hasArrived
import codes.afk.velvet.core.ui.rememberArtwork
import codes.afk.velvet.core.ui.rememberRoomPictures
import codes.afk.velvet.feature.home.HeroUi
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** The hero, 540 dp from the top of the screen, as tall as the mock's (`home4`). */
internal val HeroHeight = 540.dp

/** The first section is pulled up this far into the hero's fade (`.hero + .sec { margin-top: -58px }`). */
internal val SectionPull = 58.dp

/** The list item of the hero: as tall as the hero less the pull, so the first section starts in the fade. */
internal val HeroItemHeight = HeroHeight - SectionPull

/** Where the blur begins: this far above the first line of a hero's words (`--bt`). */
private val BlurAboveWords = 27.dp

/** Below Android 12 the art's soft copy is decoded this many times smaller than it is drawn: soft by itself. */
private const val SOFT_SCALE = 10

/** Where the picture is anchored: `object-position: 50% 30%`, as an alignment bias (-1 to 1). */
private val ArtAlignment = BiasAlignment(horizontalBias = 0f, verticalBias = -0.4f)

// `.topshade`: 120 dp of ink at 50 % fading out, over the art and its blur.
private val TopShadeHeight = 120.dp
private const val TOP_SHADE = .5f

/**
 * Where each hero's words begin, by hero, as its page lays them out: the blur under them is anchored there, so a longer
 * title or a taller logo moves it. Written as a page is placed, read while the art draws its masks.
 */
@Stable
internal class HeroWordTops {
    private val tops = mutableStateMapOf<String, Dp>()

    /** The words last laid out: a page whose own are not yet stands its blur there until they are. */
    private var last by mutableStateOf<Dp?>(null)

    /** Hero [key]'s words begin [top] below the hero's top. */
    fun place(key: String, top: Dp) {
        // Only what changes is written: every page is placed again each frame the pager moves, and a value read by
        // the art's masks that changed each frame would have them blur again each frame.
        if (tops[key] == top) return
        tops[key] = top
        last = top
    }

    /**
     * Where hero [key]'s blur begins: [BlurAboveWords] above its words. A neighbour sliding in has not laid its words
     * out until it is on screen, so until then it borrows the last page's, which the same layout puts within a few dp.
     */
    fun blurTop(key: String): Dp? = (tops[key] ?: last)?.let { (it - BlurAboveWords).coerceAtLeast(0.dp) }
}

/**
 * Each hero's picture as a flight's end, by hero: the art is the stage's and the tap is its page's, so the page takes
 * its picture through this ([take]) as it opens the title.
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
 * What the hero stands on, drawn behind the page's list and moving with it: the room (the front title's art blurred
 * into light, crossfading as the pager turns), the heroes' art side by side as the pager has them, each sharp at the
 * top and softer and darker down to where it fades into the room ([FlowingBlurArt]), and the top shade. It is the
 * backdrop the hero's glass buttons and the top row frost, so it is drawn here, apart from them: glass never reads a
 * backdrop it is part of. A hero opening its title gives its art to the title page's hero ([origins]): the art keeps
 * its place, with the words on it, and the title page comes in over it showing it where it stands.
 */
@Composable
internal fun HeroStage(
    heroes: ImmutableList<HeroUi>,
    pager: PagerState,
    tops: HeroWordTops,
    origins: HeroOrigins,
    modifier: Modifier = Modifier,
) {
    // A hero not yet settled has no art: its page is drawn once, as it will stay.
    val urls = remember(heroes) { heroes.mapNotNull { it.art }.toImmutableList() }
    val rooms = rememberRoomPictures(urls).value
    val front = heroes.getOrNull(pager.currentPage)?.art
    Box(modifier.fillMaxWidth()) {
        Room(rooms[front])
        HeroArts(heroes, pager, tops, origins, Modifier.fillMaxWidth().height(HeroHeight))
    }
}

/**
 * The art of the page in front and its neighbours, each moved by where the pager is, read while drawing: a swipe moves
 * the pictures without recomposing or blurring anything again. The page that is composed changes only as the pager
 * passes half way.
 */
@Composable
private fun HeroArts(
    heroes: ImmutableList<HeroUi>,
    pager: PagerState,
    tops: HeroWordTops,
    origins: HeroOrigins,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.clipToBounds().topShade()) {
        val width = maxWidth
        val near = pager.currentPage
        for (index in (near - 1).coerceAtLeast(0)..(near + 1).coerceAtMost(heroes.lastIndex)) {
            val hero = heroes[index]
            key(hero.key) {
                val blurTop = remember(tops, hero.key) { { tops.blurTop(hero.key) } }
                val origin = rememberHeroOrigin(hero, origins)
                HeroArt(
                    hero.art,
                    width,
                    blurTop,
                    Modifier.fillMaxSize()
                        .graphicsLayer {
                            translationX = (index - pager.currentPage - pager.currentPageOffsetFraction) * size.width
                        }
                        .then(origin.modifier),
                )
            }
        }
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

@Composable
private fun HeroArt(url: String?, width: Dp, blurTop: () -> Dp?, modifier: Modifier = Modifier) {
    if (url == null) return
    val soft =
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            rememberArtwork(url, width / SOFT_SCALE, HeroHeight / SOFT_SCALE)
        } else {
            null
        }
    val art = rememberArtwork(url, width, HeroHeight, ArtworkDecoding.Backdrop, arrives = true)
    FlowingBlurArt(
        art = art,
        blurTop = blurTop,
        modifier = modifier,
        softArt = soft,
        alignment = ArtAlignment,
        ready = art.hasArrived() && soft?.hasArrived() != false,
    )
}

/** The top shade, under the status bar and the top row, over the art. */
private fun Modifier.topShade(): Modifier = drawWithCache {
    val top =
        Brush.verticalGradient(
            0f to VelvetColors.page.copy(alpha = TOP_SHADE),
            1f to Color.Transparent,
            endY = TopShadeHeight.toPx(),
        )
    onDrawWithContent {
        drawContent()
        drawRect(top, size = size.copy(height = TopShadeHeight.toPx()))
    }
}

/**
 * Moves the stage with the hero's list item, read while placing: scrolling moves it with the list and recomposes
 * nothing. Once the hero and the section after it have scrolled away, the stage is put above the screen.
 */
internal fun Modifier.followHero(list: LazyListState, heroKey: String): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout(placeable.width, placeable.height) {
        val visible = list.layoutInfo.visibleItemsInfo
        val hero = visible.firstOrNull { it.key == heroKey }
        val first = visible.firstOrNull()
        val top =
            when {
                hero != null -> hero.offset
                first != null && first.index == 1 -> first.offset - HeroItemHeight.roundToPx()
                else -> -placeable.height
            }
        placeable.place(0, top)
    }
}

/** The hero's art once it is settled; none before. */
private val HeroUi.art: String?
    get() = backdrop.takeIf { settled }
