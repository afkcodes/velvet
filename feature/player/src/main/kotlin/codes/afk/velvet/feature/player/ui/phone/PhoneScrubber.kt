package codes.afk.velvet.feature.player.ui.phone

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import codes.afk.velvet.core.designsystem.frost.blurRadiusFor
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.playback.PlaybackProgress
import codes.afk.velvet.feature.player.ChapterUi
import codes.afk.velvet.feature.player.PlayerLive
import codes.afk.velvet.feature.player.STAT_SEPARATOR
import codes.afk.velvet.feature.player.fractionAt
import codes.afk.velvet.feature.player.scrubPositionMs
import codes.afk.velvet.feature.player.timeLabel
import codes.afk.velvet.feature.player.ui.chapterTitleAt
import codes.afk.velvet.feature.player.ui.withChapterGaps
import kotlinx.collections.immutable.ImmutableList

// `.scrub`: 16 tall, the track 4 tall 6 from its top, radius 2; the thumb a 16 dp disc with `0 2px 8px` black at 45 %.
private val TimesGap = 8.dp
private val BarHeight = 16.dp
private val TrackTop = 6.dp
private val TrackHeight = 4.dp
private val ThumbRadius = 8.dp
private val ThumbShadowDrop = 2.dp

/** CSS's 8 px blur is a deviation of 4. */
private val ThumbShadowSigma = 4.dp
private const val THUMB_SHADOW = .45f
private const val NO_DRAG = -1f
private val Track = VelvetColors.fg.copy(alpha = .26f)
private val Buffered = VelvetColors.fg.copy(alpha = .42f)

/** What the bar reads while it draws: the position as the player reports it, and where a finger has dragged it. */
@Stable
private class ScrubReads(private val progress: State<PlaybackProgress>, private val drag: State<Float>) {
    val now: PlaybackProgress
        get() = progress.value

    /** The fraction a finger holds the bar at, or null while none does. */
    val dragged: Float?
        get() = drag.value.takeIf { it >= 0f }

    /** The position shown: where the finger would land, else where the film is. */
    fun shownMs(): Long = dragged?.let { scrubPositionMs(it, now.durationMs) } ?: now.positionMs
}

/**
 * The time played and the time left over the scrub bar (`.times`, `.scrub`), the bar's line cut where each of the
 * video's [chapters] starts. The position arrives a few times a second and is read only where it is drawn: the two
 * small texts and the bar's draw. A tap on the bar seeks there; a drag scrubs, the times following the finger (with the
 * name of the chapter under it, when the file names its chapters), and seeks when it lifts.
 */
@Composable
internal fun PhoneScrubber(
    live: PlayerLive,
    chapters: ImmutableList<ChapterUi>,
    onScrubStart: () -> Unit,
    onScrubEnd: (positionMs: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val progress = live.progress.collectAsStateWithLifecycle()
    val drag = remember { mutableFloatStateOf(NO_DRAG) }
    val reads = remember(progress, drag) { ScrubReads(progress, drag) }
    // The times and the bar each draw in a layer of their own: the position, a few times a second, draws them again and
    // nothing around them (the controls, one picture of their own under a sheet).
    Column(modifier) {
        Times(reads, chapters, Modifier.graphicsLayer())
        Spacer(Modifier.height(TimesGap))
        Spacer(
            Modifier.fillMaxWidth()
                .height(BarHeight)
                .scrubbing(reads, { drag.floatValue = it }, onScrubStart, onScrubEnd)
                .graphicsLayer()
                .drawBar(reads, chapters)
                .testTag("player:scrub")
        )
    }
}

@Composable
private fun Times(reads: ScrubReads, chapters: ImmutableList<ChapterUi>, modifier: Modifier = Modifier) {
    val typography = VelvetTheme.typography.player
    val shown = reads.shownMs()
    val left = reads.now.durationMs?.let { "−" + timeLabel(it - shown) }.orEmpty()
    // While a finger holds the bar, the time it would land on says which chapter that is.
    val chapter = reads.dragged?.let { chapterTitleAt(chapters, shown) }
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(TimesGap)) {
        BasicText(
            chapter?.let { timeLabel(shown) + STAT_SEPARATOR + it } ?: timeLabel(shown),
            Modifier.weight(1f).testTag("player:elapsed"),
            style = typography.elapsed,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        BasicText(left, Modifier.testTag("player:remaining"), style = typography.remaining)
    }
}

private fun Modifier.drawBar(reads: ScrubReads, chapters: ImmutableList<ChapterUi>): Modifier = drawWithCache {
    val shadow =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.Black.copy(alpha = THUMB_SHADOW).toArgb()
            maskFilter = BlurMaskFilter(blurRadiusFor(ThumbShadowSigma.toPx()), BlurMaskFilter.Blur.NORMAL)
        }
    val top = TrackTop.toPx()
    val height = TrackHeight.toPx()
    val corner = CornerRadius(height / 2f)
    onDrawBehind {
        val now = reads.now
        val duration = now.durationMs?.takeIf { it > 0 }
        val played = reads.dragged ?: duration?.let { now.positionMs / it.toFloat() } ?: 0f
        val buffered = duration?.let { now.bufferedPositionMs / it.toFloat() } ?: 0f
        fun bar(fraction: Float, color: Color) =
            drawRoundRect(color, Offset(0f, top), Size(size.width * fraction.coerceIn(0f, 1f), height), corner)
        withChapterGaps(chapters, duration, top, height) {
            bar(1f, Track)
            bar(buffered, Buffered)
            bar(played, VelvetColors.fg)
        }
        drawThumb(size.width * played.coerceIn(0f, 1f), shadow)
    }
}

private fun DrawScope.drawThumb(x: Float, shadow: Paint) {
    val radius = ThumbRadius.toPx()
    val y = size.height / 2f
    drawIntoCanvas { it.nativeCanvas.drawCircle(x, y + ThumbShadowDrop.toPx(), radius, shadow) }
    drawCircle(VelvetColors.fg, radius, Offset(x, y))
}

/** Tapping the bar seeks there; dragging it scrubs ([onDrag] with the fraction), and the seek happens on lifting. */
private fun Modifier.scrubbing(
    reads: ScrubReads,
    onDrag: (Float) -> Unit,
    onStart: () -> Unit,
    onEnd: (Long) -> Unit,
): Modifier =
    pointerInput(Unit) {
            detectTapGestures { at ->
                onEnd(scrubPositionMs(fractionAt(at.x, size.width.toFloat()), reads.now.durationMs))
            }
        }
        .pointerInput(Unit) {
            detectHorizontalDragGestures(
                onDragStart = { at ->
                    onStart()
                    onDrag(fractionAt(at.x, size.width.toFloat()))
                },
                onDragEnd = {
                    onEnd(reads.shownMs())
                    onDrag(NO_DRAG)
                },
                onDragCancel = {
                    onEnd(reads.now.positionMs)
                    onDrag(NO_DRAG)
                },
            ) { change, _ ->
                onDrag(fractionAt(change.position.x, size.width.toFloat()))
            }
        }
