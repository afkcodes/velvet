package codes.afk.velvet.core.ui

import android.app.ActivityManager
import android.content.Context
import androidx.core.content.getSystemService
import coil3.ImageLoader
import coil3.annotation.ExperimentalCoilApi
import coil3.bitmapFactoryMaxParallelism
import coil3.memory.MemoryCache
import kotlinx.coroutines.Dispatchers

private const val MEGABYTE = 1024L * 1024L

/** What an app may assume when the system will not say its memory class. */
private const val DEFAULT_MEMORY_CLASS_MB = 192

/** Row pictures may take this share of the app's memory class, as Velvet's one cache did before it was split. */
private const val ROW_SHARE = 0.15

/** How many window-sized pictures are kept: the one on screen and the one before it (a cross-fade, a step back). */
private const val SCREENS_KEPT = 2

/** A picture of a quarter of the window or more fills a screen. */
private const val SCREEN_FRACTION = 4

/** Coil's own default; a device with eight cores or more decodes this many at once. */
private const val MOST_DECODES = 4
private const val BYTES_PER_PIXEL = 4

/**
 * What artwork may take on the device it runs on: how many pictures it decodes at once ([decodes]: half the cores, at
 * most four, so a four-core TV keeps two cores for the main and render threads while a row of posters arrives), how
 * many requests read the disk cache or the network at once ([fetches]: twice the cores; the disk cache has one lock,
 * which twenty-odd requests once queued on together), and the two parts of the memory cache ([ArtworkMemoryCache]): row
 * pictures in [rowBytes], screen-filling ones (of [screenFrom] bytes or more) in [screenBytes].
 */
public class ArtworkBudget
internal constructor(
    internal val decodes: Int,
    internal val fetches: Int,
    internal val rowBytes: Long,
    internal val screenBytes: Long,
    internal val screenFrom: Long,
) {
    public companion object {
        /** The budget of the device [context] runs on: its cores, its memory class and its screen. */
        public fun of(context: Context): ArtworkBudget {
            val memoryClass = context.getSystemService<ActivityManager>()?.memoryClass ?: DEFAULT_MEMORY_CLASS_MB
            val screen = context.resources.displayMetrics
            return of(
                cores = Runtime.getRuntime().availableProcessors(),
                memoryClassBytes = memoryClass * MEGABYTE,
                screenWidthPx = screen.widthPixels,
                screenHeightPx = screen.heightPixels,
            )
        }

        /**
         * The budget for [cores], [memoryClassBytes] and a [screenWidthPx] by [screenHeightPx] screen: the screens'
         * part holds [SCREENS_KEPT] pictures the size of the screen, and never more than the rows' part.
         */
        internal fun of(cores: Int, memoryClassBytes: Long, screenWidthPx: Int, screenHeightPx: Int): ArtworkBudget {
            val screen = screenWidthPx.toLong() * screenHeightPx * BYTES_PER_PIXEL
            val rows = (memoryClassBytes * ROW_SHARE).toLong()
            return ArtworkBudget(
                decodes = (cores / 2).coerceIn(1, MOST_DECODES),
                fetches = (cores * 2).coerceAtLeast(2),
                rowBytes = rows,
                screenBytes = (screen * SCREENS_KEPT).coerceAtMost(rows),
                screenFrom = screen / SCREEN_FRACTION,
            )
        }
    }
}

/** The app's one image loader, made to fit [budget]: its memory cache and how much it does at once. */
public fun ImageLoader.Builder.artwork(budget: ArtworkBudget): ImageLoader.Builder =
    bitmapFactoryMaxParallelism(budget.decodes)
        .fetcherCoroutineContext(Dispatchers.IO.limitedParallelism(budget.fetches))
        .memoryCache { ArtworkMemoryCache(budget) }

/**
 * The image loader's memory cache, in two parts that each forget their least recently used pictures: pictures that fill
 * a screen ([screenFrom] bytes or more: backdrops and heroes, megabytes each) in [screens], and the rest (posters,
 * stills, logos, a few hundred kilobytes each) in [rows]. In one cache, each new backdrop on the TV's Home (8 MB at
 * 1080p) pushed out some thirty posters, so a row seen a moment ago was decoded again as focus came back to it; apart,
 * the rows keep their pictures while the backdrops take turns in theirs.
 */
@OptIn(ExperimentalCoilApi::class)
internal class ArtworkMemoryCache(
    private val rows: MemoryCache,
    private val screens: MemoryCache,
    private val screenFrom: Long,
) : MemoryCache {
    constructor(
        budget: ArtworkBudget
    ) : this(
        rows = MemoryCache.Builder().maxSizeBytes(budget.rowBytes).build(),
        screens = MemoryCache.Builder().maxSizeBytes(budget.screenBytes).build(),
        screenFrom = budget.screenFrom,
    )

    override val size: Long
        get() = rows.size + screens.size

    override val initialMaxSize: Long
        get() = rows.initialMaxSize + screens.initialMaxSize

    /** Both parts' limits; a new one keeps their proportion to what they started with. */
    override var maxSize: Long
        get() = rows.maxSize + screens.maxSize
        set(value) {
            val share = value.toDouble() / initialMaxSize
            rows.maxSize = (rows.initialMaxSize * share).toLong()
            screens.maxSize = (screens.initialMaxSize * share).toLong()
        }

    override val keys: Set<MemoryCache.Key>
        get() = rows.keys + screens.keys

    override fun get(key: MemoryCache.Key): MemoryCache.Value? = rows[key] ?: screens[key]

    override fun set(key: MemoryCache.Key, value: MemoryCache.Value) {
        val fillsAScreen = value.image.size >= screenFrom
        (if (fillsAScreen) rows else screens).remove(key)
        if (fillsAScreen) screens[key] = value else rows[key] = value
    }

    override fun remove(key: MemoryCache.Key): Boolean = rows.remove(key) or screens.remove(key)

    /** Trims both parts by the same share, as memory runs low. */
    override fun trimToSize(size: Long) {
        val total = this.size
        if (total <= size) return
        val share = size.toDouble() / total
        rows.trimToSize((rows.size * share).toLong())
        screens.trimToSize((screens.size * share).toLong())
    }

    override fun clear() {
        rows.clear()
        screens.clear()
    }
}
