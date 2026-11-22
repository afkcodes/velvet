package codes.afk.velvet.core.ui

import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import coil3.ImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.size.Size
import coil3.toBitmap
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/**
 * What Velvet learns from a title's artwork, so a screen can use it without looking at pixels: whether a logo would
 * vanish on the dark page. Answers are cached per picture, and the work never runs on the main thread.
 */
public interface ArtworkAnalysis {
    /**
     * Whether the logo at [url] is dark enough to need drawing as a light silhouette; false when it cannot be loaded.
     */
    public suspend fun isDarkLogo(url: String): Boolean
}

/** A few dozen pixels per side say how bright a logo is. */
private const val SAMPLE_PX = 128
private const val CACHE_ENTRIES = 256

/**
 * [ArtworkAnalysis] from small copies of the pictures, loaded through the app's one [imageLoader] (so they come from
 * its disk cache after the screen has shown them) and decoded in software, which pixel reads need. [dispatcher] runs
 * the pixel work.
 */
public class CoilArtworkAnalysis(
    private val context: Context,
    private val imageLoader: ImageLoader,
    private val dispatcher: CoroutineDispatcher,
) : ArtworkAnalysis {
    private val darkLogos = LruCache<String, Boolean>(CACHE_ENTRIES)

    override suspend fun isDarkLogo(url: String): Boolean =
        darkLogos.get(url) ?: isPictureDark(url)?.also { darkLogos.put(url, it) } ?: false

    private suspend fun isPictureDark(url: String): Boolean? {
        val bitmap = sample(url) ?: return null
        return withContext(dispatcher) {
            val pixels = IntArray(bitmap.width * bitmap.height)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            meanLogoLuminance(pixels) < DARK_LOGO_BELOW
        }
    }

    private suspend fun sample(url: String): Bitmap? {
        val request =
            ImageRequest.Builder(context).data(url).size(Size(SAMPLE_PX, SAMPLE_PX)).allowHardware(false).build()
        return (imageLoader.execute(request) as? SuccessResult)?.image?.toBitmap()
    }
}
