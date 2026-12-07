package codes.afk.velvet.core.ui

import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import codes.afk.velvet.core.common.traced
import codes.afk.velvet.core.common.tracedAsync
import coil3.Canvas
import coil3.Image
import coil3.ImageLoader
import coil3.decode.BitmapFactoryDecoder
import coil3.decode.DecodeResult
import coil3.decode.Decoder
import coil3.fetch.SourceFetchResult
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.Options
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.size.Precision
import coil3.size.Scale
import coil3.size.Size
import coil3.toBitmap
import kotlinx.coroutines.sync.Semaphore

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
 * its disk cache after the screen has shown them) and read on its background decoder. A copy is decoded, measured and
 * dropped there ([LuminanceDecoder]): only the number leaves the decoder, so nothing takes room in the memory cache and
 * no picture is handed to the screen's render thread to upload.
 */
public class CoilArtworkAnalysis(private val context: Context, private val imageLoader: ImageLoader) : ArtworkAnalysis {
    private val darkLogos = LruCache<String, Boolean>(CACHE_ENTRIES)

    override suspend fun isDarkLogo(url: String): Boolean =
        darkLogos.get(url) ?: luminance(url)?.let { it < DARK_LOGO_BELOW }?.also { darkLogos.put(url, it) } ?: false

    /** The logo's mean luminance (0 to 1); null when it cannot be loaded. Traced as `art.logoDarkness`. */
    private suspend fun luminance(url: String): Float? =
        tracedAsync("art.logoDarkness") {
            val image = (imageLoader.execute(luminanceRequest(context, url)) as? SuccessResult)?.image ?: return null
            // A fetcher that hands over a picture already decoded (a test's) is measured here instead.
            (image as? Luminance)?.value ?: meanLogoLuminance(image.toBitmap().argb())
        }
}

/** The request [CoilArtworkAnalysis] makes: a copy fitted into [SAMPLE_PX] square, read in software, never kept. */
internal fun luminanceRequest(context: Context, url: String): ImageRequest =
    ImageRequest.Builder(context)
        .data(url)
        .size(Size(SAMPLE_PX, SAMPLE_PX))
        .scale(Scale.FIT)
        .precision(Precision.INEXACT)
        .allowHardware(false)
        .memoryCachePolicy(CachePolicy.DISABLED)
        .decoderFactory(LuminanceDecoder.Factory)
        .build()

/** Decodes a logo's small copy as the image loader would, and keeps only how bright it is ([Luminance]). */
private class LuminanceDecoder(private val decoder: Decoder) : Decoder {
    override suspend fun decode(): DecodeResult? {
        val decoded = decoder.decode() ?: return null
        val luminance = traced("art.logoLuminance") { meanLogoLuminance(decoded.image.toBitmap().argb()) }
        return DecodeResult(Luminance(luminance), isSampled = decoded.isSampled)
    }

    object Factory : Decoder.Factory {
        /** One copy at a time: they are never what a screen is waiting to show. */
        private val oneAtATime = Semaphore(1)

        override fun create(result: SourceFetchResult, options: Options, imageLoader: ImageLoader): Decoder =
            LuminanceDecoder(BitmapFactoryDecoder(result.source, options, oneAtATime))
    }
}

/** What a logo's copy leaves behind: its mean luminance. Not shareable, so never cached; never drawn. */
private class Luminance(val value: Float) : Image {
    override val size: Long = 0
    override val width: Int = 1
    override val height: Int = 1
    override val shareable: Boolean = false

    override fun draw(canvas: Canvas) = Unit
}

private fun Bitmap.argb(): IntArray = IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) }
