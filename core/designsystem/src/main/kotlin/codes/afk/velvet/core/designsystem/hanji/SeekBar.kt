package codes.afk.velvet.core.designsystem.hanji

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.DrawResult
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.focus.SoftShadow
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

private val Track = 4.dp
private val ChapterGap = 3.dp
private val Thumb = 14.dp

/** In TV focus the line is half as thick again (6 dp) and the thumb 20 dp. */
private const val FOCUSED_TRACK = 1.5f
private val FocusedThumb = 20.dp

/** The track is a grey that shows on a dark frame and on a white one; what is buffered a lighter grey (`.vv-scrub`). */
private val TrackGrey = Color(red = 140, green = 140, blue = 140, alpha = (0.55f * 255).toInt())
private val BufferGrey = Color(red = 215, green = 215, blue = 215, alpha = (0.75f * 255).toInt())

/** No keyline: two soft shadows under the bar keep it seen over a bright frame (`0 1px 3px` .45, `0 0 8px` .25). */
private val NearShadow = SoftShadow(offsetX = 0.dp, offsetY = 1.dp, blur = 3.dp, spread = 0.dp)
private const val NEAR_SHADOW_ALPHA = 0.45f
private val WideShadow = SoftShadow(offsetX = 0.dp, offsetY = 0.dp, blur = 8.dp, spread = 0.dp)
private const val WIDE_SHADOW_ALPHA = 0.25f
private val ThumbShadow = SoftShadow(offsetX = 0.dp, offsetY = 1.dp, blur = 4.dp, spread = 0.dp)
private const val THUMB_SHADOW_ALPHA = 0.4f

/**
 * The player's seek bar (Hanji's Scrubber as `.vv-scrub` draws it, ADR 0020): a 4 dp track cut by 3 dp gaps where
 * [chapters] start (fractions of the length, 0 to 1, in order), what is [buffered] in a lighter grey, the [position] in
 * the accent, and a 14 dp accent thumb at its end. It has no keyline: soft shadows under it keep it seen over a white
 * frame. On TV it takes focus ([focus], 0 at rest to 1 in focus, as `TvFocusProgress` gives it): the line thickens to 6
 * dp and the thumb grows to 20. [position], [buffered] and [focus] are read while drawing, so playback and focus
 * recompose nothing; the thumb and the shadows are drawn beyond its 4 dp, so leave them room. Draw it in a
 * `StageTheme`: the player is a stage.
 */
@Composable
public fun SeekBar(
    position: () -> Float,
    buffered: () -> Float,
    modifier: Modifier = Modifier,
    chapters: ImmutableList<Float> = persistentListOf(),
    focus: () -> Float = AtRest,
) {
    val accent = VelvetTheme.colors.accent
    Spacer(
        modifier.height(Track).drawWithCache {
            val bar = SeekGeometry(chapters, size.width, size.height, ChapterGap.toPx())
            drawSeekBar(bar, accent, BarReads(position, buffered, focus))
        }
    )
}

/** A bar that never takes focus (the phone's). */
private val AtRest: () -> Float = { 0f }

/** What the bar reads while it draws. */
private class BarReads(val position: () -> Float, val buffered: () -> Float, val focus: () -> Float)

private fun CacheDrawScope.drawSeekBar(bar: SeekGeometry, accent: Color, reads: BarReads): DrawResult = onDrawBehind {
    val focused = reads.focus().coerceIn(0f, 1f)
    val thick = 1f + (FOCUSED_TRACK - 1f) * focused
    val buffer = bar.x(reads.buffered().coerceIn(0f, 1f))
    val played = bar.x(reads.position().coerceIn(0f, 1f))
    val middle = size.height / 2f
    // In focus the line thickens about its middle: the same shapes, drawn taller.
    scale(scaleX = 1f, scaleY = thick, pivot = Offset(0f, middle)) {
        val corner = size.height / 2f
        with(WideShadow) { drawShadow(WIDE_SHADOW_ALPHA, corner.toDp()) }
        with(NearShadow) { drawShadow(NEAR_SHADOW_ALPHA, corner.toDp()) }
        // By index: an iterator would be an allocation every frame.
        for (i in bar.segments.indices) {
            val segment = bar.segments[i]
            drawPath(segment, TrackGrey)
            clipRect(right = buffer) { drawPath(segment, BufferGrey) }
            clipRect(right = played) { drawPath(segment, accent) }
        }
    }
    val thumb = Thumb + (FocusedThumb - Thumb) * focused
    val radius = thumb.toPx() / 2f
    translate(played - radius, middle - radius) {
        with(ThumbShadow) { drawShadowOf(radius * 2, radius * 2, THUMB_SHADOW_ALPHA, thumb / 2) }
    }
    drawCircle(accent, radius, Offset(played, middle))
}

/**
 * The bar's segments as shapes, made when its size or its chapters change: the first rounded at its start, the last at
 * its end, the gaps between them taken out of the width in proportion to each chapter's length.
 */
private class SeekGeometry(chapters: List<Float>, private val width: Float, height: Float, private val gap: Float) {
    private val bounds: FloatArray
    private val starts: FloatArray
    val segments: List<Path>

    init {
        val cuts = chapters.filter { it > 0f && it < 1f }
        starts =
            FloatArray(cuts.size + 2).also { all ->
                cuts.forEachIndexed { i, cut -> all[i + 1] = cut }
                all[cuts.size + 1] = 1f
            }
        val usable = width - gap * cuts.size
        bounds = FloatArray(starts.size) { i -> usable * starts[i] + gap * i.coerceAtMost(cuts.size) }
        val round = CornerRadius(height / 2f)
        segments =
            List(starts.size - 1) { i ->
                val left = bounds[i]
                val right = bounds[i + 1] - if (i < starts.size - 2) gap else 0f
                Path().apply {
                    addRoundRect(
                        RoundRect(
                            left = left,
                            top = 0f,
                            right = right,
                            bottom = height,
                            topLeftCornerRadius = if (i == 0) round else CornerRadius.Zero,
                            bottomLeftCornerRadius = if (i == 0) round else CornerRadius.Zero,
                            topRightCornerRadius = if (i == starts.size - 2) round else CornerRadius.Zero,
                            bottomRightCornerRadius = if (i == starts.size - 2) round else CornerRadius.Zero,
                        )
                    )
                }
            }
    }

    /** Where, in pixels, the moment [fraction] of the length is: in its chapter's segment, in proportion to it. */
    fun x(fraction: Float): Float {
        if (fraction >= 1f) return width
        var i = 0
        while (i < starts.size - 2 && fraction >= starts[i + 1]) i++
        val within = (fraction - starts[i]) / (starts[i + 1] - starts[i])
        val right = bounds[i + 1] - if (i < starts.size - 2) gap else 0f
        return bounds[i] + (right - bounds[i]) * within
    }
}
