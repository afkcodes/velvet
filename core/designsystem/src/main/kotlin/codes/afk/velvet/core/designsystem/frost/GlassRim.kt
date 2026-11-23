package codes.afk.velvet.core.designsystem.frost

import android.graphics.Paint
import android.graphics.RectF
import android.os.Build
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp

/**
 * Frost's edge, the mock's `box-shadow: inset 0 0 0 1px <rim>, inset 0 1px 0 <top>`: a hairline just inside the shape
 * and its top catching the light. [fit] it to a size and a corner; drawing it then allocates nothing.
 */
internal class GlassRim {
    private val topPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val outer = RectF()
    private val inner = RectF()
    private var rim = Color.Transparent
    private var corner = CornerRadius.Zero

    fun Density.fit(size: Size, recipe: GlassRecipe, corner: CornerRadius) {
        rim = recipe.rimAll
        this@GlassRim.corner = corner
        topPaint.color = recipe.rimTop.toArgb()
        outer.set(0f, 0f, size.width, size.height)
        inner.set(0f, Frost.RimTopWidth.toPx(), size.width, size.height)
    }

    fun DrawScope.drawRim() {
        // `inset 0 0 0 1px`: a line just inside the edge.
        val width = Frost.RimAllWidth.toPx()
        drawRoundRect(
            color = rim,
            topLeft = Offset(width / 2f, width / 2f),
            size = Size(size.width - width, size.height - width),
            cornerRadius = CornerRadius((corner.x - width / 2f).coerceAtLeast(0f)),
            style = Stroke(width),
        )
        // `inset 0 1px 0`: the top edge catching light, the shape less itself moved down 1 dp. A double round rect is
        // drawn analytically, where a path would need a mask; it arrived in Android 10.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val innerRadius = corner.x.coerceAtMost(inner.height() / 2f)
            drawIntoCanvas {
                it.nativeCanvas.drawDoubleRoundRect(
                    outer,
                    corner.x,
                    corner.x,
                    inner,
                    innerRadius,
                    innerRadius,
                    topPaint,
                )
            }
        }
    }
}

/**
 * A quiet surface set into glass that is already frost (a control on a sheet or a panel): [fill] under the chrome
 * glass's own rim and lit top edge, and no blur of its own. Frost over a sheet would read the sheet's glass, which
 * holds nothing the sheet has not already blurred, and wherever it has no backdrop it is the solid stand-in: a dark
 * slab in the sheet.
 */
internal fun Modifier.glassInlay(fill: Color, radius: Dp = GlassPill): Modifier = drawWithCache {
    val corner = CornerRadius(radius.toPx().coerceAtMost(size.minDimension / 2f))
    val rim = GlassRim()
    with(rim) { fit(size, Frost.NavGlass, corner) }
    onDrawBehind {
        drawRoundRect(fill, cornerRadius = corner)
        with(rim) { drawRim() }
    }
}
