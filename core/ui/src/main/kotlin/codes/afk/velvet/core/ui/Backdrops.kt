package codes.afk.velvet.core.ui

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.core.content.getSystemService
import codes.afk.velvet.core.common.traced
import codes.afk.velvet.core.common.tracedAsync
import codes.afk.velvet.core.designsystem.component.Shade
import codes.afk.velvet.core.designsystem.component.bakeShadedArt
import codes.afk.velvet.core.designsystem.theme.VelvetColors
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
import kotlin.coroutines.CoroutineContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * On a lean device a backdrop is made at most this large for a screen of 1920 x 1080 pixels (and in proportion for any
 * other): the long edge.
 */
private const val LEAN_LONG_EDGE = 1280f

/** ...and the short edge. */
private const val LEAN_SHORT_EDGE = 720f

/** The latest backdrops baked: the one shown, the one before it, and one more, so a step back finds its own. */
private const val BACKDROPS_KEPT = 3

/**
 * A device with less memory than this is lean. A television sold with 2 GB tells apps of 1.8 to 1.9 GB (the Sony: about
 * 1.9), one with 3 GB of 2.7 to 2.9: two and a half lies between the two.
 */
private const val LEAN_MEMORY_BYTES = 5L * 1024 * 1024 * 1024 / 2

/**
 * Whether this device is lean for pictures that fill a screen, by what it can do rather than its Android version: it
 * runs 32-bit code only ([has64BitAbi] false: the Sony, the Fire TV Sticks), says it is low on memory ([lowRam]), or
 * has less than 2.5 GB ([memoryBytes]). A 64-bit television with 3 GB is not, on Android 9 or 14. Pure.
 */
internal fun isLean(has64BitAbi: Boolean, lowRam: Boolean, memoryBytes: Long): Boolean =
    !has64BitAbi || lowRam || memoryBytes in 1 until LEAN_MEMORY_BYTES

/**
 * Whether a TV's backdrop is baked with its shades into one picture ([bakeShadedArt]) on Android [sdk]: below Android
 * 12, where its art has no soft focus; from 12 the soft focus is a GPU blur a bake would not match, and the art is
 * drawn live. A matter of looking the same, not of what the device can do: how large it is made is [backdropPixels]'s.
 * Pure.
 */
internal fun bakesBackdrop(sdk: Int): Boolean = sdk < Build.VERSION_CODES.S

/** Whether this device bakes a TV's backdrop with its shades ([bakesBackdrop]). */
public val BackdropIsBaked: Boolean
    get() = bakesBackdrop(Build.VERSION.SDK_INT)

/**
 * The one decision of how large a TV's backdrop is decoded (and, on Home, baked): [box] pixels, the size it is drawn
 * at, on a capable device; on a [lean] one, scaled down so a screen of [screen] would be at most 1280 x 720 (two thirds
 * of a 1080p screen each way, 44 % of its pixels), and drawn scaled up with filtering. Fewer pixels to keep in memory,
 * to upload and to read each frame. Pure.
 */
internal fun backdropPixels(box: IntSize, screen: IntSize, lean: Boolean): IntSize {
    if (!lean || box.width <= 0 || box.height <= 0) return box
    val long = max(screen.width, screen.height).toFloat()
    val short = min(screen.width, screen.height).toFloat()
    val scale = min(1f, min(LEAN_LONG_EDGE / long, LEAN_SHORT_EDGE / short))
    return IntSize((box.width * scale).roundToInt(), (box.height * scale).roundToInt())
}

private fun Context.isLean(): Boolean {
    val activities = getSystemService<ActivityManager>()
    val memory = ActivityManager.MemoryInfo().also { activities?.getMemoryInfo(it) }
    return isLean(
        has64BitAbi = Build.SUPPORTED_64_BIT_ABIS.isNotEmpty(),
        lowRam = activities?.isLowRamDevice == true,
        memoryBytes = memory.totalMem,
    )
}

/** The pixels a TV backdrop drawn [width] by [height] is made at on this device ([backdropPixels]). */
@Composable
public fun rememberBackdropPixels(width: Dp, height: Dp): IntSize {
    val context = LocalContext.current
    val lean = remember(context) { context.isLean() }
    val density = LocalDensity.current
    val screen = LocalWindowInfo.current.containerSize
    return remember(width, height, density, screen, lean) {
        val box = with(density) { IntSize(width.roundToPx(), height.roundToPx()) }
        backdropPixels(box, screen, lean)
    }
}

/**
 * The picture at [url] for a TV backdrop drawn [width] by [height]: as [rememberArtwork], decoded at the size this
 * device makes backdrops ([rememberBackdropPixels]) and drawn at the size it is given.
 */
