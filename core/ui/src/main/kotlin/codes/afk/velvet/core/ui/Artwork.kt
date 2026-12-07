package codes.afk.velvet.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import codes.afk.velvet.core.common.tracedAsync
import codes.afk.velvet.core.designsystem.focus.HaloArt
import codes.afk.velvet.core.designsystem.motion.Arrives
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.compose.AsyncImagePainter
import coil3.compose.LocalPlatformContext
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.request.crossfade
import coil3.request.transformations
import coil3.size.Precision
import coil3.size.Scale
import coil3.size.Size
import coil3.toBitmap

/**
 * The memory cache keeps one picture per address and size it was decoded for: a poster on a card and the same poster
 * filling the TV's backdrop are two entries, so neither pushes the other out or is decoded again over it.
 */
internal const val DECODED_FOR = "velvet.decodedFor"

/**
 * The picture at [url], cut to fill [width] by [height] on screen and decoded for that size, never larger (a smaller
 * picture is decoded whole and scaled as it is drawn), with the memory and disk caches of the app's one image loader.
 * It is decoded into graphics memory (a hardware bitmap): nothing reads its pixels, and drawing it costs no upload. A
 * `TvCard` lit by Projector gets its colours from [rememberHaloArt]. While it loads, or when it fails, the painter
 * draws nothing: put the card's surface colour behind it. Null [url] is a title without that picture.
 *
 * @param arrives the picture fades in over Uta's `Arrives` (180 ms) when it comes from the disk or the network, so it
 *   arrives rather than pops in (the phone, ADR 0016). One already in memory paints on its first frame with no fade, so
 *   scrolling back never replays one.
 */
@Composable
public fun rememberArtwork(url: String?, width: Dp, height: Dp, arrives: Boolean = false): Painter =
    rememberAsyncArtwork(url, width, height, arrives)

/**
 * A title's logo at [url], decoded to fit [width] by [height] with its transparent margins cut off ([TrimLogoMargins]),
 * so its size is the lettering's and a layout measures from the lettering. Otherwise as [rememberArtwork].
 */
@Composable
internal fun rememberLogoArtwork(url: String?, width: Dp, height: Dp, arrives: Boolean = false): Painter =
    rememberAsyncArtwork(url, width, height, arrives, ArtworkKind.Logo)

/** [rememberArtwork] with the loading state visible, for the components here that show a title when it fails. */
@Composable
internal fun rememberAsyncArtwork(
    url: String?,
    width: Dp,
    height: Dp,
    arrives: Boolean = false,
    kind: ArtworkKind = ArtworkKind.Picture,
): AsyncImagePainter {
    val density = LocalDensity.current
    return rememberAsyncArtworkAt(
        url,
        with(density) { width.roundToPx() },
        with(density) { height.roundToPx() },
        arrives,
        kind,
    )
}

/** [rememberAsyncArtwork] decoded for [widthPx] by [heightPx] pixels, whatever size it is drawn at. */
@Composable
internal fun rememberAsyncArtworkAt(
    url: String?,
    widthPx: Int,
    heightPx: Int,
    arrives: Boolean = false,
    kind: ArtworkKind = ArtworkKind.Picture,
): AsyncImagePainter {
    val context = LocalPlatformContext.current
    val request =
        remember(url, widthPx, heightPx, arrives, kind) {
            artworkRequest(context, url, widthPx, heightPx, arrives, kind)
        }
    return rememberAsyncImagePainter(model = request, contentScale = ContentScale.Crop)
}

/** What a picture is to its box: art cut to fill it, or a logo fitted inside it with its clear margins cut off. */
internal enum class ArtworkKind(val scale: Scale) {
    Picture(Scale.FILL),
    Logo(Scale.FIT),
}

/**
 * The request [rememberArtwork] makes: one made the same way ([prefetchArtwork]) leaves its picture in the memory cache
 * where the painter finds it on its first frame. Everything that shapes the decoded picture is said here, not left to
 * the painter: decoded to cover (a picture) or fit inside (a logo) [widthPx] by [heightPx] and never enlarged, into
 * graphics memory unless a transformation must read it.
 */
