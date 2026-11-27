package codes.afk.velvet.feature.player.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.playback.PlaybackProgress
import codes.afk.velvet.feature.player.ChapterUi
import codes.afk.velvet.feature.player.PlayerLive
import codes.afk.velvet.feature.player.timeLabel
import kotlinx.collections.immutable.ImmutableList

private val Track = Color.White.copy(alpha = 0.28f)
private val Buffered = Color.White.copy(alpha = 0.5f)
private val TouchHeight = 48.dp
private val TrackHeight = 4.dp
private val ThumbRadius = 7.dp
private val TimeWidth = 56.dp

/**
 * The TV's elapsed time, scrub bar and time left (the remote seeks with its keys; the phone has its own,
 * `PhoneScrubber`), the bar's line cut where each of the video's [chapters] starts. The position arrives a few times a
 * second and is read only where it is drawn (the bar's draw lambda, the two small time texts), so the screen around it
 * never recomposes with it.
 */
@Composable
internal fun Scrubber(live: PlayerLive, chapters: ImmutableList<ChapterUi>, modifier: Modifier = Modifier) {
    val progress = live.progress.collectAsStateWithLifecycle()
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TimeText({ progress.value }, remaining = false)
        ScrubTrack({ progress.value }, chapters, Modifier.weight(1f))
        TimeText({ progress.value }, remaining = true)
    }
}

/** "43:22" before the bar and "−2:50" after it. */
@Composable
private fun TimeText(progress: () -> PlaybackProgress, remaining: Boolean) {
    val now = progress()
    val text =
        if (remaining) now.durationMs?.let { "−" + timeLabel(it - now.positionMs) } ?: "" else timeLabel(now.positionMs)
    BasicText(
        text,
        Modifier.width(TimeWidth).testTag(if (remaining) "player:remaining" else "player:elapsed"),
        style = VelvetTheme.typography.meta,
    )
}

@Composable
private fun ScrubTrack(
    progress: () -> PlaybackProgress,
    chapters: ImmutableList<ChapterUi>,
    modifier: Modifier = Modifier,
) {
    val tint = VelvetColors.fg
    Canvas(modifier.height(TouchHeight).testTag("player:scrub")) {
        val now = progress()
        val duration = now.durationMs?.takeIf { it > 0 }
        val played = duration?.let { now.positionMs / it.toFloat() } ?: 0f
        val buffered = duration?.let { now.bufferedPositionMs / it.toFloat() } ?: 0f
        val trackHeight = TrackHeight.toPx()
        val top = (size.height - trackHeight) / 2f
        val corner = CornerRadius(trackHeight / 2f)
        fun bar(fraction: Float, color: Color) =
            drawRoundRect(color, Offset(0f, top), Size(size.width * fraction.coerceIn(0f, 1f), trackHeight), corner)
        withChapterGaps(chapters, duration, top, trackHeight) {
            bar(1f, Track)
            bar(buffered, Buffered)
            bar(played, tint)
        }
        drawCircle(VelvetColors.fg, ThumbRadius.toPx(), Offset(size.width * played.coerceIn(0f, 1f), size.height / 2f))
    }
}
