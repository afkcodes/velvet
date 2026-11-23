package codes.afk.velvet.feature.detail.ui.phone

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toIntSize
import codes.afk.velvet.core.designsystem.component.HeroArtAlignment
import codes.afk.velvet.core.designsystem.flight.CoverTarget
import codes.afk.velvet.core.designsystem.flight.FlightBed
import codes.afk.velvet.core.designsystem.flight.FlightBedLayer
import codes.afk.velvet.core.designsystem.flight.FlightKey
import codes.afk.velvet.core.designsystem.flight.rememberCoverTarget
import codes.afk.velvet.core.designsystem.frost.Room
import codes.afk.velvet.core.designsystem.motion.Arrives
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.ui.HeroLookBaking
import codes.afk.velvet.core.ui.TITLE_ART_SOLID_TO
import codes.afk.velvet.core.ui.TitleHeroHeight
import codes.afk.velvet.core.ui.rememberHeroLook
import codes.afk.velvet.core.ui.rememberRoomPictures
import kotlin.coroutines.CoroutineContext
import kotlinx.collections.immutable.persistentListOf

/** The title's hero: 540 dp from the top of the screen, as Home's is (the mock's `.thero`, the owner, 2026-11-23). */
internal val HeroHeight = TitleHeroHeight

/** The story is pulled up this far into the hero's fade (`.about { margin-top: -42px }`), as Home's first row is. */
internal val StoryPull = 42.dp

/** Where the blur begins: this far above the first line of the words (`--bt`). */
private val BlurAboveWords = 27.dp

// `.topshade`: 120 dp of ink at 50 % fading out, over the art and its blur.
private val TopShadeHeight = 120.dp
private const val TOP_SHADE = .5f

/**
 * Where the hero's words begin, as the hero lays them out: the blur under them is anchored there. It is known once they
 * are laid out and settled (their logo's shape known), and only then: the hero is baked for it once.
 */
@Stable
internal class WordsTop {
    private var top by mutableStateOf<Dp?>(null)
    private var settled by mutableStateOf(false)

    /** The words begin [at] below the hero's top. Only a change is written. */
    fun place(at: Dp) {
        if (top != at) top = at
    }

    /** Whether the words stand where they will stay (their logo has come, or could not). */
    fun settle(done: Boolean) {
        if (settled != done) settled = done
    }

    /** Where the blur begins, 27 dp above the words; null until they are laid out and settled. */
    fun blurTop(): Dp? = top?.takeIf { settled }?.let { (it - BlurAboveWords).coerceAtLeast(0.dp) }
}

/**
 * What the hero stands on, drawn behind the page's list and moving with it: the room (the art blurred into light), the
 * hero's look (the art sharp at the top and softer and darker down to where it fades into the room, `FlowingBlurArt`'s
 * look, baked: [rememberHeroLook]), and the top shade. It is the backdrop the hero's glass buttons frost, so it is
 * drawn here, apart from them.
 *
 * Its picture is [cover], the backdrop of the card that opened the page, when there was one, and otherwise the title's
 * own [art]: the picture tapped is the picture the page opens on and keeps (the owner, 2026-11-23). The look is baked
 * once the words are laid out (the blur is anchored to them) and never changes. Opened with no flight, it fades in
 * once, over `Arrives`. A card's picture flying in ([flight], the page's title) turns into this very look on its way,
 * drawn in a bed over the art and under the top shade, the words and the buttons, and lands on it pixel for pixel:
 * nothing on the hero changes as it lands or after (the owner saw the blur come late, as a flash). The look is baked on
 * [baking], off the main thread.
 */
@Composable
internal fun TitleStage(
    art: String?,
    cover: String?,
    words: WordsTop,
    modifier: Modifier = Modifier,
    flight: FlightKey? = null,
    baking: CoroutineContext = HeroLookBaking,
) {
    val picture = cover ?: art
    val rooms =
        rememberRoomPictures(remember(picture) { picture?.let { persistentListOf(it) } ?: persistentListOf() }).value
    val bed = remember { FlightBed() }
    Box(modifier.fillMaxWidth()) {
        Room(picture?.let { rooms[it] })
        BoxWithConstraints(Modifier.fillMaxWidth().height(HeroHeight).topShade()) {
            val size = IntSize(constraints.maxWidth, constraints.maxHeight)
            val look = rememberHeroLook(picture, size, words::blurTop, TITLE_ART_SOLID_TO, baking)
            val target = rememberCoverTarget(flight, HeroArtAlignment, bed, remember(look) { { look.value } })
            HeroLook(look.value, target, Modifier.fillMaxSize().then(target.modifier))
            FlightBedLayer(bed)
        }
    }
}

/**
 * The hero's [look], drawn as it was baked, pixel for pixel; nothing before it is. It fades in over `Arrives`, once,
 * unless a flyer is in its place or on its way there: then it is simply there under the flyer, which lands on it whole.
 */
@Composable
private fun HeroLook(look: ImageBitmap?, target: CoverTarget, modifier: Modifier = Modifier) {
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(look != null) {
        if (look == null) return@LaunchedEffect
        if (target.covered) alpha.snapTo(1f) else alpha.animateTo(1f, Arrives.fade())
    }
    Spacer(
        modifier
            .graphicsLayer { this.alpha = alpha.value }
            .drawBehind {
                val image = look ?: return@drawBehind
                val own = IntSize(image.width, image.height)
                if (own == size.toIntSize()) drawImage(image) else drawImage(image, dstSize = size.toIntSize())
            }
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
