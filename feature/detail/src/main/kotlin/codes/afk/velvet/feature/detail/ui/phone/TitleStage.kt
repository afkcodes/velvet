package codes.afk.velvet.feature.detail.ui.phone

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.FlowingBlurArt
import codes.afk.velvet.core.designsystem.component.HeroArtAlignment
import codes.afk.velvet.core.designsystem.flight.FlightBed
import codes.afk.velvet.core.designsystem.flight.FlightBedLayer
import codes.afk.velvet.core.designsystem.flight.FlightKey
import codes.afk.velvet.core.designsystem.flight.FootFade
import codes.afk.velvet.core.designsystem.flight.rememberCoverTarget
import codes.afk.velvet.core.designsystem.frost.Room
import codes.afk.velvet.core.designsystem.motion.Arrives
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.ui.ArtworkDecoding
import codes.afk.velvet.core.ui.hasArrived
import codes.afk.velvet.core.ui.rememberArtwork
import codes.afk.velvet.core.ui.rememberRoomPictures
import kotlinx.collections.immutable.persistentListOf

/** The title's hero: 540 dp from the top of the screen, as Home's is (the mock's `.thero`, the owner, 2026-11-23). */
internal val HeroHeight = 540.dp

/** The story is pulled up this far into the hero's fade (`.about { margin-top: -42px }`), as Home's first row is. */
internal val StoryPull = 42.dp

/** Where the blur begins: this far above the first line of the words (`--bt`). */
private val BlurAboveWords = 27.dp

/** The art, its blur and its shade are whole to 60 % of the hero and fade into the room below (`.artwrap`). */
private const val ART_SOLID_TO = .6f

/** The same fade, which a card's picture flying in comes to as it lands. */
private val ArtFade = FootFade(ART_SOLID_TO, 1f)

/** Below Android 12 the art's soft copy is decoded this many times smaller than it is drawn: soft by itself. */
private const val SOFT_SCALE = 10

// `.topshade`: 120 dp of ink at 50 % fading out, over the art and its blur.
private val TopShadeHeight = 120.dp
private const val TOP_SHADE = .5f

/** Where the hero's words begin, as the hero lays them out: the blur under them is anchored there. */
@Stable
internal class WordsTop {
    private var top by mutableStateOf<Dp?>(null)

    /** The words begin [at] below the hero's top. Only a change is written: the art's masks read it. */
    fun place(at: Dp) {
        if (top != at) top = at
    }

    /** Where the blur begins, 27 dp above the words; null until they are laid out. */
    fun blurTop(): Dp? = top?.let { (it - BlurAboveWords).coerceAtLeast(0.dp) }
}

/**
 * What the hero stands on, drawn behind the page's list and moving with it: the room (the art blurred into light), the
 * art sharp at the top and softer and darker down to where it fades into the room ([FlowingBlurArt]), and the top
 * shade. It is the backdrop the hero's glass buttons frost, so it is drawn here, apart from them.
 *
 * Its picture is [cover], the backdrop of the card that opened the page, when there was one, and otherwise the title's
 * own [art]: the picture tapped is the picture the page opens on and keeps (the owner, 2026-11-23), never another the
 * title's detail brings a moment later. The art, its blur and its shade arrive together, once: nothing of them is drawn
 * until the picture has come and the words are laid out (the blur is anchored to them), and then all of it fades in
 * over `Arrives` and never changes. Drawn before the words were known, the art showed sharp and its blur and shade came
 * a moment later, which the owner saw as a flash. The card's picture flies into it ([flight], the page's title): the
 * flyer is drawn in a bed over the art and under the top shade, the words and the buttons, and lets go of it as it
 * lands, so the art's blur comes in then.
 */
@Composable
internal fun TitleStage(
    art: String?,
    cover: String?,
    words: WordsTop,
    modifier: Modifier = Modifier,
    flight: FlightKey? = null,
) {
    val picture = cover ?: art
    val rooms =
        rememberRoomPictures(remember(picture) { picture?.let { persistentListOf(it) } ?: persistentListOf() }).value
    val bed = remember { FlightBed() }
    val ready = remember { HeroReady() }
    val target = rememberCoverTarget(flight, HeroArtAlignment, bed, ArtFade, ready = ready::isShown)
    Box(modifier.fillMaxWidth()) {
        Room(picture?.let { rooms[it] })
        BoxWithConstraints(Modifier.fillMaxWidth().height(HeroHeight).topShade()) {
            HeroArt(picture, maxWidth, words, ready, Modifier.fillMaxSize().then(target.modifier))
            FlightBedLayer(bed)
        }
    }
}

/** Whether the hero's art, blur and shade are ready to be shown together: read by a flight landing on it. */
@Stable
private class HeroReady {
    var shown by mutableStateOf(false)

    fun isShown(): Boolean = shown
}

@Composable
private fun HeroArt(url: String?, width: Dp, words: WordsTop, ready: HeroReady, modifier: Modifier = Modifier) {
    val soft =
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S)
            rememberArtwork(url, width / SOFT_SCALE, HeroHeight / SOFT_SCALE)
        else null
    val art = rememberArtwork(url, width, HeroHeight, ArtworkDecoding.Backdrop)
    val arrived = art.hasArrived() && soft?.hasArrived() != false
    val shown = arrived && words.blurTop() != null
    SideEffect { ready.shown = shown }
    FlowingBlurArt(
        art = art,
        blurTop = words::blurTop,
        modifier = modifier.arrivesWith(shown),
        softArt = soft,
        alignment = HeroArtAlignment,
        ready = arrived,
        solidTo = ART_SOLID_TO,
    )
}

/**
 * Nothing until [shown], then all of it over `Arrives`, once. A layer at no opacity is not drawn, but what is in it is
 * still recorded: the art's blur is baked from what it draws.
 */
@Composable
private fun Modifier.arrivesWith(shown: Boolean): Modifier {
    val alpha = remember { Animatable(if (shown) 1f else 0f) }
    LaunchedEffect(shown) { if (shown) alpha.animateTo(1f, Arrives.fade()) }
    return graphicsLayer { this.alpha = alpha.value }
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
 * nothing. Once the hero has scrolled away, the stage is put above the screen.
 */
internal fun Modifier.followHero(list: LazyListState, heroKey: String): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout(placeable.width, placeable.height) {
        val hero = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == heroKey }
        placeable.place(0, hero?.offset ?: -placeable.height)
    }
}
