package codes.afk.velvet.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import codes.afk.velvet.core.designsystem.motion.Arrives
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.compose.AsyncImagePainter
import coil3.compose.LocalPlatformContext
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import coil3.request.transformations
import coil3.size.Size

/**
 * The picture at [url], decoded at exactly [width] by [height] on screen, with the memory and disk caches of the app's
 * one image loader. While it loads, or when it fails, the painter draws nothing: put the card's surface colour behind
 * it. Null [url] is a title without that picture.
 *
 * @param arrives the picture fades in over Uta's `Arrives` (180 ms) when it comes from the disk or the network, so it
 *   arrives rather than pops in (the phone, ADR 0016). One already in memory paints on its first frame with no fade, so
 *   scrolling back never replays one.
 */
@Composable
public fun rememberArtwork(
    url: String?,
    width: Dp,
    height: Dp,
    decoding: ArtworkDecoding = ArtworkDecoding.Software,
    arrives: Boolean = false,
): Painter = rememberAsyncArtwork(url, width, height, decoding, arrives)

/**
 * A title's logo at [url], decoded to fit [width] by [height] with its transparent margins cut off ([TrimLogoMargins]),
 * so its size is the lettering's and a layout measures from the lettering. Otherwise as [rememberArtwork].
 */
@Composable
internal fun rememberLogoArtwork(url: String?, width: Dp, height: Dp, arrives: Boolean = false): Painter =
    rememberAsyncArtwork(url, width, height, ArtworkDecoding.Software, arrives, trimmed = true)

/** [rememberArtwork] with the loading state visible, for the components here that show a title when it fails. */
@Composable
internal fun rememberAsyncArtwork(
    url: String?,
    width: Dp,
    height: Dp,
    decoding: ArtworkDecoding = ArtworkDecoding.Software,
    arrives: Boolean = false,
    trimmed: Boolean = false,
): AsyncImagePainter {
    val context = LocalPlatformContext.current
    val density = LocalDensity.current
    val widthPx = with(density) { width.roundToPx() }
    val heightPx = with(density) { height.roundToPx() }
    val request =
        remember(url, widthPx, heightPx, decoding, arrives, trimmed) {
            artworkRequest(context, url, widthPx, heightPx, decoding, arrives, trimmed)
        }
    return rememberAsyncImagePainter(model = request, contentScale = ContentScale.Crop)
}

/**
 * The request [rememberArtwork] makes: one made the same way ([prefetchArtwork]) leaves its picture in the memory cache
 * where the painter finds it on its first frame.
 */
internal fun artworkRequest(
    context: PlatformContext,
    url: String?,
    widthPx: Int,
    heightPx: Int,
    decoding: ArtworkDecoding,
    arrives: Boolean,
    trimmed: Boolean = false,
): ImageRequest =
    ImageRequest.Builder(context)
        .data(url)
        .size(Size(widthPx, heightPx))
        .allowHardware(decoding.allowsHardware())
        .crossfade(if (arrives) Arrives.MS else 0)
        .apply { if (trimmed) transformations(TrimLogoMargins) }
        .build()

/** Loads [url] as [rememberArtwork] (or, when [trimmed], [rememberLogoArtwork]) would, into the memory cache. */
internal fun prefetchArtwork(
    context: PlatformContext,
    density: Density,
    url: String,
    width: Dp,
    height: Dp,
    trimmed: Boolean = false,
) {
    val request =
        with(density) {
            artworkRequest(
                context,
                url,
                width.roundToPx(),
                height.roundToPx(),
                ArtworkDecoding.Software,
                arrives = true,
                trimmed = trimmed,
            )
        }
    SingletonImageLoader.get(context).enqueue(request)
}

internal fun ArtworkDecoding.allowsHardware(): Boolean =
    when (this) {
        ArtworkDecoding.Software -> false
        ArtworkDecoding.Backdrop -> true
    }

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
