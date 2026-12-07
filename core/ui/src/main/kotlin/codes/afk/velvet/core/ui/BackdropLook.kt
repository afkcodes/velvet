package codes.afk.velvet.core.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.times
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import codes.afk.velvet.core.designsystem.component.ShadeStop
import kotlin.math.roundToInt

/**
 * How a TV page's picture is baked with its shades (TV Home's `.th-stage`, a title page's `.ts .art`), in the mock's
 * dp, which the bake scales to its pixels: a [stage] of [ground] (the paper's own on Ink and Charcoal; Ink's on the
 * light paper, where the stage is Ink's), and in it the title's picture in its box [art], cut to fill it at
 * [alignment], under two shades of the ground: [left] across the box from its left edge and [foot] up from [footAt]
 * over [footHeight]; then across the whole stage, under a top bar, [top] in black over [topHeight] (none without
 * stops). Each shade's stops are a share of its run from its edge and the ground's opacity there.
 */
@Immutable
public data class BackdropLook(
    val ground: Color,
    val stage: DpSize,
    val art: DpRect,
    val alignment: Alignment,
    val left: List<ShadeStop>,
    val foot: List<ShadeStop>,
    val footAt: Dp,
    val footHeight: Dp,
    val top: List<ShadeStop> = emptyList(),
    val topHeight: Dp = 0.dp,
)

/**
 * [look] baked over [art] into one opaque picture [width] by [height] pixels (the stage's size scaled): the ground, the
 * art cut into its box as an `Image` with `ContentScale.Crop` cuts it, and each shade painted once over only the part
 * it darkens. Drawn, it is one textured pass where the ground, the art and three shades were five. A new bitmap in
 * software: call it off the main thread. [art] must be readable and is left as it was.
 */
public fun bakeStage(art: Bitmap, width: Int, height: Int, look: BackdropLook): Bitmap {
    val baked = createBitmap(width, height)
    val canvas = Canvas(baked)
    val scale = width / look.stage.width.value
    fun px(dp: Dp): Float = dp.value * scale
    canvas.drawColor(look.ground.toArgb())
    val box = RectF(px(look.art.left), px(look.art.top), px(look.art.right), px(look.art.bottom))
    canvas.save()
    canvas.clipRect(box)
    canvas.drawBitmap(art, null, cut(art, box, look.alignment), Paint(Paint.FILTER_BITMAP_FLAG))
    val shade = Paint()
    if (look.left.isNotEmpty()) {
        shade.shader = gradient(box.left, 0f, box.right, 0f, look.ground, look.left)
        canvas.drawRect(box.left, box.top, box.left + box.width() * reach(look.left), box.bottom, shade)
    }
    if (look.foot.isNotEmpty()) {
        val footAt = px(look.footAt)
        val footRun = px(look.footHeight)
        shade.shader = gradient(0f, footAt, 0f, footAt - footRun, look.ground, look.foot)
        canvas.drawRect(box.left, footAt - footRun * reach(look.foot), box.right, footAt, shade)
    }
    canvas.restore()
    if (look.top.isNotEmpty()) {
        val top = px(look.topHeight)
        shade.shader = gradient(0f, 0f, 0f, top, Color.Black, look.top)
        canvas.drawRect(0f, 0f, width.toFloat(), top * reach(look.top), shade)
    }
    // Every pixel is opaque: the GPU need not blend what it draws.
    baked.setHasAlpha(false)
    return baked
}

/** Where [art] stands when cut to fill [box] at [alignment], as `ContentScale.Crop` cuts it. */
private fun cut(art: Bitmap, box: RectF, alignment: Alignment): RectF {
    val boxSize = Size(box.width(), box.height())
    val source = Size(art.width.toFloat(), art.height.toFloat())
    val drawn = source * ContentScale.Crop.computeScaleFactor(source, boxSize)
    val drawnPx = IntSize(drawn.width.roundToInt(), drawn.height.roundToInt())
    val boxPx = IntSize(box.width().roundToInt(), box.height().roundToInt())
    val place = alignment.align(drawnPx, boxPx, LayoutDirection.Ltr)
    val left = box.left + place.x
    val top = box.top + place.y
    return RectF(left, top, left + drawnPx.width, top + drawnPx.height)
}

/** A shade of [color] from (x0, y0), its edge, towards (x1, y1), through [stops]. */
private fun gradient(x0: Float, y0: Float, x1: Float, y1: Float, color: Color, stops: List<ShadeStop>): Shader =
    LinearGradient(
        x0,
        y0,
        x1,
        y1,
        IntArray(stops.size) { color.copy(alpha = stops[it].alpha).toArgb() },
        FloatArray(stops.size) { stops[it].position },
        Shader.TileMode.CLAMP,
    )

/** How far from its edge, as a share of its run, a shade darkens anything: past its last dark stop it is clear. */
internal fun reach(stops: List<ShadeStop>): Float {
    val lastDark = stops.indexOfLast { it.alpha > 0f }
    if (lastDark < 0) return 0f
    return stops.getOrNull(lastDark + 1)?.position ?: 1f
}
