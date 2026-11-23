package codes.afk.velvet.core.designsystem.component

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.createBitmap
import codes.afk.velvet.core.designsystem.flight.croppedPicture
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** A blur is made at the smallest size where it is at most this many pixels wide, as the platform's own blur does. */
private const val MOST_SIGMA_AT_LEVEL = 4f

/** A 2 x 2 average blurs by this variance at each halving, in the hero's pixels squared, for each pixel of the size. */
private const val HALVINGS_VARIANCE = 1f / 12f

/** Each smaller size is half the one before. */
private const val HALF = .5f

/**
 * A hero's art made ready to be baked into [FlowingBlurArt]'s look for any place of its words: the art cut to the hero
 * as its `Image` cuts it, and its five blurs ([HeroBlurBands]), each made at the smallest size that holds it.
 * Everything heavy in the look is here, and none of it depends on where the words stand, so it is made as a finger
 * lands on a tile, before the page that tile opens is there; [bakeLook] then takes a few milliseconds. Made by
 * [prepareHeroArt].
 */
public class HeroArtBase
internal constructor(internal val sharp: Bitmap, internal val blurs: List<BandBlur>, internal val density: Float) {
    /** What it holds, in bytes, for a cache to count. */
    public val byteCount: Int
        get() = sharp.allocationByteCount + blurs.sumOf { it.pixels.data.size * Int.SIZE_BYTES }
}

/** One band's blur, saturated as the band says, made [scale] times smaller than the hero. */
internal class BandBlur(val band: BlurBand, val pixels: Pixels, val scale: Int)

/**
 * [art] cut to fill [width] x [height] pixels as a hero's `Image` cuts it, at [alignment], and blurred the five ways
 * [HeroBlurBands] say, at [density] pixels a dp. Heavy (tens of milliseconds): call it off the main thread. [art] must
 * be readable (not a hardware bitmap) and is left as it was.
 */
public fun prepareHeroArt(
    art: Bitmap,
    width: Int,
    height: Int,
    density: Float,
    alignment: BiasAlignment = HeroArtAlignment,
): HeroArtBase {
    val sharp = createBitmap(width, height)
    val box = Rect(0f, 0f, width.toFloat(), height.toFloat())
    val picture = croppedPicture(box, art.width / art.height.toFloat(), alignment)
    val fit =
        Matrix().apply {
            setScale(picture.width / art.width, picture.height / art.height)
            postTranslate(picture.left, picture.top)
        }
    Canvas(sharp).drawBitmap(art, fit, Paint(Paint.FILTER_BITMAP_FLAG))
    // Each smaller size from the one before it, as the platform's blur makes them: a picture halved is a 2 x 2 average.
    val levels = mutableListOf(sharp)
    val blurs = HeroBlurBands.map { band ->
        val sigma = band.sigma.value * density
        val level = levelFor(sigma)
        while (levels.size <= level) levels += halved(levels.last())
        val pixels = Pixels.of(levels[level])
        pixels.blur(sigmaAtLevel(sigma, level))
        pixels.saturate(band.saturation)
        BandBlur(band, pixels, 1 shl level)
    }
    levels.drop(1).forEach(Bitmap::recycle)
    return HeroArtBase(sharp, blurs, density)
}

/**
 * [FlowingBlurArt]'s look on this art, its blur beginning [blurTopPx] below the top (27 dp above the words): the art
 * sharp at the top and its five blurs fading in one after another from there, the low shade over them, and all of it
 * fading out from [solidTo] of the height to clear at the foot. A new bitmap, ready to draw; this is left as it was. A
 * few milliseconds: call it off the main thread.
 */
public fun HeroArtBase.bakeLook(blurTopPx: Float, solidTo: Float): Bitmap {
    val look = sharp.copy(Bitmap.Config.ARGB_8888, true)
    val canvas = Canvas(look)
    val width = look.width.toFloat()
    val height = look.height.toFloat()
    blurs.forEachIndexed { index, blur ->
        // Each band is drawn only where it shows: the next is whole, and so covers it, below its own whole line.
        val coveredFrom = blurs.getOrNull(index + 1)?.let { blurTopPx + it.band.wholeAt.value * density } ?: height
        canvas.drawBand(blur, blurTopPx, min(coveredFrom, height), width, density)
    }
    val shadeFrom = max(0f, blurTopPx - LowShade.ClearAbove.value * density)
    canvas.drawRect(0f, shadeFrom, width, height, lowShade(blurTopPx, height, density))
    canvas.drawRect(0f, height * solidTo, width, height, fadeIntoTheRoom(solidTo, height))
    // Uploaded now, not by the render thread in the first frame that draws it.
    look.prepareToDraw()
    return look
}

