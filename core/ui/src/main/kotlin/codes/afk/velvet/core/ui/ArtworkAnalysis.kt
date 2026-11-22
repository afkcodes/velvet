package codes.afk.velvet.core.ui

import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import androidx.palette.graphics.Palette
import codes.afk.velvet.core.designsystem.theme.TitleTint
import coil3.ImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.size.Size
import coil3.toBitmap
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/**
 * What Velvet learns from a title's artwork, so a screen can use it without looking at pixels: the accent that colours
 * focus, the primary button and progress, and whether a logo would vanish on black. Answers are cached per picture, and
 * the work never runs on the main thread.
 */
public interface ArtworkAnalysis {
    /** The accent of the artwork at [url], or [TitleTint.Default] when it cannot be loaded or has nothing vivid. */
    public suspend fun tintOf(url: String): TitleTint

    /**
     * Whether the logo at [url] is dark enough to need drawing as a white silhouette; false when it cannot be loaded.
     */
    public suspend fun isDarkLogo(url: String): Boolean
}

/** A few dozen pixels per side say what colour a picture is; Palette itself samples about 112 x 112. */
private const val SAMPLE_PX = 128
private const val PALETTE_COLORS = 16
private const val CACHE_ENTRIES = 256

/**
 * [ArtworkAnalysis] from small copies of the pictures, loaded through the app's one [imageLoader] (so they come from
 * its disk cache after the screen has shown them) and decoded in software, which Palette and pixel reads need.
 * [dispatcher] runs the pixel work.
 */
public class CoilArtworkAnalysis(
    private val context: Context,
    private val imageLoader: ImageLoader,
    private val dispatcher: CoroutineDispatcher,
) : ArtworkAnalysis {
    private val tints = LruCache<String, TitleTint>(CACHE_ENTRIES)
    private val darkLogos = LruCache<String, Boolean>(CACHE_ENTRIES)

    override suspend fun tintOf(url: String): TitleTint =
        tints.get(url) ?: tintOfPicture(url)?.also { tints.put(url, it) } ?: TitleTint.Default

    override suspend fun isDarkLogo(url: String): Boolean =
        darkLogos.get(url) ?: isPictureDark(url)?.also { darkLogos.put(url, it) } ?: false

    private suspend fun tintOfPicture(url: String): TitleTint? {
        val bitmap = sample(url) ?: return null
        return withContext(dispatcher) {
            val palette = Palette.from(bitmap).maximumColorCount(PALETTE_COLORS).generate()
            chooseTint(palette.swatches.map { Swatch(it.rgb and RGB_MASK, it.population) })
        }
    }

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

    private companion object {
        const val RGB_MASK = 0xFFFFFF
    }
}
