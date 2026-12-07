package codes.afk.velvet.core.designsystem.component

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect as AndroidRect
import android.graphics.RectF
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.times
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.graphics.createBitmap
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import kotlin.math.roundToInt

/**
 * Key art with its [shades] baked in, [width] by [height] pixels: [art] cut to fill it at [alignment] as a hero's
 * `Image` cuts it (`ContentScale.Crop`, the same size and place to the pixel), and the shades over it as [artShades]
 * paints them, in one opaque picture. Drawn, it is one textured pass where the art and its shades were two; a picture
 * fading in over another is two. The [ground] the shades fade into is under the art, as it is under a hero on screen.
 *
 * It is what a hero looks like where its art has no soft focus: Hanji's everywhere (ADR 0020), Uta's below Android 12.
 * A new bitmap in software, a few milliseconds: call it off the main thread. [art] must be readable (not a hardware
 * bitmap) and is left as it was.
 */
public fun bakeShadedArt(
    art: Bitmap,
    width: Int,
    height: Int,
    alignment: Alignment,
    shades: List<Shade>,
    layoutDirection: LayoutDirection = LayoutDirection.Ltr,
    ground: Color = VelvetColors.page,
): Bitmap {
    val baked = createBitmap(width, height)
    val canvas = Canvas(baked)
    canvas.drawColor(ground.toArgb())
    val box = Size(width.toFloat(), height.toFloat())
    val source = Size(art.width.toFloat(), art.height.toFloat())
    val drawn = source * ContentScale.Crop.computeScaleFactor(source, box)
    val drawnPx = IntSize(drawn.width.roundToInt(), drawn.height.roundToInt())
    val place = alignment.align(drawnPx, IntSize(width, height), layoutDirection)
    val picture = AndroidRect(place.x, place.y, place.x + drawnPx.width, place.y + drawnPx.height)
    canvas.drawBitmap(art, null, picture, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
    if (shades.isNotEmpty()) {
        val shade = Paint().apply { shader = shadeShader(shades, box, ground) }
        shadedAreas(shades, box).forEach { canvas.drawRect(RectF(it.left, it.top, it.right, it.bottom), shade) }
    }
    // Every pixel is opaque: the GPU need not blend what it draws.
    baked.setHasAlpha(false)
    return baked
}