/** The smallest of the halved sizes at which a blur of [sigma] pixels is at most [MOST_SIGMA_AT_LEVEL] wide. Pure. */
internal fun levelFor(sigma: Float): Int {
    var level = 0
    while (sigma / (1 shl level) > MOST_SIGMA_AT_LEVEL) level++
    return level
}

/**
 * The blur left to make at [level], in that size's pixels, for one of [sigma] in the hero's: the halvings have already
 * blurred it by `(4^level - 1) / 12` of the hero's pixels squared. Pure.
 */
internal fun sigmaAtLevel(sigma: Float, level: Int): Float {
    val scale = (1 shl level).toFloat()
    val halvings = HALVINGS_VARIANCE * (scale * scale - 1f)
    return sqrt(max(0f, sigma * sigma - halvings)) / scale
}

private fun halved(picture: Bitmap): Bitmap {
    val half = createBitmap(max(1, picture.width / 2), max(1, picture.height / 2))
    Canvas(half).drawBitmap(picture, Matrix().apply { setScale(HALF, HALF) }, Paint(Paint.FILTER_BITMAP_FLAG))
    return half
}

/**
 * One band from where it begins to [until]: its blur faded in from clear to whole as its mask says, applied to the blur
 * where it is small, and drawn large. A straight fade sampled at each small row and drawn large is the same fade.
 */
private fun Canvas.drawBand(blur: BandBlur, blurTop: Float, until: Float, width: Float, density: Float) {
    val clear = blurTop + blur.band.clearAt.value * density
    if (clear >= until) return
    val whole = blurTop + blur.band.wholeAt.value * density
    val scale = blur.scale.toFloat()
    // The small rows that cover the band, and one more either side, which the large drawing reads between.
    val first = (floor(clear / scale).toInt() - 1).coerceIn(0, blur.pixels.height - 1)
    val last = (ceil(until / scale).toInt() + 1).coerceIn(first + 1, blur.pixels.height)
    val masked = blur.pixels.rows(first, last) { row -> ((row + HALF) * scale - clear) / (whole - clear) }
    val picture = BitmapShader(masked.toBitmap(), Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
    picture.setLocalMatrix(
        Matrix().apply {
            setScale(scale, scale)
            postTranslate(0f, first * scale)
        }
    )
    drawRect(0f, max(0f, clear), width, until, Paint(Paint.FILTER_BITMAP_FLAG).apply { shader = picture })
}

/** `.lowshade` ([LowShade]) for a blur beginning at [blurTop]. */
private fun lowShade(blurTop: Float, height: Float, density: Float): Paint {
    fun at(y: Float) = (y / height).coerceIn(0f, 1f)
    fun ink(alpha: Float) = VelvetColors.page.copy(alpha = alpha).toArgb()
    val shade =
        LinearGradient(
            0f,
            0f,
            0f,
            height,
            intArrayOf(ink(0f), ink(LowShade.FIRST), ink(LowShade.SECOND), ink(LowShade.FOOT)),
            floatArrayOf(
                at(blurTop - LowShade.ClearAbove.value * density),
                at(blurTop + LowShade.FirstBelow.value * density),
                at(blurTop + LowShade.SecondBelow.value * density),
                1f,
            ),
            Shader.TileMode.CLAMP,
        )
    return Paint().apply { shader = shade }
}

/** `.artwrap`'s mask over all of it: whole down to [solidTo] of the height, clear at the foot. */
private fun fadeIntoTheRoom(solidTo: Float, height: Float): Paint {
    val mask =
        LinearGradient(
            0f,
            0f,
            0f,
            height,
            intArrayOf(AndroidColor.BLACK, AndroidColor.BLACK, AndroidColor.TRANSPARENT),
            floatArrayOf(0f, solidTo, 1f),
            Shader.TileMode.CLAMP,
        )
    return Paint().apply {
        shader = mask
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
    }
}
