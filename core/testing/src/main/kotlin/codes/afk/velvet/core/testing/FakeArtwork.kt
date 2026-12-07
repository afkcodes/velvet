package codes.afk.velvet.core.testing

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.core.graphics.createBitmap
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.Uri
import coil3.annotation.DelicateCoilApi
import coil3.asImage
import coil3.decode.DataSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.intercept.Interceptor
import coil3.request.Options
import coil3.request.allowHardware
import java.io.IOException
import kotlinx.coroutines.Dispatchers

/** Where the fake artwork lives: no real server answers on this host, so a test never needs the network. */
public const val FAKE_ARTWORK_HOST: String = "img.example.net"

/** An address whose name holds this fails to load, as a logo metahub answers with a 404 does. */
private const val MISSING = "missing"

/** An address whose name holds this (and is not a logo) is a backdrop of pure white. */
private const val WHITE = "white"

/** An address whose name holds this (and is not a logo) is a backdrop of pure black. */
private const val BLACK = "black"

private const val POSTER_WIDTH = 212
private const val POSTER_HEIGHT = 318
private const val WIDE_WIDTH = 480
private const val WIDE_HEIGHT = 270
private const val BACKDROP_WIDTH = 960
private const val BACKDROP_HEIGHT = 540
private const val LOGO_WIDTH = 360
private const val LOGO_HEIGHT = 90
private const val WIDE_LOGO_WIDTH = 450
private const val TALL_LOGO_WIDTH = 90
private const val TALL_LOGO_HEIGHT = 180
private const val MARGIN_Y = 45
private const val HUES = 360
private const val BAND_TOP = 0.62f
private const val BAND_HEIGHT = 0.12f
private const val BAND_ALPHA = 120
private const val TOP_SATURATION = 0.65f
private const val TOP_VALUE = 0.95f
private const val MID_SATURATION = 0.7f
private const val MID_VALUE = 0.45f
private const val LIGHT_X = 0.7f
private const val LIGHT_Y = 0.28f
private const val LIGHT_RADIUS = 0.28f
private const val FIRST_BAR_TOP = 0f
private const val FIRST_BAR_BOTTOM = 0.45f
private const val FIRST_BAR_WIDTH = 1f
private const val SECOND_BAR_TOP = 0.58f
private const val SECOND_BAR_BOTTOM = 1f
private const val SECOND_BAR_WIDTH = 0.6f

/** Near-black lettering, as on the logos that vanish on the black ground. */
private val DARK_LETTERING = AndroidColor.rgb(20, 20, 24)

/**
 * Makes every image Coil loads in this test a made-up picture, the same one every time: a gradient in a colour taken
 * from the address, with a light source and a dark band so a halo has something to spill. Addresses ending in
 * `logo.png` are lettering on a clear background, white unless the name contains `dark`; 4:1 unless it contains `wide`
 * (5:1) or `tall` (1:2); the lettering fills the picture edge to edge, except in `margins`: 4:1 lettering with a clear
 * band of 45 px above and below it, as the real logos have. Any other address whose name contains `white` is a backdrop
 * of pure white, the worst picture for what stands over it, and `black` one of pure black. An address whose name
 * contains `missing` fails to load, as one metahub answers with a 404 does (`missing-logo.png`). Loading is immediate
 * (no dispatcher hop) and answered as from the memory cache, so a picture paints on its first frame with no arrival
 * fade and a screenshot taken after the first frame shows it whole. An [interceptor] sees every request on its way in,
 * before the memory cache: what a test that records what is asked for needs.
 */
@OptIn(DelicateCoilApi::class) // setUnsafe: a test swaps the singleton loader on purpose
public fun installFakeArtwork(context: Context, interceptor: Interceptor? = null) {
    val loader =
        ImageLoader.Builder(context)
            .components {
                interceptor?.let(::add)
                add(FakeArtworkFetcher.Factory)
            }
            .coroutineContext(Dispatchers.Unconfined)
            .fetcherCoroutineContext(Dispatchers.Unconfined)
            .decoderCoroutineContext(Dispatchers.Unconfined)
            .interceptorCoroutineContext(Dispatchers.Unconfined)
            .build()
    SingletonImageLoader.setUnsafe(loader)
}

/** A request for a picture, as [installFakeArtwork] tells of it: its address, and whether it is read in [software]. */
public data class ArtworkAsked(val url: String, val software: Boolean)

/**
 * [installFakeArtwork], telling [asked] of every request on its way in: what a test that counts what is read (a bake
 * reads its art in software) needs, without the image loader's own types.
 */
