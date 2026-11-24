package codes.afk.velvet.core.designsystem.icon

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.PathParser
import androidx.core.graphics.createBitmap

/** Remix draws on a 24 x 24 grid. */
private const val GRID = 24f

/**
 * [this] icon drawn into a square bitmap [sizePx] wide, in [tint]: the glyph [RemixIcon.vector] would draw for
 * [active]. For what the platform draws itself and Compose cannot reach, such as the buttons of the picture-in-picture
 * window. Small and quick, but not free: build it once and keep it.
 */
public fun RemixIcon.toBitmap(sizePx: Int, tint: Color, active: Boolean = false): Bitmap {
    val symbol = if (active || solid) activeName else restName
    val path = PathParser().parsePathString(checkNotNull(RemixPaths[symbol])).toPath().asAndroidPath()
    val bitmap = createBitmap(sizePx, sizePx)
    Canvas(bitmap).apply {
        scale(sizePx / GRID, sizePx / GRID)
        drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tint.toArgb() })
    }
    return bitmap
}
