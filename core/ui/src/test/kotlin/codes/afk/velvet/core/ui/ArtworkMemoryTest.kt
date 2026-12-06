package codes.afk.velvet.core.ui

import android.content.Context
import android.graphics.Bitmap
import androidx.core.graphics.createBitmap
import androidx.test.core.app.ApplicationProvider
import coil3.Canvas
import coil3.EventListener
import coil3.Image
import coil3.ImageLoader
import coil3.Uri
import coil3.asImage
import coil3.decode.DataSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.memory.MemoryCache
import coil3.request.ImageRequest
import coil3.request.Options
import coil3.request.allowHardware
import coil3.request.bitmapConfig
import coil3.size.Scale
import coil3.size.pxOrElse
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

private const val MB = 1024L * 1024L

/** The browse the trace of the owner's TV recorded, about: four rows, eight posters in view, focus on four of each. */
private const val ROWS = 4
private const val IN_VIEW = 8
private const val FOCUSED = 4

/**
 * What the image loader keeps in memory and how much it does at once, fitted to the device ([ArtworkBudget]), and what
 * that means for a Home browsed twice on a 1080p TV: the second time, every row picture (posters, their light's copies,
 * logos, the hero's poster before its detail) is in memory and nothing of them is decoded again. Only the backdrops,
 * one per title focused and 8 MB each, take turns in their own part.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ArtworkMemoryTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    /** The owner's TV: four slow cores, a 192 MB memory class, 1920 x 1080. */
    private val tv =
        ArtworkBudget.of(cores = 4, memoryClassBytes = 192 * MB, screenWidthPx = 1920, screenHeightPx = 1080)

    @Test
    fun aFourCoreTvDecodesTwoPicturesAtOnceAndKeepsTwoScreensBesideItsRows() {
        assertEquals("two cores left for the main and render threads", 2, tv.decodes)
        assertEquals(8, tv.fetches)
        assertEquals("15 % of the memory class", 30_198_988L, tv.rowBytes)
        assertEquals("two 1920 x 1080 pictures", 16_588_800L, tv.screenBytes)
        assertEquals("a quarter of the screen", 2_073_600L, tv.screenFrom)
    }

    @Test
    fun anEightCorePhoneDecodesFourAtOnce() {
        val poco = ArtworkBudget.of(cores = 8, memoryClassBytes = 256 * MB, screenWidthPx = 1080, screenHeightPx = 2400)
        assertEquals(4, poco.decodes)
        assertEquals(16, poco.fetches)
        assertEquals(2L * 1080 * 2400 * 4, poco.screenBytes)
    }

    @Test
    fun theScreensPartIsNeverLargerThanTheRowsPart() {
        val small = ArtworkBudget.of(cores = 2, memoryClassBytes = 64 * MB, screenWidthPx = 3840, screenHeightPx = 2160)
        assertEquals(1, small.decodes)
        assertEquals(small.rowBytes, small.screenBytes)
    }

    @Test
    fun backdropsTakeTurnsInTheirOwnPartAndNeverPushOutTheRows() {
        val cache = ArtworkMemoryCache(tv)
        val posters = List(IN_VIEW) { MemoryCache.Key("poster$it") }
        posters.forEach { cache[it] = MemoryCache.Value(Sized(212, 318)) }
        repeat(ROWS * FOCUSED) { cache[MemoryCache.Key("backdrop$it")] = MemoryCache.Value(Sized(1920, 1080)) }

        assertTrue("every poster stays", posters.all { cache[it] != null })
        assertEquals("the posters and the last two backdrops", IN_VIEW * 212L * 318 * 4 + tv.screenBytes, cache.size)
    }

    @Test
    fun aPictureThatChangesSizeMovesToItsPart() {
        val cache = ArtworkMemoryCache(tv)
        val key = MemoryCache.Key("art")
        cache[key] = MemoryCache.Value(Sized(1920, 1080))
        cache[key] = MemoryCache.Value(Sized(212, 318))
        assertEquals(212L * 318 * 4, cache.size)
        assertTrue(cache.remove(key))
        assertEquals(0L, cache.size)
    }

    @Test
    fun runningLowOnMemoryTrimsBothParts() {
        val cache = ArtworkMemoryCache(tv)
        repeat(IN_VIEW) { cache[MemoryCache.Key("poster$it")] = MemoryCache.Value(Sized(212, 318)) }
        cache[MemoryCache.Key("backdrop")] = MemoryCache.Value(Sized(1920, 1080))
        cache.trimToSize(cache.size / 2)
        assertTrue(cache.size <= (IN_VIEW * 212L * 318 * 4 + 1920L * 1080 * 4) / 2)
    }

    @Test
    fun browsingHomeTwiceFindsEveryRowPictureInMemoryTheSecondTime() {
        val decoded = mutableListOf<String>()
        val loader =
            ImageLoader.Builder(context)
                .artwork(tv)
                .components { add(SizedFetcher.Factory) }
                .eventListener(
                    object : EventListener() {
                        override fun fetchStart(request: ImageRequest, fetcher: Fetcher, options: Options) {
                            decoded += kindOf(request, options)
                        }
                    }
                )
                .coroutineContext(Dispatchers.Unconfined)
                .fetcherCoroutineContext(Dispatchers.Unconfined)
                .decoderCoroutineContext(Dispatchers.Unconfined)
                .interceptorCoroutineContext(Dispatchers.Unconfined)
                .build()
        val analysis = CoilArtworkAnalysis(context, loader)

        browse(loader, analysis)
        val first = decoded.groupingBy { it }.eachCount()
        decoded.clear()
        browse(loader, analysis)
        val second = decoded.groupingBy { it }.eachCount()

        val titles = ROWS * FOCUSED
        assertEquals(
            mapOf(
                "poster" to ROWS * IN_VIEW,
                "light" to titles,
                "hero poster" to titles,
                "backdrop" to titles,
                "logo" to titles,
                "logo darkness" to titles,
            ),
            first,
        )
        // A backdrop pushed out of its part may still be found while it is held (the memory cache's weak references).
        assertEquals("nothing but backdrops is decoded again", emptyMap<String, Int>(), second - "backdrop")
    }

    @Test
    fun theLoaderAndEveryPictureDecodeIntoGraphicsMemory() {
        val loader = ImageLoader.Builder(context).artwork(tv).build()
        val poster = artworkRequest(context, "https://img.example.net/p.jpg", 212, 318, arrives = false)
        val resolved = poster.newBuilder().defaults(loader.defaults).build()
        assertTrue(resolved.allowHardware)
        assertEquals(Bitmap.Config.HARDWARE, resolved.bitmapConfig)
    }

    /**
     * Home on the TV as the composables load it: each row's posters in view, then for each title focus moves to, the
     * light's copy, the hero's backdrop (the poster until the title's detail arrives, then its backdrop), its logo and
     * whether the logo is dark.
     */
    private fun browse(loader: ImageLoader, analysis: ArtworkAnalysis) = runBlocking {
        suspend fun load(request: ImageRequest) = loader.execute(request)
        repeat(ROWS) { row ->
            repeat(IN_VIEW) { card -> load(artworkRequest(context, poster(row, card), 212, 318, arrives = false)) }
            repeat(FOCUSED) { card ->
                load(haloRequest(context, poster(row, card), 7, 10))
                load(artworkRequest(context, poster(row, card), 1920, 1080, arrives = false))
                load(artworkRequest(context, backdrop(row, card), 1920, 1080, arrives = false))
                load(artworkRequest(context, logo(row, card), 600, 192, arrives = false, ArtworkKind.Logo))
                analysis.isDarkLogo(logo(row, card))
            }
        }
    }

    private fun poster(row: Int, card: Int) = "https://img.example.net/$row-$card-poster.jpg"

    private fun backdrop(row: Int, card: Int) = "https://img.example.net/$row-$card-backdrop.jpg"

    private fun logo(row: Int, card: Int) = "https://img.example.net/$row-$card-logo.png"

    private fun kindOf(request: ImageRequest, options: Options): String {
        val url = request.data.toString()
        val width = options.size.width.pxOrElse { 0 }
        return when {
            url.endsWith("logo.png") -> if (request.allowHardware) "logo" else "logo darkness"
            url.endsWith("backdrop.jpg") -> "backdrop"
            !request.allowHardware -> "light"
            width == 1920 -> "hero poster"
            else -> "poster"
        }
    }

    /** A picture's pixels as the memory cache counts them, with none behind them: 4 bytes a pixel. */
    private class Sized(override val width: Int, override val height: Int) : Image {
        override val size: Long = width.toLong() * height * 4
        override val shareable: Boolean = true

        override fun draw(canvas: Canvas) = Unit
    }

    /**
     * Every picture as the decoder would leave it: posters 300 x 450, backdrops 1920 x 1080 and logos 800 x 200 at the
     * source, decoded to cover (or, for a logo, fit) the box asked for and never enlarged. Logos are real bitmaps,
     * which their transformation reads; the rest are only their size.
     */
    private class SizedFetcher(private val url: String, private val options: Options) : Fetcher {
        override suspend fun fetch(): FetchResult {
            val (width, height) =
                when {
                    url.endsWith("logo.png") -> LOGO_SOURCE
                    url.endsWith("backdrop.jpg") -> BACKDROP_SOURCE
                    else -> POSTER_SOURCE
                }
            val boxWidth = options.size.width.pxOrElse { width } / width.toFloat()
            val boxHeight = options.size.height.pxOrElse { height } / height.toFloat()
            val fill = if (options.scale == Scale.FILL) max(boxWidth, boxHeight) else min(boxWidth, boxHeight)
            val scale = min(1f, fill)
            val decodedWidth = (width * scale).roundToInt().coerceAtLeast(1)
            val decodedHeight = (height * scale).roundToInt().coerceAtLeast(1)
            val image =
                if (url.endsWith("logo.png")) createBitmap(decodedWidth, decodedHeight).asImage()
                else Sized(decodedWidth, decodedHeight)
            return ImageFetchResult(image, isSampled = scale < 1f, dataSource = DataSource.DISK)
        }

        object Factory : Fetcher.Factory<Uri> {
            override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher =
                SizedFetcher(data.toString(), options)
        }

        private companion object {
            val POSTER_SOURCE = 300 to 450
            val BACKDROP_SOURCE = 1920 to 1080
            val LOGO_SOURCE = 800 to 200
        }
    }
}
