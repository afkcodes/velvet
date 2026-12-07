package codes.afk.velvet.core.ui

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.common.traced
import codes.afk.velvet.core.common.tracedAsync
import codes.afk.velvet.core.designsystem.component.HeroArtBase
import codes.afk.velvet.core.designsystem.component.bakeLook
import codes.afk.velvet.core.designsystem.component.prepareHeroArt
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
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A title page's hero: 540 dp from the top of the screen, as Home's is (ADR 0015). */
public val TitleHeroHeight: Dp = 540.dp

/** The title page's art, its blur and its shade are whole to 60 % of the hero, then fade into the room (`.artwrap`). */
public const val TITLE_ART_SOLID_TO: Float = .6f

/** The title page's logo is at most this wide (the mock's `.tcopy .logo`). */
public val TitleLogoWidth: Dp = 240.dp

/** The title page's logo is at most this tall. */
public val TitleLogoHeight: Dp = 84.dp

/**
 * Where the heroes' looks are baked: off the main thread. A test passes its own, so the screen it captures has them.
 */
public val HeroLookBaking: CoroutineContext = Dispatchers.Default

/** The latest art made ready: the card just pressed. */
private const val BASES = 1

/** The latest looks baked: a title opened again finds its own. */
private const val LOOKS = 2

/**
 * A title page's hero as it is drawn, over the art at [url] and [size] pixels: the art and its flowing blur, baked
 * whole in software ([bakeLook]) with the blur beginning where [blurTop] says (null until the words are laid out and
 * settled), on [baking]. The words' first settled place is the one it keeps: the hero arrives once and never changes
 * after (ADR 0015). Null until it is baked. A card pressed a moment ago has made the heavy part already
 * ([rememberHeroLookPrewarm]); then it takes a few milliseconds. The same picture is the hero's and the flight's: a
 * card's picture flying in turns into it and lands on it pixel for pixel.
 */
@Composable
public fun rememberHeroLook(
    url: String?,
    size: IntSize,
    blurTop: () -> Dp?,
    solidTo: Float,
    baking: CoroutineContext = HeroLookBaking,
): State<ImageBitmap?> {
    val context = LocalPlatformContext.current
    val density = LocalDensity.current
    val top = rememberUpdatedState(blurTop)
    return produceState<ImageBitmap?>(null, url, size, solidTo, density, baking) {
        if (url == null || size.width <= 0 || size.height <= 0) return@produceState
        val first = snapshotFlow { top.value() }.filterNotNull().first()
        // The frame that settled the words lays them out after it is composed: where they stand is known in the next.
        withFrameNanos {}
        val anchor = top.value() ?: first
        val key = HeroArtKey(url, size.width, size.height, density.density)
        value = HeroLooks.look(context, key, with(density) { anchor.toPx() }, solidTo, baking)?.asImageBitmap()
    }
}

/**
 * What a card that opens a title does as a finger lands on it, before it is tapped: it gets the title page's hero ready
 * (the art read at the hero's size and blurred, [HeroArtBase]) and its logo, off the main thread, as the player warms
 * its first frame. By the time the card's picture takes off, the hero's look is a few milliseconds from baked, and the
 * logo is in memory, so the page's words stand where they will stay from its first frame. [cover] is what the card
 * hands its page. Off a stage, nothing flies and this does nothing.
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

private data class LookKey(val art: HeroArtKey, val blurTop: Int, val solidTo: Float)

/**
 * The heroes' art made ready and the looks baked from it, the latest few in memory: a title page opened from a card
 * pressed a moment ago finds its art ready, and one opened again finds its look. Art being made is waited for, not made
 * twice. Each is the image loader's picture, read in software at the hero's size.
 */
private object HeroLooks {
    private val bases = LruCache<HeroArtKey, HeroArtBase>(BASES)
    private val looks = LruCache<LookKey, Bitmap>(LOOKS)
    private val making = ConcurrentHashMap<HeroArtKey, Job>()

    /** Starts making [key]'s art ready in [scope], unless it is ready or being made. */
    fun prepare(scope: CoroutineScope, context: PlatformContext, key: HeroArtKey, baking: CoroutineContext) {
        if (bases.get(key) != null || making.containsKey(key)) return
        val job = scope.launch(start = CoroutineStart.LAZY) { make(context, key, baking) }
        making[key] = job
        job.invokeOnCompletion { making.remove(key, job) }
        job.start()
    }

    /** [key]'s look with its blur beginning [blurTopPx] down; null if its art cannot be had. */
    suspend fun look(
        context: PlatformContext,
        key: HeroArtKey,
        blurTopPx: Float,
        solidTo: Float,
        baking: CoroutineContext,
    ): Bitmap? {
        val wanted = LookKey(key, blurTopPx.roundToInt(), solidTo)
        return looks.get(wanted) ?: bake(context, wanted, baking)?.also { looks.put(wanted, it) }
    }

    /**
     * The look for [wanted], from its art: made ready already, being made (waited for), or made now. The bake is traced
     * as `art.hero.bake`.
     */
    private suspend fun bake(context: PlatformContext, wanted: LookKey, baking: CoroutineContext): Bitmap? {
        making[wanted.art]?.join()
        val base = bases.get(wanted.art) ?: make(context, wanted.art, baking)
        return base?.let {
            withContext(baking) { traced("art.hero.bake") { it.bakeLook(wanted.blurTop.toFloat(), wanted.solidTo) } }
        }
    }

    /** The art read (`art.hero.read`) and made ready (`art.hero.prepare`). */
    private suspend fun make(context: PlatformContext, key: HeroArtKey, baking: CoroutineContext): HeroArtBase? {
        val art = tracedAsync("art.hero.read") { read(context, key) } ?: return null
        return withContext(baking) {
                traced("art.hero.prepare") { prepareHeroArt(art.readable(), key.width, key.height, key.density) }
            }
            .also { bases.put(key, it) }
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
}