internal fun artworkRequest(
    context: PlatformContext,
    url: String?,
    widthPx: Int,
    heightPx: Int,
    arrives: Boolean,
    kind: ArtworkKind = ArtworkKind.Picture,
): ImageRequest =
    ImageRequest.Builder(context)
        .data(url)
        .size(Size(widthPx, heightPx))
        .scale(kind.scale)
        .precision(Precision.INEXACT)
        .memoryCacheKeyExtra(DECODED_FOR, "${widthPx}x$heightPx")
        .crossfade(if (arrives) Arrives.MS else 0)
        .apply { if (kind == ArtworkKind.Logo) transformations(TrimLogoMargins) }
        .build()

/** Loads [url] as [rememberArtwork] (or, for a [ArtworkKind.Logo], [rememberLogoArtwork]) would, into memory. */
internal fun prefetchArtwork(
    context: PlatformContext,
    density: Density,
    url: String,
    width: Dp,
    height: Dp,
    kind: ArtworkKind = ArtworkKind.Picture,
) {
    val request =
        with(density) { artworkRequest(context, url, width.roundToPx(), height.roundToPx(), arrives = true, kind) }
    SingletonImageLoader.get(context).enqueue(request)
}

/**
 * The [HaloArt] of a TV card that shows the picture at [url] with [rememberArtwork]: a small copy of the picture,
 * decoded in software (Projector's light reads its pixels) when the card is first lit, through the app's one image
 * loader (so from its disk cache once the card has shown the picture) and kept in its memory cache, a few hundred
 * bytes. Null for a card with no picture.
 */
@Composable
public fun rememberHaloArt(url: String?): HaloArt? {
    val context = LocalPlatformContext.current
    return remember(context, url) { url?.let { CoilHaloArt(context, it) } }
}

/** A card's small copy for its halo, traced as `art.halo`. */
private class CoilHaloArt(private val context: PlatformContext, private val url: String) : HaloArt {
    override suspend fun small(widthPx: Int, heightPx: Int): ImageBitmap? =
        tracedAsync("art.halo") {
            val result = SingletonImageLoader.get(context).execute(haloRequest(context, url, widthPx, heightPx))
            (result as? SuccessResult)?.image?.toBitmap()?.asImageBitmap()
        }
}

/** The request for a card's small, readable copy ([rememberHaloArt]): cut to fill [widthPx] by [heightPx]. */
internal fun haloRequest(context: PlatformContext, url: String, widthPx: Int, heightPx: Int): ImageRequest =
    ImageRequest.Builder(context)
        .data(url)
        .size(Size(widthPx, heightPx))
        .scale(Scale.FILL)
        .precision(Precision.INEXACT)
        .allowHardware(false)
        .memoryCacheKeyExtra(DECODED_FOR, "${widthPx}x$heightPx")
        .build()

/**
 * True when this picture is missing or could not be loaded, so the component can say the title in its place: never
 * while it loads. A painter that is not loaded from the network never is.
 */
@Composable
internal fun Painter.isMissing(): Boolean {
    val async = this as? AsyncImagePainter ?: return false
    return async.state.collectAsState().value is AsyncImagePainter.State.Error
}

/** True once this artwork's picture has arrived: a painter that is not loaded from the network always has. */
@Composable
public fun Painter.hasArrived(): Boolean {
    val async = this as? AsyncImagePainter ?: return true
    return async.state.collectAsState().value is AsyncImagePainter.State.Success
}

/** True once this artwork has arrived or could not: what it shows, and so its shape, will not change. */
@Composable
public fun Painter.hasSettled(): Boolean {
    val async = this as? AsyncImagePainter ?: return true
    val state = async.state.collectAsState().value
    return state is AsyncImagePainter.State.Success || state is AsyncImagePainter.State.Error
}
