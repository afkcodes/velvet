package codes.afk.velvet.core.ui

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import codes.afk.velvet.core.common.traced
import codes.afk.velvet.core.designsystem.frost.bakeRoomPicture
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.request.transformations
import coil3.size.Scale
import coil3.size.Size
import coil3.toBitmap
import coil3.transform.Transformation
import kotlinx.collections.immutable.ImmutableList

/** The art is read this small for the room: the bake blurs it far past this much detail. */
private const val SAMPLE_PX = 192

/**
 * The room pictures (see `Room`) of the art at [urls], filled in as each is ready; a picture that cannot be loaded is
 * left out. Each is the image loader's: read small and in software, baked by a transformation on the loader's own
 * background dispatcher, and kept in its memory cache, so paging back or coming back to Home bakes nothing again.
 */
@Composable
public fun rememberRoomPictures(urls: ImmutableList<String>): State<Map<String, ImageBitmap>> {
    val context = LocalPlatformContext.current
    return produceState(emptyMap(), urls) {
        urls.forEach { url -> roomPicture(context, url)?.let { picture -> value = value + (url to picture) } }
    }
}

private suspend fun roomPicture(context: Context, url: String): ImageBitmap? {
    val request =
        ImageRequest.Builder(context)
            .data(url)
            .size(Size(SAMPLE_PX, SAMPLE_PX))
            .scale(Scale.FILL)
            .allowHardware(false)
            .transformations(RoomBake)
            .build()
    return (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image?.toBitmap()?.asImageBitmap()
}

/** The art, baked into the room's light: what the image loader caches for a room. Traced as `art.room.bake`. */
private object RoomBake : Transformation() {
    override val cacheKey: String = "velvet.room.v1"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap =
        traced("art.room.bake") { bakeRoomPicture(input) }
}