public fun installFakeArtworkTelling(context: Context, asked: (ArtworkAsked) -> Unit) {
    val telling = Interceptor { chain ->
        asked(ArtworkAsked(chain.request.data.toString(), software = !chain.request.allowHardware))
        chain.proceed()
    }
    installFakeArtwork(context, telling)
}

private class FakeArtworkFetcher(private val url: String) : Fetcher {
    override suspend fun fetch(): FetchResult {
        if (MISSING in url.substringAfterLast('/')) throw IOException("HTTP 404: $url")
        return ImageFetchResult(image = artwork(url).asImage(), isSampled = false, dataSource = DataSource.MEMORY_CACHE)
    }

    object Factory : Fetcher.Factory<Uri> {
        override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? =
            data.toString().takeIf { data.authority == FAKE_ARTWORK_HOST }?.let(::FakeArtworkFetcher)
    }
}

private fun artwork(url: String): Bitmap {
    val name = url.substringAfterLast('/')
    return when {
        name.endsWith("logo.png") -> namedLogo(name)
        WHITE in name -> plain(AndroidColor.WHITE)
        BLACK in name -> plain(AndroidColor.BLACK)
        "still" in name || name.startsWith("hero") ->
            picture(
                url,
                if ("still" in name) WIDE_WIDTH else BACKDROP_WIDTH,
                if ("still" in name) WIDE_HEIGHT else BACKDROP_HEIGHT,
            )
        else -> picture(url, POSTER_WIDTH, POSTER_HEIGHT)
    }
}

private fun namedLogo(name: String): Bitmap {
    val dark = "dark" in name
    return when {
        "wide" in name -> logo(dark, WIDE_LOGO_WIDTH, LOGO_HEIGHT)
        "tall" in name -> logo(dark, TALL_LOGO_WIDTH, TALL_LOGO_HEIGHT)
        "margins" in name -> logo(dark, LOGO_WIDTH, LOGO_HEIGHT, marginY = MARGIN_Y)
        else -> logo(dark, LOGO_WIDTH, LOGO_HEIGHT)
    }
}

private fun picture(seed: String, width: Int, height: Int): Bitmap {
    val hue = ((seed.hashCode() and Int.MAX_VALUE) % HUES).toFloat()
    val top = AndroidColor.HSVToColor(floatArrayOf(hue, TOP_SATURATION, TOP_VALUE))
    val mid = AndroidColor.HSVToColor(floatArrayOf(hue, MID_SATURATION, MID_VALUE))
    val w = width.toFloat()
    val h = height.toFloat()
    val bitmap = createBitmap(width, height)
    val canvas = Canvas(bitmap)
    val paint = Paint()
    paint.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf(top, mid, AndroidColor.BLACK), null, Shader.TileMode.CLAMP)
    canvas.drawRect(0f, 0f, w, h, paint)
    paint.shader =
        RadialGradient(
            w * LIGHT_X,
            h * LIGHT_Y,
            w * LIGHT_RADIUS,
            AndroidColor.WHITE,
            AndroidColor.TRANSPARENT,
            Shader.TileMode.CLAMP,
        )
    canvas.drawRect(0f, 0f, w, h, paint)
    paint.shader = null
    paint.color = AndroidColor.argb(BAND_ALPHA, 0, 0, 0)
    canvas.drawRect(0f, h * BAND_TOP, w, h * (BAND_TOP + BAND_HEIGHT), paint)
    return bitmap
}

/**
 * A backdrop of one [color]: white, the lightest picture there is, what a shade must hold text and controls readable
 * over; or black, where anything light drawn on it shows.
 */
private fun plain(color: Int): Bitmap = createBitmap(BACKDROP_WIDTH, BACKDROP_HEIGHT).apply { eraseColor(color) }

private fun logo(dark: Boolean, width: Int, height: Int, marginY: Int = 0): Bitmap {
    val w = width.toFloat()
    val h = height.toFloat()
    val bitmap = createBitmap(width, height + 2 * marginY)
    val canvas = Canvas(bitmap)
    canvas.translate(0f, marginY.toFloat())
    val paint = Paint()
    paint.color = if (dark) DARK_LETTERING else AndroidColor.WHITE
    // Two bars of "lettering": enough shape to see whether the logo is drawn as a silhouette.
    canvas.drawRect(0f, h * FIRST_BAR_TOP, w * FIRST_BAR_WIDTH, h * FIRST_BAR_BOTTOM, paint)
    canvas.drawRect(0f, h * SECOND_BAR_TOP, w * SECOND_BAR_WIDTH, h * SECOND_BAR_BOTTOM, paint)
    return bitmap
}
