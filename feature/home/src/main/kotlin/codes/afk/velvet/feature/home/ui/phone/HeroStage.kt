package codes.afk.velvet.feature.home.ui.phone

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.frost.Room
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.ui.ArtworkDecoding
import codes.afk.velvet.core.ui.rememberArtwork
import codes.afk.velvet.core.ui.rememberRoomPictures
import codes.afk.velvet.feature.home.HeroUi
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** The hero, 610 dp from the top of the screen, as tall as the mock's. */
internal val HeroHeight = 610.dp

/** The first section is pulled up this far into the hero's fade (`.hero + .sec { margin-top: -58px }`). */
internal val SectionPull = 58.dp

/** The list item of the hero: as tall as the hero less the pull, so the first section starts in the fade. */
internal val HeroItemHeight = HeroHeight - SectionPull

/** The art is opaque to 64 % of the hero's height and fades to nothing at its foot. */
private const val ART_SOLID_TO = .64f

/** Where the picture is anchored: `object-position: 50% 30%`, as an alignment bias (-1 to 1). */
private val ArtAlignment = BiasAlignment(horizontalBias = 0f, verticalBias = -0.4f)

// `.topshade`: 120 dp of ink at 50 % fading out; `.lowshade`: a low darkening only where the words sit.
private val TopShadeHeight = 120.dp
private const val TOP_SHADE = .5f
private val LowShade =
    listOf(0f to 0f, .36f to 0f, .62f to .52f, .84f to .36f, 1f to 0f).map { (at, alpha) ->
        at to VelvetColors.page.copy(alpha = alpha)
    }

/**
 * What the hero stands on, drawn behind the page's list and moving with it: the room (the front title's art blurred
 * into light, crossfading as the pager turns), the heroes' art side by side as the pager has them (opaque to 64 % and
 * then fading into the room), and the two shades. It is the backdrop the hero's glass buttons and the top row frost, so
 * it is drawn here, apart from them: glass never reads a backdrop it is part of.
 */
@Composable
internal fun HeroStage(heroes: ImmutableList<HeroUi>, pager: PagerState, modifier: Modifier = Modifier) {
    val urls = remember(heroes) { heroes.mapNotNull { it.backdrop }.toImmutableList() }
    val rooms = rememberRoomPictures(urls).value
    val front = heroes.getOrNull(pager.currentPage)?.backdrop
    Box(modifier.fillMaxWidth()) {
        Room(rooms[front])
        HeroArts(heroes, pager, Modifier.fillMaxWidth().height(HeroHeight))
    }
}

/**
 * The art of the page in front and its neighbours, each moved by where the pager is, read while drawing: a swipe moves
 * the pictures without recomposing anything. The page that is composed changes only as the pager passes half way.
 */
@Composable
private fun HeroArts(heroes: ImmutableList<HeroUi>, pager: PagerState, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.clipToBounds().shades().artFade()) {
        val width = maxWidth
        val near = pager.currentPage
        for (index in (near - 1).coerceAtLeast(0)..(near + 1).coerceAtMost(heroes.lastIndex)) {
            val hero = heroes[index]
            key(hero.key) {
                HeroArt(
                    hero.backdrop,
                    width,
                    Modifier.fillMaxSize().graphicsLayer {
                        translationX = (index - pager.currentPage - pager.currentPageOffsetFraction) * size.width
                    },
                )
            }
        }
    }
}

@Composable
private fun HeroArt(url: String?, width: Dp, modifier: Modifier = Modifier) {
    if (url == null) return
    Image(
        rememberArtwork(url, width, HeroHeight, ArtworkDecoding.Backdrop, arrives = true),
        contentDescription = null,
        modifier = modifier,
        alignment = ArtAlignment,
        contentScale = ContentScale.Crop,
    )
}

/** The art's mask: solid to [ART_SOLID_TO] of the height, clear at the foot, so the room shows through below. */
private fun Modifier.artFade(): Modifier = graphicsLayer {
    compositingStrategy = CompositingStrategy.Offscreen
}
    .drawWithCache {
        val mask = Brush.verticalGradient(0f to Color.Black, ART_SOLID_TO to Color.Black, 1f to Color.Transparent)
        onDrawWithContent {
            drawContent()
            drawRect(mask, blendMode = BlendMode.DstIn)
        }
    }

/** The top shade, under the status bar and the top row, and the low shade, under the words. Over the art. */
private fun Modifier.shades(): Modifier = drawWithCache {
    val top =
        Brush.verticalGradient(
            0f to VelvetColors.page.copy(alpha = TOP_SHADE),
            1f to Color.Transparent,
            endY = TopShadeHeight.toPx(),
        )
    val low = Brush.verticalGradient(*LowShade.toTypedArray())
    onDrawWithContent {
        drawContent()
        drawRect(top, size = size.copy(height = TopShadeHeight.toPx()))
        drawRect(low)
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
