package codes.afk.velvet.core.ui

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.common.traced
import codes.afk.velvet.core.common.tracedAsync
import codes.afk.velvet.core.designsystem.component.HeroArtAlignment
import codes.afk.velvet.core.designsystem.component.Shade
import codes.afk.velvet.core.designsystem.component.ShadeEdge
import codes.afk.velvet.core.designsystem.component.ShadeStop
import codes.afk.velvet.core.designsystem.component.bakeShadedArt
import codes.afk.velvet.core.designsystem.flight.LocalFlightPage
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.size.Precision
import coil3.size.Scale
import coil3.size.Size
import coil3.toBitmap
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A title page's hero on the phone: 500 dp from the top of the screen (the phone title mock's `.pt-hero`). */
public val TitleHeroHeight: Dp = 500.dp

/** The title page's logo is at most this wide (the mock's `.pt-logo`)... */
public val TitleLogoWidth: Dp = 264.dp

/** ...and this tall. */
public val TitleLogoHeight: Dp = 70.dp

/**
 * Where the heroes' looks are baked: off the main thread. A test passes its own, so the screen it captures has them.
 */
public val HeroLookBaking: CoroutineContext = Dispatchers.Default

// The phone title mock's `.pt-hero`: black at 55 % under the status bar and the top row, clear 132 dp down (`.top`);
// and over the lowest 72 % the ground the hero fades into (`.foot`: whole to 4 %, 80 % at 38 %, 45 % at 66 %, clear at
// its top), counted from the foot.
private val TopShade = 132.dp
private const val TOP_SHADE = .55f
private const val FOOT = .72f
private val FootStops = listOf(0f to 1f, .04f to 1f, .38f to .8f, .66f to .45f, 1f to 0f)

/** The latest art made ready: the card just pressed. */
private const val BASES = 1

/** The latest looks baked: a title opened again finds its own. */
private const val LOOKS = 2

/**
 * A title page's hero as it is drawn on the phone, over the art at [url] at [size] pixels: the art cut to fill it as
 * Home's tiles cut it ([HeroArtAlignment]), the top shade and the foot fading into [ground] (the stage's ink), baked
 * whole into one opaque picture in software ([bakeShadedArt]) on [baking], and moved into graphics memory. Null until
 * it is baked. A card pressed a moment ago has read the art already ([rememberHeroLookPrewarm]); then it takes a few
 * milliseconds. The same picture is the hero's and the flight's: a card's picture flying in turns into it and lands on
 * it pixel for pixel.
 */
@Composable
public fun rememberHeroLook(
    url: String?,
    size: IntSize,
    ground: Color,
    baking: CoroutineContext = HeroLookBaking,
): State<ImageBitmap?> {
    val context = LocalPlatformContext.current
    val density = LocalDensity.current
    return produceState<ImageBitmap?>(null, url, size, ground, density, baking) {
        if (url == null || size.width <= 0 || size.height <= 0) return@produceState
        val key = HeroArtKey(url, size.width, size.height, density.density)
        value = HeroLooks.look(context, key, ground, baking)?.asImageBitmap()
    }
}

/**
 * What a card that opens a title does as a finger lands on it, before it is tapped: it gets the title page's hero ready
 * (the art read at the hero's size) and its logo, off the main thread, as the player warms its first frame. By the time
 * the card's picture takes off, the hero's look is a few milliseconds from baked, and the logo is in memory, so the
 * page's words stand where they will stay from its first frame. [cover] is what the card hands its page. Off a stage,
 * nothing flies and this does nothing.
 */
@Composable
public fun rememberHeroLookPrewarm(cover: String?, logo: String?): () -> Unit {
    val onStage = LocalFlightPage.current != null
    val context = LocalPlatformContext.current
    val density = LocalDensity.current
    val window = LocalWindowInfo.current
    val scope = rememberCoroutineScope()
    return remember(onStage, cover, logo, context, density, window, scope) {
        {
            if (onStage && cover != null) {
                val height = with(density) { TitleHeroHeight.roundToPx() }
                val key = HeroArtKey(cover, window.containerSize.width, height, density.density)
                HeroLooks.prepare(scope, context, key, HeroLookBaking)
            }
            if (onStage && logo != null)
                prefetchArtwork(context, density, logo, TitleLogoWidth, TitleLogoHeight, ArtworkKind.Logo)
        }
    }
}

/** A hero's art: where it comes from, and the size and density it is made at. */
internal data class HeroArtKey(val url: String, val width: Int, val height: Int, val density: Float)

