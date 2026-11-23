package codes.afk.velvet.core.designsystem.flight

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.createBitmap

private const val COOL = 0xFF1565C0.toInt()
private const val TEAL = 0xFF00695C.toInt()
private const val LINES = 0xFF0D47A1.toInt()
private const val BLACK = 0xFF000000.toInt()
private const val CLEAR = 0x00000000
private const val LINE_EVERY = 7
private const val SOLID_TO = .6f

/**
 * A made-up hero's look, [width] by [height]: cool blue going to teal, with lines across so a picture a pixel off would
 * show, and fading out over its lower 40 %, as a hero's look fades into the room.
 */
internal fun madeUpLook(width: Int, height: Int): ImageBitmap {
    val bitmap = createBitmap(width, height)
    val canvas = Canvas(bitmap)
    val paint = Paint()
    paint.shader = LinearGradient(0f, 0f, 0f, height.toFloat(), COOL, TEAL, Shader.TileMode.CLAMP)
    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
    paint.shader = null
    paint.color = LINES
    for (y in 0 until height step LINE_EVERY) canvas.drawRect(0f, y.toFloat(), width.toFloat(), y + 1f, paint)
    val fade = Paint()
    fade.shader =
        LinearGradient(
            0f,
            0f,
            0f,
            height.toFloat(),
            intArrayOf(BLACK, BLACK, CLEAR),
            floatArrayOf(0f, SOLID_TO, 1f),
            Shader.TileMode.CLAMP,
        )
    fade.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fade)
    return bitmap.copy(Bitmap.Config.ARGB_8888, false).asImageBitmap()
}
