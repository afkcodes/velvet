package codes.afk.velvet.feature.player.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.playback.PlaybackProgress
import codes.afk.velvet.feature.player.PlayerLive
import codes.afk.velvet.feature.player.fractionAt
import codes.afk.velvet.feature.player.scrubPositionMs
import codes.afk.velvet.feature.player.timeLabel

private const val NO_DRAG = -1f
private val Track = Color.White.copy(alpha = 0.28f)
private val Buffered = Color.White.copy(alpha = 0.5f)
private val TouchHeight = 48.dp
private val TrackHeight = 4.dp
private val ThumbRadius = 7.dp
private val ThumbRadiusDragged = 10.dp
private val TimeWidth = 56.dp

/** What the bar reads while it draws: the position as the player reports it, and where a finger has dragged it. */
private class ScrubReads(val progress: () -> PlaybackProgress, val drag: () -> Float)

/** How the bar is touched. */
private class ScrubTouch(val onDrag: (Float) -> Unit, val onStart: () -> Unit, val onEnd: (Long) -> Unit)

/**
 * Elapsed time, the scrub bar and the time left. The position arrives a few times a second and is read only where it is
 * drawn (the bar's draw lambda, the two small time texts), so the screen around it never recomposes with it. With
 * [interactive] the bar can be tapped and dragged (phone); without it it only shows (TV, which seeks with keys).
 */
@Composable
internal fun Scrubber(
    live: PlayerLive,
    onScrubStart: () -> Unit,
    onScrubEnd: (positionMs: Long) -> Unit,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
) {
    val progress = live.progress.collectAsStateWithLifecycle()
    val drag = remember { mutableFloatStateOf(NO_DRAG) }
    val reads = remember(progress, drag) { ScrubReads({ progress.value }, { drag.floatValue }) }
    val touch = if (interactive) ScrubTouch({ drag.floatValue = it }, onScrubStart, onScrubEnd) else null
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TimeText(reads, remaining = false)
        ScrubTrack(reads, touch, Modifier.weight(1f))
        TimeText(reads, remaining = true)
    }
}

/** "43:22" before the bar and "−2:50" after it; while the bar is dragged they show where the finger would land. */
@Composable
private fun TimeText(reads: ScrubReads, remaining: Boolean) {
    val now = reads.progress()
    val drag = reads.drag()
    val shown = if (drag >= 0f) scrubPositionMs(drag, now.durationMs) else now.positionMs
    val text = if (remaining) now.durationMs?.let { "−" + timeLabel(it - shown) } ?: "" else timeLabel(shown)
    BasicText(
        text,
        Modifier.width(TimeWidth).testTag(if (remaining) "player:remaining" else "player:elapsed"),
        style = VelvetTheme.typography.dataSmall,
    )
}

@Composable
private fun ScrubTrack(reads: ScrubReads, touch: ScrubTouch?, modifier: Modifier = Modifier) {
    val tint = VelvetTheme.tint.tint
    val gestures = if (touch != null) Modifier.scrubGestures(reads, touch) else Modifier
    Canvas(modifier.height(TouchHeight).then(gestures).testTag("player:scrub")) {
        val now = reads.progress()
        val dragging = reads.drag()
        val duration = now.durationMs?.takeIf { it > 0 }
        val played = if (dragging >= 0f) dragging else duration?.let { now.positionMs / it.toFloat() } ?: 0f
        val buffered = duration?.let { now.bufferedPositionMs / it.toFloat() } ?: 0f
        val trackHeight = TrackHeight.toPx()
        val top = (size.height - trackHeight) / 2f
        val corner = CornerRadius(trackHeight / 2f)
        fun bar(fraction: Float, color: Color) =
            drawRoundRect(color, Offset(0f, top), Size(size.width * fraction.coerceIn(0f, 1f), trackHeight), corner)
        bar(1f, Track)
        bar(buffered, Buffered)
        bar(played, tint)
        val radius = (if (dragging >= 0f) ThumbRadiusDragged else ThumbRadius).toPx()
        drawCircle(VelvetColors.fg, radius, Offset(size.width * played.coerceIn(0f, 1f), size.height / 2f))
    }
}

/** Tapping the bar seeks there; dragging it scrubs, and the seek happens when the finger lifts. */
private fun Modifier.scrubGestures(reads: ScrubReads, touch: ScrubTouch): Modifier =
    pointerInput(Unit) {
            detectTapGestures { at ->
                touch.onEnd(scrubPositionMs(fractionAt(at.x, size.width.toFloat()), reads.progress().durationMs))
            }
        }
        .pointerInput(Unit) {
            detectHorizontalDragGestures(
                onDragStart = { at ->
                    touch.onStart()
                    touch.onDrag(fractionAt(at.x, size.width.toFloat()))
                },
                onDragEnd = {
                    touch.onEnd(scrubPositionMs(reads.drag(), reads.progress().durationMs))
                    touch.onDrag(NO_DRAG)
                },
                onDragCancel = {
                    touch.onEnd(reads.progress().positionMs)
                    touch.onDrag(NO_DRAG)
                },
            ) { change, _ ->
                touch.onDrag(fractionAt(change.position.x, size.width.toFloat()))
            }
        }
