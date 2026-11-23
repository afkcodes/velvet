package codes.afk.velvet.feature.detail.ui.phone

import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.FlowingBlurArt
import codes.afk.velvet.core.designsystem.flight.FlightBed
import codes.afk.velvet.core.designsystem.flight.FlightBedLayer
import codes.afk.velvet.core.designsystem.flight.FlightKey
import codes.afk.velvet.core.designsystem.flight.FootFade
import codes.afk.velvet.core.designsystem.flight.rememberCoverTarget
import codes.afk.velvet.core.designsystem.frost.Room
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.ui.ArtworkDecoding
import codes.afk.velvet.core.ui.hasArrived
import codes.afk.velvet.core.ui.rememberArtwork
import codes.afk.velvet.core.ui.rememberRoomPictures
import kotlinx.collections.immutable.persistentListOf

/** The title's hero: 560 dp from the top of the screen, the mock's `.thero`. */
internal val HeroHeight = 560.dp

/** Where the blur begins: this far above the first line of the words (`--bt`). */
private val BlurAboveWords = 27.dp

/** The art, its blur and its shade are whole to 60 % of the hero and fade into the room below (`.artwrap`). */
private const val ART_SOLID_TO = .6f

/** The same fade, which a card's picture flying in comes to as it lands. */
private val ArtFade = FootFade(ART_SOLID_TO, 1f)

/** Below Android 12 the art's soft copy is decoded this many times smaller than it is drawn: soft by itself. */
private const val SOFT_SCALE = 10

/** Where the picture is anchored: `object-position: 50% 30%`, as an alignment bias (-1 to 1). */
private val ArtAlignment = BiasAlignment(horizontalBias = 0f, verticalBias = -.4f)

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
 * shade. It is the backdrop the hero's glass buttons frost, so it is drawn here, apart from them. Until the title's own
 * art has arrived it shows [cover], the picture of the card that opened the page.
 *
 * The card's picture flies into the art ([flight], the page's title): the flyer is drawn in a bed over the art and
 * under the top shade, the words and the buttons, and lets go of it as it lands, so the art's blur comes in then.
 */
@Composable
internal fun TitleStage(
    art: String?,
    cover: String?,
    words: WordsTop,
    modifier: Modifier = Modifier,
    flight: FlightKey? = null,
) {
    val rooms = rememberRoomPictures(remember(art) { art?.let { persistentListOf(it) } ?: persistentListOf() }).value
    val bed = remember { FlightBed() }
    val target = rememberCoverTarget(flight, ArtAlignment, bed, ArtFade)
    Box(modifier.fillMaxWidth()) {
        Room(art?.let { rooms[it] })
        BoxWithConstraints(Modifier.fillMaxWidth().height(HeroHeight).topShade()) {
            HeroArt(art, cover, maxWidth, words::blurTop, Modifier.fillMaxSize().then(target.modifier))
            FlightBedLayer(bed)
        }
    }
}

@Composable
private fun HeroArt(url: String?, cover: String?, width: Dp, blurTop: () -> Dp?, modifier: Modifier = Modifier) {
    val soft =
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S)
            rememberArtwork(url, width / SOFT_SCALE, HeroHeight / SOFT_SCALE)
        else null
    // With a card's picture standing in, the art takes its place whole when it has come, rather than fading in over it.
    val art = rememberArtwork(url, width, HeroHeight, ArtworkDecoding.Backdrop, arrives = cover == null)
    val stand = rememberArtwork(cover, width, HeroHeight, ArtworkDecoding.Backdrop)
    val arrived = art.hasArrived()
    FlowingBlurArt(
        art = if (arrived || cover == null) art else stand,
        blurTop = blurTop,
        modifier = modifier,
        softArt = soft,
        alignment = ArtAlignment,
        ready = arrived && soft?.hasArrived() != false,
        solidTo = ART_SOLID_TO,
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
 * nothing. Once the hero has scrolled away, the stage is put above the screen.
 */
internal fun Modifier.followHero(list: LazyListState, heroKey: String): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout(placeable.width, placeable.height) {
        val hero = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == heroKey }
        placeable.place(0, hero?.offset ?: -placeable.height)
    }
}
