package codes.afk.velvet.core.ui

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import codes.afk.velvet.core.common.traced
import codes.afk.velvet.core.designsystem.frost.blurRadiusFor
import codes.afk.velvet.core.designsystem.motion.Arrives
import codes.afk.velvet.core.designsystem.theme.VelvetColorScheme
import coil3.compose.AsyncImagePainter
import coil3.compose.LocalPlatformContext
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import coil3.request.transformations
import coil3.size.Scale
import coil3.size.Size
import coil3.transform.Transformation
import kotlin.math.ceil

// `.vcard .lg`: `drop-shadow(0 2px 8px rgba(0, 0, 0, .5))`, a CSS shadow's blur twice its standard deviation.
private val ShadowDrop = 2.dp
private val ShadowSigma = 4.dp
private const val SHADOW_ALPHA = .5f

/** Room around the logo for its shadow: three standard deviations and the drop. */
internal val CardLogoRoom: Dp = ShadowSigma * 3 + ShadowDrop

/**
 * A tile's logo, fitted into [maxWidth] by [maxHeight] at its own shape and drawn centred at its foot, with its soft
 * shadow; a dark logo is light lettering (the mock's `.sil`, `brightness(0) invert(.95)`). Both are baked into the
 * picture once, off the main thread, by the image loader ([CardLogoBake]) and kept in its cache, so a row of cards
 * draws one bitmap each and nothing is blurred again as it scrolls. Lay it out [CardLogoRoom] bigger on every side than
 * the logo's box: the baked picture carries its shadow's room around the logo.
 */
@Composable
internal fun CardLogo(
    url: String,
    maxWidth: Dp,
    maxHeight: Dp,
    contentDescription: String?,
    modifier: Modifier = Modifier,
) {
    // Drawn at its own size, centred at the foot: it was decoded to fit the box and carries its shadow's room.
    Image(
        rememberCardLogo(url, maxWidth, maxHeight),
        contentDescription,
        modifier,
        alignment = Alignment.BottomCenter,
        contentScale = ContentScale.None,
    )
}

/**
 * A hero's title logo on Home (TV and phone): as large as fits in [maxWidth] by [maxHeight] at its own shape and no
 * larger, at the box's left and in the middle of its height (as the mocks' logos stand), with its soft shadow and, when
 * it is dark, its light lettering baked in once as a tile's are ([CardLogo]): drawn, it is one bitmap and nothing is
 * blurred again. The box is always [maxWidth] by [maxHeight], so the words under it never move. A title with no logo
 * ([url] null), or whose logo cannot be loaded, shows [name] in its place, in the caller's style; while the picture
 * loads, the name does not show. [contentDescription] is the title.
 */
@Composable
public fun HomeLogo(
    url: String?,
    contentDescription: String,
    maxWidth: Dp,
    maxHeight: Dp,
    name: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val painter = url?.let { rememberCardLogo(it, maxWidth, maxHeight) }
    Box(modifier.size(maxWidth, maxHeight), contentAlignment = Alignment.CenterStart) {
        if (painter == null || painter.isMissing()) {
            name()
        } else {
            // The picture carries its shadow's room on every side: it stands that far out of the box.
            Image(
                painter,
                contentDescription,
                Modifier.layout { measurable, _ ->
                    val room = CardLogoRoom.roundToPx()
                    val box = Constraints.fixed(maxWidth.roundToPx() + room * 2, maxHeight.roundToPx() + room * 2)
                    val placeable = measurable.measure(box)
                    layout(maxWidth.roundToPx(), maxHeight.roundToPx()) { placeable.place(-room, -room) }
                },
                alignment = Alignment.CenterStart,
                contentScale = ContentScale.None,
            )
        }
    }
}

/** The baked logo at [url] for a box of [maxWidth] by [maxHeight] ([CardLogoBake]), from the image loader. */
@Composable
private fun rememberCardLogo(url: String, maxWidth: Dp, maxHeight: Dp): AsyncImagePainter {
    val context = LocalPlatformContext.current
    val density = LocalDensity.current
    val widthPx = with(density) { maxWidth.roundToPx() }
    val heightPx = with(density) { maxHeight.roundToPx() }
    val bake =
        remember(density) {
            with(density) {
                CardLogoBake(
                    roomPx = CardLogoRoom.roundToPx(),
                    dropPx = ShadowDrop.toPx(),
                    blurPx = blurRadiusFor(ShadowSigma.toPx()),
                )
            }
        }
    val request =
        remember(url, widthPx, heightPx, bake) {
            ImageRequest.Builder(context)
                .data(url)
                .size(Size(widthPx, heightPx))
                .scale(Scale.FIT)
                .allowHardware(false)
                .transformations(bake)
                .crossfade(Arrives.MS)
                .build()
        }
    return rememberAsyncImagePainter(request, contentScale = ContentScale.None)
}

/**
 * A logo baked for a card: [roomPx] of room on every side, the logo's shadow (its shape in black at .45, [dropPx]
 * lower, blurred by [blurPx]) and the logo over it, a light silhouette when it is dark ([DARK_LOGO_BELOW]). The logo's
 * transparent margins are cut off first ([trimmedTo]), from the same pixels the darkness is read from. Traced as
 * `art.cardLogo.bake`.
 */
internal class CardLogoBake(private val roomPx: Int, private val dropPx: Float, private val blurPx: Float) :
    Transformation() {
    override val cacheKey: String = "velvet.cardLogo.v4:$roomPx:$dropPx:$blurPx"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap = traced("art.cardLogo.bake") { baked(input) }

    private fun baked(input: Bitmap): Bitmap {
        val pixels = IntArray(input.width * input.height)
        input.getPixels(pixels, 0, input.width, 0, 0, input.width, input.height)
        val dark = meanLogoLuminance(pixels) < DARK_LOGO_BELOW
        val logo = input.trimmedTo(pixels)
        val out = createBitmap(logo.width + roomPx * 2, logo.height + roomPx * 2)
        val canvas = Canvas(out)
        val blur = Paint().apply { maskFilter = BlurMaskFilter(blurPx.coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL) }
        val offset = IntArray(2)
        val shape = logo.extractAlpha(blur, offset)
        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.Black.copy(alpha = SHADOW_ALPHA).toArgb() }
        canvas.drawBitmap(shape, roomPx + offset[0].toFloat(), roomPx + offset[1] + ceil(dropPx), shadow)
        shape.recycle()
        val paint =
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                if (dark)
                    colorFilter =
                        PorterDuffColorFilter(VelvetColorScheme.Default.onScrim.toArgb(), PorterDuff.Mode.SRC_IN)
            }
        canvas.drawBitmap(logo, roomPx.toFloat(), roomPx.toFloat(), paint)
        return out
    }
}
