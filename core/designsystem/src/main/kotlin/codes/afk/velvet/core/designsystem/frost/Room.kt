package codes.afk.velvet.core.designsystem.frost

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.core.graphics.scale
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** CSS's `ease`, the curve of the room's crossfade. */
private val CssEase = CubicBezierEasing(.25f, .1f, .25f, 1f)

/**
 * The room behind the top of Home (`.room` in the mock): the front title's art, blurred once into light ([picture],
 * made by [bakeRoomPicture]), a fine grain, and a veil of ink that lets it light the top of the page and has it gone by
 * the middle (30 % ink at the top, 62 % at 52 %, 90 % at 80 %, ink at the foot). It is [Frost.RoomHeight] tall and as
 * wide as it is given; it takes no touch.
 *
 * A new picture comes in over the old in 1.1 s, through the draw phase: nothing recomposes while it fades. The first
 * picture is simply there. The picture was baked off the main thread, so this costs one small texture stretched by the
 * GPU, a tiled grain and one gradient.
 */
@Composable
public fun Room(picture: ImageBitmap?, modifier: Modifier = Modifier) {
    val fade = remember { RoomFade(picture) }
    LaunchedEffect(fade, picture) { fade.to(picture) }
    val grain = rememberGrainTile()
    Spacer(
        modifier
            .fillMaxWidth()
            .height(Frost.RoomHeight)
            .clipToBounds()
            .clearAndSetSemantics {}
            .drawWithCache {
                val veil =
                    Brush.verticalGradient(
                        0f to Frost.Ground.copy(alpha = Frost.ROOM_VEIL_TOP),
                        Frost.ROOM_VEIL_MID_AT to Frost.Ground.copy(alpha = Frost.ROOM_VEIL_MID),
                        Frost.ROOM_VEIL_LOW_AT to Frost.Ground.copy(alpha = Frost.ROOM_VEIL_LOW),
                        1f to Frost.Ground,
                    )
                // Read here, so a tile that lands rebuilds this cache and nothing recomposes.
                val grainPaint = grain.value?.let(::grainPaint)
                onDrawBehind {
                    drawRect(Frost.Ground)
                    fade.under?.let { drawRoomPicture(it, if (fade.over == null) 1f - fade.value else 1f) }
                    fade.over?.let { drawRoomPicture(it, fade.value) }
                    // The grain is under the veil, as the mock's `.grain` is under `.room::after`.
                    if (grainPaint != null) {
                        drawIntoCanvas { it.nativeCanvas.drawRect(0f, 0f, size.width, size.height, grainPaint) }
                    }
                    drawRect(veil)
                }
            }
    )
}

/**
 * The room's picture from [cover], any size: cover-cropped to a square about its centre (the mock's `object-fit:
 * cover`), then blurred, saturated and darkened as [RoomBake] does. Heavy: call it off the main thread (the image
 * loader's transformations run there). [cover] is left as it was.
 */
public fun bakeRoomPicture(cover: Bitmap): Bitmap {
    val side = min(cover.width, cover.height)
    // A copy of the middle square, made small: the cover itself belongs to the image loader's cache.
    val square = Bitmap.createBitmap(cover, (cover.width - side) / 2, (cover.height - side) / 2, side, side)
    val sample = square.scale(RoomBake.SAMPLE, RoomBake.SAMPLE)
    val pixels = IntArray(RoomBake.SAMPLE * RoomBake.SAMPLE)
    sample.getPixels(pixels, 0, RoomBake.SAMPLE, 0, 0, RoomBake.SAMPLE, RoomBake.SAMPLE)
    listOf(square, sample).distinct().filter { it !== cover }.forEach(Bitmap::recycle)
    val baked = Bitmap.createBitmap(RoomBake.bake(pixels), RoomBake.EDGE, RoomBake.EDGE, Bitmap.Config.ARGB_8888)
    // Uploaded here, not by the render thread in the frame that first draws it.
    baked.prepareToDraw()
    return baked
}

/**
 * Bakes the room's grain for [density] now, if it is not yet: heavy, so off the main thread. A room drawn after this
 * has its grain from its first frame; a screenshot test calls it so what it captures never waits on a background
 * thread.
 */
public fun bakeRoomGrain(density: Float) {
    Grain.tile(density)
}

/** The baked picture, drawn where the mock draws its `img`: 900 dp square, centred, 60 dp above the room's top. */
private fun DrawScope.drawRoomPicture(picture: ImageBitmap, alpha: Float) {
    val pixel = Frost.RoomPicture.toPx() / RoomBake.SAMPLE
    val edge = (RoomBake.EDGE * pixel).roundToInt()
    val top = Frost.RoomPictureTop.toPx() - RoomBake.PAD * pixel
    drawImage(
        image = picture,
        dstOffset = IntOffset(((size.width - edge) / 2f).roundToInt(), top.roundToInt()),
        dstSize = IntSize(edge, edge),
        alpha = alpha.coerceIn(0f, 1f),
        filterQuality = FilterQuality.Low,
    )
}

private fun grainPaint(tile: Bitmap): Paint =
    Paint().apply {
        shader = BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        // An alpha-only tile takes the paint's colour: the mock's noise is white.
        color = Color.White.toArgb()
    }

/** The grain tile, baked once off the main thread. A room with no tile yet is the same room, a little less grained. */
@Composable
private fun rememberGrainTile(): State<Bitmap?> {
    val density = LocalDensity.current.density
    val tile = remember(density) { mutableStateOf(Grain.baked(density)) }
    if (tile.value == null) {
        LaunchedEffect(density) { tile.value = withContext(Dispatchers.Default) { Grain.tile(density) } }
    }
    return tile
}

/**
 * The old picture and the new one coming in over it: the new one rises from transparent to opaque over
 * [Frost.ROOM_CROSSFADE_MS], and what was under it goes when it has. A picture that changes again mid-fade comes in
 * over whatever showed most.
 */
@Stable
private class RoomFade(initial: ImageBitmap?) {
    var under: ImageBitmap? by mutableStateOf(null)
        private set

    var over: ImageBitmap? by mutableStateOf(initial)
        private set

    private val progress = Animatable(1f)
    val value: Float
        get() = progress.value

    suspend fun to(next: ImageBitmap?) {
        if (next === over) return
        under = if (progress.value < HALF && under != null) under else over
        over = next
        if (under == null) {
            progress.snapTo(1f)
            return
        }
        progress.snapTo(0f)
        progress.animateTo(1f, tween(Frost.ROOM_CROSSFADE_MS, easing = CssEase))
        under = null
    }

    private companion object {
        const val HALF = .5f
    }
}
