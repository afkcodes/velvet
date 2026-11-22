package codes.afk.velvet.core.ui

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import coil3.compose.AsyncImagePainter
import coil3.compose.LocalPlatformContext
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.size.Size

/**
 * The picture at [url], decoded at exactly [width] by [height] on screen, with the memory and disk caches of the app's
 * one image loader. While it loads, or when it fails, the painter draws nothing: put the card's surface colour behind
 * it. Null [url] is a title without that picture.
 */
@Composable
public fun rememberArtwork(
    url: String?,
    width: Dp,
    height: Dp,
    decoding: ArtworkDecoding = ArtworkDecoding.Software,
): Painter = rememberAsyncArtwork(url, width, height, decoding)

/** [rememberArtwork] with the loading state visible, for the components here that show a title when it fails. */
@Composable
internal fun rememberAsyncArtwork(
    url: String?,
    width: Dp,
    height: Dp,
    decoding: ArtworkDecoding = ArtworkDecoding.Software,
): AsyncImagePainter {
    val context = LocalPlatformContext.current
    val density = LocalDensity.current
    val widthPx = with(density) { width.roundToPx() }
    val heightPx = with(density) { height.roundToPx() }
    val request =
        remember(url, widthPx, heightPx, decoding) {
            ImageRequest.Builder(context)
                .data(url)
                .size(Size(widthPx, heightPx))
                .allowHardware(decoding.allowsHardware())
                .build()
        }
    return rememberAsyncImagePainter(model = request, contentScale = ContentScale.Crop)
}

internal fun ArtworkDecoding.allowsHardware(): Boolean =
    when (this) {
        ArtworkDecoding.Software -> false
        ArtworkDecoding.Backdrop -> Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    }

/** True when this picture is missing or could not be loaded, so the component can say the title in its place. */
@Composable
internal fun AsyncImagePainter.isMissing(): Boolean = state.collectAsState().value is AsyncImagePainter.State.Error
