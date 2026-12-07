package codes.afk.velvet.core.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.Shader
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.graphics.createBitmap
import codes.afk.velvet.core.common.traced
import codes.afk.velvet.core.designsystem.hanji.ArtHairline
import codes.afk.velvet.core.designsystem.theme.VelvetRadius
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import coil3.compose.AsyncImagePainter
import coil3.compose.LocalPlatformContext
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.request.transformations
import coil3.size.Precision
import coil3.size.Scale
import coil3.size.Size
import coil3.size.pxOrElse
import coil3.transform.Transformation
import kotlin.math.max
import kotlin.math.roundToInt

/** A card's hairline as it is baked into its picture: [color] (ARGB), [widthPx] wide. */
internal class CardRim(val color: Int, val widthPx: Float)

/**
 * A TV card's picture cut as `TvCard` draws it, which is with no clip: cropped to fill the size it is asked at
 * (`ContentScale.Crop` at [alignment], as the card would place it), its corners rounded to [radiusPx], [foot]'s shade
 * drawn into it where the card has one, and over them the art's hairline ([rim]); then moved into graphics memory, so
 * drawing it costs no upload. A clip per card, every frame, was the costliest thing the 2018 Sony's GPU did on Home
 * (some twenty cards, each picture, shade, logo and hairline drawn through a clip: 2.4 ms of a frame's 7.3 on its
 * RenderThread); cut once here, as the picture is decoded, and kept in the memory cache cut, a card's picture is one
 * draw. Traced as `art.card.cut`.
 */
internal class CardCut(
    private val radiusPx: Float,
    private val alignment: Alignment,
    private val foot: FootShade?,
    private val rim: CardRim,
) : Transformation() {
    override val cacheKey: String =
        "velvet.cardCut.v2:$radiusPx:$alignment:${foot?.share}:${foot?.alpha}:${rim.color}:${rim.widthPx}"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap =
        traced("art.card.cut") {
            val width = size.width.pxOrElse { input.width }
            val height = size.height.pxOrElse { input.height }
            cut(input, width, height).inGraphicsMemory()
        }

    private fun cut(input: Bitmap, width: Int, height: Int): Bitmap {
        val out = createBitmap(width, height)
        val canvas = Canvas(out)
        val corners =
            Path().apply {
                addRoundRect(0f, 0f, width.toFloat(), height.toFloat(), radiusPx, radiusPx, Path.Direction.CW)
            }
        canvas.clipPath(corners)
        canvas.drawBitmap(
            input,
            null,
            cropped(input, width, height),
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG),
        )
        foot?.let { canvas.drawShade(it, width, height) }
        canvas.drawRim(width, height)
        return out
    }

    /** Where the picture stands in the card, as `Modifier.paint` with `ContentScale.Crop` and [alignment] puts it. */
    private fun cropped(input: Bitmap, width: Int, height: Int): Rect {
        val scale = max(width / input.width.toFloat(), height / input.height.toFloat())
        val scaled = IntSize((input.width * scale).roundToInt(), (input.height * scale).roundToInt())
        val at = alignment.align(scaled, IntSize(width, height), LayoutDirection.Ltr)
        return Rect(at.x, at.y, at.x + scaled.width, at.y + scaled.height)
    }

    private fun Canvas.drawShade(shade: FootShade, width: Int, height: Int) {
        val top = height * (1f - shade.share)
        val paint = Paint()
        paint.shader =
            LinearGradient(
                0f,
                top,
                0f,
                height.toFloat(),
                Color.Transparent.toArgb(),
                Color.Black.copy(alpha = shade.alpha).toArgb(),
                Shader.TileMode.CLAMP,
            )
        drawRect(0f, top, width.toFloat(), height.toFloat(), paint)
    }

    /** The art's hairline, as `Modifier.art` draws it: just inside the picture's corners. */
    private fun Canvas.drawRim(width: Int, height: Int) {
        val half = rim.widthPx / 2f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = rim.widthPx
        paint.color = rim.color
        drawRoundRect(half, half, width - half, height - half, radiusPx - half, radiusPx - half, paint)
    }

    /**
     * The cut picture moved into graphics memory and the software one freed; where that cannot be, the software one.
     */
    private fun Bitmap.inGraphicsMemory(): Bitmap {
        val moved = copy(Bitmap.Config.HARDWARE, false) ?: return this
        recycle()
        return moved
    }
}

/**
 * A TV card's picture at [url], [width] by [height] on screen, as `TvCard` draws it: with no clip, so cut where it is
 * decoded ([CardCut]), with [foot]'s shade in it where the card has one ([footShade] draws it while the picture is on
 * its way). The one way a TV card gets its picture.
 */
@Composable
public fun rememberCardArtwork(url: String?, width: Dp, height: Dp, foot: FootShade? = null): Painter =
    rememberCardArtwork(url, DpSize(width, height), foot = foot)

/**
 * [rememberCardArtwork] for a card [size] dp on screen: cropped at [alignment], its corners rounded to the art's, with
 * [foot]'s shade in it, decoded for that size and never larger, into graphics memory. Its size is the picture's once it
 * has come, so a card can tell (the card draws its ground and hairline only until then). While it loads, or when it
 * fails, it draws nothing. A null [size] (a grid's card, before its layout has sized it) asks for nothing yet.
 */
@Composable
internal fun rememberCardArtwork(
    url: String?,
    size: DpSize?,
    alignment: Alignment = Alignment.Center,
    foot: FootShade? = null,
): AsyncImagePainter {
    val context = LocalPlatformContext.current
    val density = LocalDensity.current
    val line = VelvetTheme.colors.line
    val request =
        remember(url, size, alignment, foot, density, line) {
            val rim = CardRim(line.toArgb(), with(density) { ArtHairline.toPx() })
            val cut = CardCut(with(density) { VelvetRadius.sm.toPx() }, alignment, foot, rim)
            ImageRequest.Builder(context)
                .data(url.takeIf { size != null })
                .apply {
                    if (size != null) {
                        val width = with(density) { size.width.roundToPx() }
                        val height = with(density) { size.height.roundToPx() }
                        size(Size(width, height)).memoryCacheKeyExtra(DECODED_FOR, "${width}x$height")
                    }
                }
                .scale(Scale.FILL)
                .precision(Precision.INEXACT)
                .transformations(cut)
                .crossfade(0)
                .build()
        }
    return rememberAsyncImagePainter(model = request, contentScale = ContentScale.Crop)
}