@Composable
public fun rememberBackdropArt(url: String?, width: Dp, height: Dp, arrives: Boolean = false): Painter {
    val pixels = rememberBackdropPixels(width, height)
    return rememberAsyncArtworkAt(url, pixels.width, pixels.height, arrives)
}

/** Where backdrops are baked: off the main thread. A test passes its own. */
public val BackdropBaking: CoroutineContext = Dispatchers.Default

/**
 * Where a screen's backdrops are baked, as a screen parameter: a [CoroutineContext] is an interface, so Compose can't
 * tell it is stable; this holder never changes, so a screen that takes it keeps only stable parameters.
 */
@Immutable
public class BackdropBaker(public val context: CoroutineContext) {
    public companion object {
        /** Off the main thread, [BackdropBaking]. */
        public val Default: BackdropBaker = BackdropBaker(BackdropBaking)
    }
}

/**
 * How a backdrop is baked: where its art is anchored ([alignment], as its `HeroArt`'s), its [shades], and the [ground]
 * they fade it into (the paper's `bg`, or the stage's).
 */
@Immutable
public data class BackdropLook(
    val alignment: Alignment,
    val shades: List<Shade>,
    val ground: Color = VelvetColors.page,
)

/** A backdrop with its shades baked in ([picture]), or one whose art cannot be had ([picture] null). */
@Immutable public class BakedBackdrop(public val picture: ImageBitmap?)

/**
 * The backdrop at [url] baked to [look] ([bakeShadedArt]) at [pixels], off the main thread on [baking], into graphics
 * memory: one opaque picture to draw where the art and its shades were two passes. Null until it is baked. One baked a
 * moment ago (the latest [BACKDROPS_KEPT], by address, size and look) is there at once; otherwise it is baked once the
 * asker has waited [restFirstMillis] (focus resting on a title), so a title focus only passes over is never baked. An
 * asker that goes away (focus moved on) cancels its bake.
 */
@Composable
public fun rememberBakedBackdrop(
    url: String,
    pixels: IntSize,
    look: BackdropLook,
    restFirstMillis: Long,
    baking: CoroutineContext = BackdropBaking,
): State<BakedBackdrop?> {
    val context = LocalPlatformContext.current
    val key = remember(url, pixels, look) { BakeKey(url, pixels, look) }
    return produceState(BakedBackdrops.kept(key), key, baking) {
        if (value != null) return@produceState
        delay(restFirstMillis)
        value = BakedBackdrops.bake(context, key, baking)
    }
}

private data class BakeKey(val url: String, val pixels: IntSize, val look: BackdropLook)

/** The backdrops baked, the latest few kept (pictures only: art that could not be had is asked for again). */
private object BakedBackdrops {
    private val kept = LruCache<BakeKey, BakedBackdrop>(BACKDROPS_KEPT)

    fun kept(key: BakeKey): BakedBackdrop? = kept.get(key)

    /** Traced as `art.backdrop.read` (the art from the image loader) and `art.backdrop.bake` (the bake and upload). */
    suspend fun bake(context: PlatformContext, key: BakeKey, baking: CoroutineContext): BakedBackdrop {
        val art = tracedAsync("art.backdrop.read") { read(context, key) } ?: return BakedBackdrop(null)
        return withContext(baking) {
            traced("art.backdrop.bake") {
                val look = key.look
                val baked =
                    bakeShadedArt(
                        art,
                        key.pixels.width,
                        key.pixels.height,
                        look.alignment,
                        look.shades,
                        ground = look.ground,
                    )
                BakedBackdrop(baked.inGraphicsMemory().asImageBitmap()).also { kept.put(key, it) }
            }
        }
    }

    /**
     * The art in software at the size it is baked (never larger), read from the disk cache when it is there; not kept
     * in the memory cache, where only the baked picture is needed.
     */
    private suspend fun read(context: PlatformContext, key: BakeKey): Bitmap? {
        val request =
            ImageRequest.Builder(context)
                .data(key.url)
                .size(Size(key.pixels.width, key.pixels.height))
                .scale(Scale.FILL)
                .precision(Precision.INEXACT)
                .allowHardware(false)
                .memoryCachePolicy(CachePolicy.READ_ONLY)
                .build()
        return (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image?.toBitmap()
    }

    /**
     * The baked picture moved into graphics memory, so the screen draws it with no upload of its own, and the software
     * copy freed; where that cannot be, the software copy, uploaded now rather than in the first frame that draws it.
     */
    private fun Bitmap.inGraphicsMemory(): Bitmap {
        val moved = copy(Bitmap.Config.HARDWARE, false) ?: return also { it.prepareToDraw() }
        recycle()
        return moved
    }
}
