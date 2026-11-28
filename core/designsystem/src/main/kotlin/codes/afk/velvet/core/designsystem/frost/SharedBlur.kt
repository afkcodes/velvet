package codes.afk.velvet.core.designsystem.frost

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.RememberObserver
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.unit.IntSize

/**
 * One blur of a whole [Backdrop] per glass recipe, for a backdrop that many pieces of glass read at once and that
 * changes many times a second (the player's copy of its film, ADR 0015). Each piece of glass then draws its part of the
 * one blur, where on its own it would redraw and blur the backdrop itself: on the POCO six pieces of glass over the
 * film were 24 render passes a frame, and are 5 this way.
 *
 * Created when the backdrop is remembered with `shared = true`; its layers go with it.
 */
internal class SharedBlurs(private val context: GraphicsContext) : RememberObserver {
    private val byStyle = arrayOfNulls<SharedBlur>(GlassStyle.entries.size)

    /** The one blur of the backdrop under [style]'s recipe, made the first time glass asks for it. */
    fun of(style: GlassStyle): SharedBlur =
        byStyle[style.ordinal] ?: SharedBlur(context).also { byStyle[style.ordinal] = it }

    override fun onRemembered() = Unit

    override fun onForgotten() = release()

    override fun onAbandoned() = release()

    private fun release() {
        byStyle.forEachIndexed { index, blur ->
            blur?.release(context)
            byStyle[index] = null
        }
    }
}

/**
 * The backdrop drawn small through one recipe's blur ([blurred]), and that blur kept as a picture of its own ([held])
 * that glass draws. The blur sits inside [held] so that the platform runs it once whenever the backdrop changes: drawn
 * straight into several pieces of glass it would run again for each one's clip.
 *
 * Both are recorded once for a size and a scale and then left alone: they refer to the backdrop's recording, so a new
 * frame of what is behind redraws them on the render thread with nothing recorded or recomposed.
 */
internal class SharedBlur(context: GraphicsContext) {
    private val blurred = context.createGraphicsLayer()
    val held: GraphicsLayer =
        context.createGraphicsLayer().apply { compositingStrategy = CompositingStrategy.Offscreen }
    private var recordedFor = IntSize.Zero
    private var scaleFor = 0f
    private var sigmaFor = -1f

    /**
     * Brings the blur up to date for a backdrop [source] drawn at [scale] into [size] pixels, with [sigma]. The blur is
     * the layer's effect and the saturation its paint, applied as it is drawn into [held]: as a second effect after the
     * blur it was a render pass of its own at every new frame behind.
     */
    @RequiresApi(Build.VERSION_CODES.S)
    fun update(scope: DrawScope, source: GraphicsLayer, size: IntSize, scale: Float, sigma: Float, saturation: Float) {
        if (sigma != sigmaFor) {
            blurred.renderEffect = blurEffect(sigma)
            blurred.colorFilter = saturationFilter(saturation)
            sigmaFor = sigma
        }
        if (size == recordedFor && scale == scaleFor) return
        recordedFor = size
        scaleFor = scale
        blurred.record(scope, scope.layoutDirection, size) {
            scale(scale, scale, pivot = Offset.Zero) { drawLayer(source) }
        }
        held.record(scope, scope.layoutDirection, size) { drawLayer(blurred) }
    }

    fun release(context: GraphicsContext) {
        context.releaseGraphicsLayer(held)
        context.releaseGraphicsLayer(blurred)
    }
}
