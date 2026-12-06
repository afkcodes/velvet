package codes.afk.velvet.core.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.core.graphics.createBitmap
import androidx.test.core.app.ApplicationProvider
import coil3.EventListener
import coil3.ImageLoader
import coil3.Uri
import coil3.decode.DataSource
import coil3.decode.Decoder
import coil3.decode.ImageSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.Options
import coil3.request.allowHardware
import coil3.size.Scale
import coil3.size.Size
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import okio.Buffer
import okio.FileSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

private const val LIGHT_LOGO = "https://img.example.net/light-logo.png"
private const val DARK_LOGO = "https://img.example.net/dark-logo.png"

/**
 * Whether a logo is dark is read from a small copy that the image loader's decoder decodes from the logo's file,
 * measures and drops: the answer is all that leaves it, so nothing of the logo takes room in the memory cache, and the
 * copy is never handed to the render thread. Each logo is read once.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ArtworkAnalysisTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private var decodes = 0

    private val loader =
        ImageLoader.Builder(context)
            .components { add(PngFetcher.Factory) }
            .eventListener(
                object : EventListener() {
                    override fun decodeStart(request: ImageRequest, decoder: Decoder, options: Options) {
                        decodes++
                    }
                }
            )
            .coroutineContext(Dispatchers.Unconfined)
            .build()

    private val analysis = CoilArtworkAnalysis(context, loader)

    @Test
    fun aDarkLogoIsDarkAndALightOneIsNot() = runBlocking {
        assertTrue(analysis.isDarkLogo(DARK_LOGO))
        assertFalse(analysis.isDarkLogo(LIGHT_LOGO))
    }

    @Test
    fun aLogoIsDecodedOnceAndNothingOfItIsKeptInMemory() = runBlocking {
        repeat(3) { analysis.isDarkLogo(DARK_LOGO) }
        assertEquals(1, decodes)
        assertEquals(0L, checkNotNull(loader.memoryCache).size)
    }

    @Test
    fun theCopyIsFittedInto128PixelsAndReadInSoftware() = runBlocking {
        val request = luminanceRequest(context, DARK_LOGO)
        assertEquals(Size(128, 128), request.sizeResolver.size())
        assertEquals(Scale.FIT, request.scale)
        assertFalse(request.allowHardware)
        assertEquals(CachePolicy.DISABLED, request.memoryCachePolicy)
    }

    /** A logo's file, as from the disk cache: lettering on a clear ground, near-black or white by the address. */
    private class PngFetcher(private val url: String) : Fetcher {
        override suspend fun fetch(): FetchResult {
            val logo = createBitmap(LOGO_WIDTH, LOGO_HEIGHT)
            val paint = Paint().apply { color = if ("dark" in url) Color.rgb(20, 20, 24) else Color.WHITE }
            Canvas(logo).drawRect(0f, LOGO_HEIGHT / 4f, LOGO_WIDTH.toFloat(), LOGO_HEIGHT * 3 / 4f, paint)
            val png = ByteArrayOutputStream().also { logo.compress(Bitmap.CompressFormat.PNG, 100, it) }
            val source = ImageSource(Buffer().write(png.toByteArray()), FileSystem.SYSTEM)
            return SourceFetchResult(source, "image/png", DataSource.DISK)
        }

        object Factory : Fetcher.Factory<Uri> {
            override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher =
                PngFetcher(data.toString())
        }

        private companion object {
            const val LOGO_WIDTH = 800
            const val LOGO_HEIGHT = 200
        }
    }
}
