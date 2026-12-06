package codes.afk.velvet.core.designsystem.focus

import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import codes.afk.velvet.core.designsystem.artwork.thumbnail
import kotlin.math.roundToInt
import kotlin.math.tan
import kotlinx.coroutines.flow.filterNotNull

/**
 * The halo is the card's own artwork, this much larger, blurred and saturated: it spills the colours onto the black.
 */
private const val HALO_SCALE = 1.22f
private const val HALO_ALPHA = 0.72f
private const val HALO_BORDER_PX = 3
private const val HALO_LONG_EDGE_PX = 10
private const val HALO_BLUR_PASSES = 4

/** The halo is drawn from `saturate(1.7)` artwork. */
private val HaloSaturation = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.7f) })

/**
 * The light behind a focused card: a pre-downscaled copy of the card's own artwork, scaled up with smooth filtering
 * (see [thumbnail]). It is built the first time the card is lit and rebuilt only if the artwork changes, so there is no
 * `RenderEffect` and nothing is allocated while the card animates.
 *
 * A card whose artwork is in graphics memory names a [haloArt]: the copy is then made from the small, readable picture
 * that loads ([follow]), and the artwork itself is never drawn into it. Without one, the copy is drawn from the
 * artwork, which must then be readable (a software picture).
 */
internal class ProjectorHalo(
    private val artwork: State<Painter>,
    private val haloArt: State<HaloArt?>,
    kind: CardKind,
) {
    private val innerWidth: Int
    private val innerHeight: Int
    private var source: Painter? = null
    private var sourceSize = Size.Unspecified
    private var thumbnail: ImageBitmap? = null

    /** The copy made from [haloArt]'s small picture, read while drawing: the light appears when it arrives. */
    private var fromSmall by mutableStateOf<SmallLight?>(null)

    init {
        val ratio = kind.aspectRatio
        innerWidth = if (ratio >= 1f) HALO_LONG_EDGE_PX else (HALO_LONG_EDGE_PX * ratio).roundToInt()
        innerHeight = if (ratio >= 1f) (HALO_LONG_EDGE_PX / ratio).roundToInt() else HALO_LONG_EDGE_PX
    }

    /**
     * Until cancelled: the first time the card is [lit], and again whenever its [haloArt] changes, loads the small
     * picture and makes the light's copy from it, once (a picture that cannot be had is not asked for again).
     */
    suspend fun follow(lit: () -> Boolean) {
        snapshotFlow { haloArt.value?.takeIf { lit() } }
            .filterNotNull()
            .collect { art ->
                if (fromSmall?.art !== art)
                    fromSmall = SmallLight(art, art.small(innerWidth, innerHeight)?.let(::copyOf))
            }
    }

    /** Draws the halo behind the card at [strength] (0 to 1) of its full opacity. */
    fun DrawScope.drawHalo(strength: Float) {
        val art = haloArt.value
        val image = (if (art == null) thumbnailFor(artwork.value) else fromSmall?.imageOf(art)) ?: return
        // One thumbnail pixel is this many pixels on screen; the transparent frame adds three more on every side.
        val texelWidth = size.width * HALO_SCALE / innerWidth
        val texelHeight = size.height * HALO_SCALE / innerHeight
        val width = image.width * texelWidth
        val height = image.height * texelHeight
        drawImage(
            image = image,
            dstOffset = IntOffset(((size.width - width) / 2f).roundToInt(), ((size.height - height) / 2f).roundToInt()),
            dstSize = IntSize(width.roundToInt(), height.roundToInt()),
            alpha = HALO_ALPHA * strength,
            colorFilter = HaloSaturation,
            filterQuality = FilterQuality.High,
        )
    }

    private fun DrawScope.thumbnailFor(painter: Painter): ImageBitmap {
        val cached = thumbnail
        // An artwork that is still loading reports no size; the size appearing is what tells us to build again.
        if (cached != null && source === painter && sourceSize == painter.intrinsicSize) return cached
        val built = painter.thumbnail(innerWidth, innerHeight, HALO_BORDER_PX, HALO_BLUR_PASSES, this, layoutDirection)
        source = painter
        sourceSize = painter.intrinsicSize
        thumbnail = built
        return built
    }

    /** The copy [thumbnailFor] makes, from a small picture drawn whole into it as the artwork would be. */
    private fun copyOf(small: ImageBitmap): ImageBitmap =
        BitmapPainter(small)
            .thumbnail(innerWidth, innerHeight, HALO_BORDER_PX, HALO_BLUR_PASSES, Unscaled, LayoutDirection.Ltr)

    /** A light's copy and the [art] it was made from; [image] is null when that art had no picture. */
    private class SmallLight(val art: HaloArt, private val image: ImageBitmap?) {
        fun imageOf(current: HaloArt): ImageBitmap? = image.takeIf { current === art }
    }

    private companion object {
        /** A bitmap drawn into a bitmap reads no density. */
        val Unscaled = Density(1f)
    }
}

/** Dimmed siblings keep 42% of their brightness and 65% of their saturation. */
internal val ProjectorDim = DimLevels(brightness = 0.42f, saturation = 0.65f)

/** The glint: a skewed band of light, 42% of the card wide, that sweeps across once from left to right. */
private const val GLINT_WIDTH = 0.42f
private const val GLINT_HEIGHT = 1.6f
private const val GLINT_PEAK_STOP = 0.5f
private const val GLINT_PEAK_ALPHA = 0.32f
private const val GLINT_START = -0.7f
private const val GLINT_END = 1.4f
private val GlintSkew = tan(Math.toRadians(-14.0)).toFloat()

/** The brush of the glint for a card [width] wide; it lives in the band's own coordinates. */
internal fun glintBrush(width: Float): Brush =
    Brush.horizontalGradient(
        0f to Color.Transparent,
        GLINT_PEAK_STOP to Color.White.copy(alpha = GLINT_PEAK_ALPHA),
        1f to Color.Transparent,
        startX = 0f,
        endX = width * GLINT_WIDTH,
    )

/** Draws the glint at [progress] (0 to 1); outside that open range nothing is drawn. */
internal fun ContentDrawScope.drawGlint(brush: Brush, progress: Float) {
    if (progress <= 0f || progress >= 1f) return
    val x = (GLINT_START + (GLINT_END - GLINT_START) * progress) * size.width
    val canvas = drawContext.canvas
    canvas.save()
    canvas.translate(x, size.height / 2f)
    canvas.skew(GlintSkew, 0f)
    drawRect(
        brush,
        topLeft = Offset(0f, -size.height * GLINT_HEIGHT / 2f),
        size = Size(size.width * GLINT_WIDTH, size.height * GLINT_HEIGHT),
    )
    canvas.restore()
}