private data class LookKey(val art: HeroArtKey, val ground: Int)

/** The shades of a hero [heightPx] tall at [density]: the top shade in black, the foot in the ground. */
internal fun heroShades(heightPx: Int, density: Float): List<Shade> {
    val topReach = (TopShade.value * density / heightPx).coerceIn(0f, 1f)
    return listOf(
        Shade(
            ShadeEdge.Top,
            listOf(ShadeStop(0f, TOP_SHADE), ShadeStop(topReach, 0f), ShadeStop(1f, 0f)),
            color = Color.Black,
        ),
        Shade(
            ShadeEdge.Bottom,
            FootStops.map { (at, alpha) -> ShadeStop(at * FOOT, alpha) } + ShadeStop(1f, 0f),
        ),
    )
}

/**
 * The heroes' art made ready and the looks baked from it, the latest few in memory: a title page opened from a card
 * pressed a moment ago finds its art ready, and one opened again finds its look. Art being made is waited for, not made
 * twice. Each is the image loader's picture, read in software at the hero's size.
 */
private object HeroLooks {
    private val bases = LruCache<HeroArtKey, Bitmap>(BASES)
    private val looks = LruCache<LookKey, Bitmap>(LOOKS)
    private val making = ConcurrentHashMap<HeroArtKey, Job>()

    /** Starts reading [key]'s art, unless it is read or being read. */
    fun prepare(scope: CoroutineScope, context: PlatformContext, key: HeroArtKey, baking: CoroutineContext) {
        if (bases.get(key) != null || making.containsKey(key)) return
        val job = scope.launch(start = CoroutineStart.LAZY) { make(context, key, baking) }
        making[key] = job
        job.invokeOnCompletion { making.remove(key, job) }
        job.start()
    }

    /** [key]'s look over [ground]; null if its art cannot be had. */
    suspend fun look(context: PlatformContext, key: HeroArtKey, ground: Color, baking: CoroutineContext): Bitmap? {
        val wanted = LookKey(key, ground.toArgb())
        return looks.get(wanted) ?: bake(context, wanted, ground, baking)?.also { looks.put(wanted, it) }
    }

    /** The look for [wanted], from its art: read already, being read (waited for), or read now. Traced. */
    private suspend fun bake(
        context: PlatformContext,
        wanted: LookKey,
        ground: Color,
        baking: CoroutineContext,
    ): Bitmap? {
        making[wanted.art]?.join()
        val base = bases.get(wanted.art) ?: make(context, wanted.art, baking) ?: return null
        val art = wanted.art
        return withContext(baking) {
            traced("art.hero.bake") {
                val shades = heroShades(art.height, art.density)
                bakeShadedArt(base, art.width, art.height, HeroArtAlignment, shades, ground = ground).inGraphicsMemory()
            }
        }
    }

    /** The art read (`art.hero.read`) in software at the hero's size, and kept for its bake. */
    private suspend fun make(context: PlatformContext, key: HeroArtKey, baking: CoroutineContext): Bitmap? {
        val art = tracedAsync("art.hero.read") { read(context, key) } ?: return null
        return withContext(baking) { art.readable() }.also { bases.put(key, it) }
    }

    /**
     * The art in software, at the size it is kept (never made larger: the bake draws it to the hero's size): the image
     * loader's, from memory if it is there, not kept there.
     */
    private suspend fun read(context: PlatformContext, key: HeroArtKey): Bitmap? {
        val request =
            ImageRequest.Builder(context)
                .data(key.url)
                .size(Size(key.width, key.height))
                .scale(Scale.FILL)
                .precision(Precision.INEXACT)
                .allowHardware(false)
                .memoryCachePolicy(CachePolicy.READ_ONLY)
                .build()
        return (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image?.toBitmap()
    }

    /** Pixels the bake can read: a picture in graphics memory (another screen's) is copied out of it. */
    private fun Bitmap.readable(): Bitmap =
        if (config == Bitmap.Config.HARDWARE) copy(Bitmap.Config.ARGB_8888, false) else this

    /**
     * The baked look moved into graphics memory, so the page draws it with no upload of its own; where that cannot be,
     * the software copy, uploaded now rather than in the first frame that draws it.
     */
    private fun Bitmap.inGraphicsMemory(): Bitmap {
        val moved = copy(Bitmap.Config.HARDWARE, false) ?: return also { it.prepareToDraw() }
        recycle()
        return moved
    }
}
