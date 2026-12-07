package codes.afk.velvet.core.designsystem.icon

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.graphics.vector.toPath
import androidx.core.graphics.createBitmap

/**
 * [this] glyph drawn into a square bitmap [sizePx] wide, in [tint]: the very vector [VelvetGlyph.vector] gives for
 * [active], path by path. For what the platform draws itself and Compose cannot reach, such as the buttons of the
 * picture-in-picture window. Small and quick, but not free: build it once and keep it.
 */
public fun VelvetGlyph.toBitmap(sizePx: Int, tint: Color, active: Boolean = false): Bitmap {
    val vector = vector(active)
    val bitmap = createBitmap(sizePx, sizePx)
    val canvas = Canvas(bitmap)
    canvas.scale(sizePx / vector.viewportWidth, sizePx / vector.viewportHeight)
    // Every glyph's lines have round caps and joins, as Hanji draws them (VelvetGlyph's drawingVector).
    val paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tint.toArgb()
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
    vector.root.forEach { node -> if (node is VectorPath) canvas.drawMark(node, paint) }
    return bitmap
}

/** One path of a glyph: filled if it has a fill, stroked if it has a stroke. */
private fun Canvas.drawMark(mark: VectorPath, paint: Paint) {
    val path = mark.pathData.toPath().apply { fillType = mark.pathFillType }.asAndroidPath()
    if (mark.fill != null) drawPath(path, paint.apply { style = Paint.Style.FILL })
    if (mark.stroke != null) {
        drawPath(
            path,
            paint.apply {
                style = Paint.Style.STROKE
                strokeWidth = mark.strokeLineWidth
            },
        )
    }
}
