package codes.afk.velvet.feature.player.ui.phone

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import codes.afk.velvet.core.designsystem.frost.blurRadiusFor
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.playback.PlaybackProgress
import codes.afk.velvet.feature.player.ChapterUi
import codes.afk.velvet.feature.player.PlayerLive
import codes.afk.velvet.feature.player.R
import codes.afk.velvet.feature.player.STAT_SEPARATOR
import codes.afk.velvet.feature.player.fractionAt
import codes.afk.velvet.feature.player.scrubPositionMs
import codes.afk.velvet.feature.player.timeLabel
import codes.afk.velvet.feature.player.ui.chapterTitleAt
import codes.afk.velvet.feature.player.ui.withChapterGaps
import kotlin.math.roundToLong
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
private const val MS_PER_SECOND = 1_000L

/** What a screen reader hears of the playing film moves this much at a time, the jumps' step (#88). */
internal const val HEARD_STEP_MS = 10_000L

/** The times laid out lately: the two of the last few ticks, and the chapter's while scrubbing. */
private const val TIMES_CACHE = 8

/** As tall as a line of the times gets: their height, whatever they say. */
private const val TALLEST = "0:00"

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
 * times are drawn, not composed, and the bar's draw. A tap on the bar seeks there; a drag scrubs, the times following
 * the finger (with the name of the chapter under it, when the file names its chapters), and seeks when it lifts.
 *
 * To a screen reader the bar is a seek control that says where the film is and how long it runs ([heardPositionMs]),
 * with the chapter there when the file names it, and seeks when it is set or stepped (10 seconds a step). The times are
 * not said apart from it. What it says changes when the viewer moves the playhead, when the film stops or starts
 * ([playing]), and while it plays every 10 seconds, not with each of the position's ticks: a change of anything a
 * screen reader can read has Compose compare the whole screen's semantics, about 9 ms on the POCO (#88).
 */
@Composable
internal fun PhoneScrubber(
    live: PlayerLive,
    chapters: ImmutableList<ChapterUi>,
    playing: Boolean,
    onScrubStart: () -> Unit,
    onScrubEnd: (positionMs: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val progress = live.progress.collectAsStateWithLifecycle()
    val drag = remember { mutableFloatStateOf(NO_DRAG) }
    val reads = remember(progress, drag) { ScrubReads(progress, drag) }
    val exact = rememberUpdatedState(!playing)
    val heard by remember(reads) { derivedStateOf { reads.heard(exact.value) } }
    val name = stringResource(R.string.player_position)
    val said = heardWords(heard, chapters)
    // The times and the bar each draw in a layer of their own: the position, a few times a second, draws them again and
    // nothing around them.
    Column(modifier) {
        Times(reads, chapters, Modifier.graphicsLayer())
        Spacer(Modifier.height(TimesGap))
        Spacer(
            Modifier.fillMaxWidth()
                .height(BarHeight)
                .scrubbing(reads, { drag.floatValue = it }, onScrubStart, onScrubEnd)
                .seekSemantics(name, said, heard, onScrubEnd)
                .graphicsLayer()
                .drawBar(reads, chapters)
                .testTag("player:scrub")
        )
    }
}

/** What a screen reader hears of the bar: where the film is ([heardPositionMs]) and how long it runs. */
@Immutable private data class Heard(val positionMs: Long, val durationMs: Long?)

private fun ScrubReads.heard(exact: Boolean): Heard {
    val now = now
    val dragging = dragged != null
    return Heard(heardPositionMs(shownMs(), exact = exact || dragging), now.durationMs?.takeIf { it > 0 })
}

/**
 * The position a screen reader hears, from the one shown ([positionMs]): to the second when it is [exact] (the film
 * stands still, or a finger moves the playhead), else to the [HEARD_STEP_MS] under it, so that while the film plays it
 * changes every 10 seconds and not with each of the position's ticks. Pure.
 */
internal fun heardPositionMs(positionMs: Long, exact: Boolean): Long {
    val step = if (exact) MS_PER_SECOND else HEARD_STEP_MS
    return positionMs.coerceAtLeast(0L) / step * step
}

/** What the bar says of where the film is: "18:10 of 49:16", and the chapter there when the file names it. */
@Composable
private fun heardWords(heard: Heard, chapters: ImmutableList<ChapterUi>): String {
    val position = timeLabel(heard.positionMs)
    val state =
        heard.durationMs?.let { stringResource(R.string.player_position_of, position, timeLabel(it)) } ?: position
    return chapterTitleAt(chapters, heard.positionMs)?.let { state + STAT_SEPARATOR + it } ?: state
}

/** The bar as a seek control: its [name], where the film is ([said], from [heard]), and the way to move it ([seek]). */
private fun Modifier.seekSemantics(name: String, said: String, heard: Heard, seek: (Long) -> Unit): Modifier =
    semantics {
        contentDescription = name
        stateDescription = said
        val duration = heard.durationMs ?: return@semantics
        val seconds = duration / MS_PER_SECOND.toFloat()
        // A step of the bar for a screen reader is the jumps' 10 seconds.
        val steps = (duration / HEARD_STEP_MS).toInt() - 1
        progressBarRangeInfo =
            ProgressBarRangeInfo(heard.positionMs / MS_PER_SECOND.toFloat(), 0f..seconds, steps.coerceAtLeast(0))
        setProgress { target ->
            seek((target.coerceIn(0f, seconds) * MS_PER_SECOND).roundToLong())
            true
        }
    }

/**
 * The two times, drawn: the one played (with the chapter under the finger while it scrubs) and the one left, at either
 * end, the first cut short where they would meet. Drawn and not composed, they change with the position and nothing
 * else does: no recomposition, and nothing a screen reader reads (the bar says the position).
 */
@Composable
private fun Times(reads: ScrubReads, chapters: ImmutableList<ChapterUi>, modifier: Modifier = Modifier) {
    val typography = VelvetTheme.typography.player
    val measurer = rememberTextMeasurer(cacheSize = TIMES_CACHE)
    val tall = remember(measurer, typography) { measurer.measure(TALLEST, typography.elapsed).size.height }
    Spacer(
        modifier.fillMaxWidth().height(with(LocalDensity.current) { tall.toDp() }).drawWithCache {
            val gap = TimesGap.roundToPx()
            onDrawBehind {
                val shown = reads.shownMs()
                val left = reads.now.durationMs?.let { "−" + timeLabel(it - shown) }.orEmpty()
                // While a finger holds the bar, the time it would land on says which chapter that is.
                val chapter = reads.dragged?.let { chapterTitleAt(chapters, shown) }
                val played = chapter?.let { timeLabel(shown) + STAT_SEPARATOR + it } ?: timeLabel(shown)
                val end = measurer.measure(left, typography.remaining, maxLines = 1)
                val room = (size.width.toInt() - end.size.width - gap).coerceAtLeast(0)
                val start =
                    measurer.measure(
                        played,
                        typography.elapsed,
                        overflow = TextOverflow.Ellipsis,
                        maxLines = 1,
                        constraints = Constraints(maxWidth = room),
                    )
                val rtl = layoutDirection == LayoutDirection.Rtl
                drawText(start, topLeft = Offset(if (rtl) size.width - start.size.width else 0f, 0f))
                drawText(end, topLeft = Offset(if (rtl) 0f else size.width - end.size.width, 0f))
            }
        }
    )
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
