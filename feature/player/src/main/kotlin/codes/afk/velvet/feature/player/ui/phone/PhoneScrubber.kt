package codes.afk.velvet.feature.player.ui.phone

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.hanji.SeekBar
import codes.afk.velvet.core.designsystem.hanji.TimePill
import codes.afk.velvet.core.designsystem.hanji.overFill
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.player.ChapterUi
import codes.afk.velvet.feature.player.PlayerLive
import codes.afk.velvet.feature.player.R
import codes.afk.velvet.feature.player.STAT_SEPARATOR
import codes.afk.velvet.feature.player.fractionAt
import codes.afk.velvet.feature.player.scrubPositionMs
import codes.afk.velvet.feature.player.timeLabel
import codes.afk.velvet.feature.player.ui.SeekReads
import codes.afk.velvet.feature.player.ui.chapterTitleAt
import codes.afk.velvet.feature.player.ui.rememberSeekReads
import kotlin.math.roundToLong
import kotlinx.collections.immutable.ImmutableList

// `.pp-seek`: the times and the bar 14 apart; the bar takes a finger 40 tall, drawn in its middle.
private val SideGap = 14.dp
private val SideScrub = 40.dp

// `.pu-times`, held upright: the times over the bar, which takes a finger 24 tall, its line 10 under them.
private val UprightScrub = 24.dp

// `.vv-chip` with the chapter a finger would land in: 8 over the seek row, 12 to each side of its words, 4 above them.
private val ChipAbove = 8.dp
private val ChipSide = 12.dp
private val ChipPad = 4.dp

private const val MS_PER_SECOND = 1_000L

/** What a screen reader hears of the playing film moves this much at a time, the jumps' step (#88). */
internal const val HEARD_STEP_MS = 10_000L

/**
 * The phone's seek bar and its times, each time in its own dark pill (`.vv-time`): sideways the time played, the bar
 * and the time left in one row (`.pp-seek`); [upright], the two times over the bar (`.pu-times`). The bar is cut where
 * each of the video's [chapters] starts. The position arrives a few times a second and is read only where it is drawn:
 * the bar and the times draw again in layers of their own, and nothing composes with it. A tap on the bar seeks there;
 * a drag scrubs, the times following the finger, with the name of the chapter it would land in over the bar when the
 * file names its chapters, and seeks when it lifts.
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
    upright: Boolean,
    modifier: Modifier = Modifier,
) {
    val reads = rememberSeekReads(live, chapters)
    val exact = rememberUpdatedState(!playing)
    val heard by remember(reads) { derivedStateOf { reads.heard(exact.value) } }
    val name = stringResource(R.string.player_position)
    val said = heardWords(heard, chapters)
    val bar = Modifier.scrubbing(reads, onScrubStart, onScrubEnd).seekSemantics(name, said, heard, onScrubEnd)
    Box(modifier) {
        if (upright) {
            Column(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TimePill(reads::elapsed, reads.elapsedShape, Modifier.graphicsLayer())
                    TimePill(reads::left, reads.leftShape, Modifier.graphicsLayer(), end = true)
                }
                Bar(reads, bar.fillMaxWidth().height(UprightScrub))
            }
        } else {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SideGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TimePill(reads::elapsed, reads.elapsedShape, Modifier.graphicsLayer())
                Bar(reads, bar.weight(1f).height(SideScrub))
                TimePill(reads::left, reads.leftShape, Modifier.graphicsLayer(), end = true)
            }
        }
        ScrubbedChapter(reads, chapters, Modifier.above(ChipAbove))
    }
}

/** The bar in the middle of the room a finger takes it in ([modifier]), drawn in a layer of its own. */
@Composable
private fun Bar(reads: SeekReads, modifier: Modifier = Modifier) {
    Box(modifier.testTag("player:scrub"), contentAlignment = Alignment.Center) {
        SeekBar(reads::played, reads::buffered, Modifier.fillMaxWidth().graphicsLayer(), chapters = reads.cuts)
    }
}

/**
 * While a finger holds the bar of a file that names its chapters, the name of the one it would land in, in a chip over
 * the bar's start. It composes when that chapter changes, not as the finger moves, and says nothing apart from the bar.
 */
@Composable
private fun ScrubbedChapter(reads: SeekReads, chapters: ImmutableList<ChapterUi>, modifier: Modifier = Modifier) {
    val chapter by
        remember(reads, chapters) {
            derivedStateOf { reads.dragged?.let { chapterTitleAt(chapters, reads.shownMs()) } }
        }
    val name = chapter ?: return
    val ink = VelvetTheme.colors.onScrim
    BasicText(
        name,
        modifier
            .clearAndSetSemantics {}
            .overFill()
            .padding(horizontal = ChipSide, vertical = ChipPad)
            .testTag("player:scrub-chapter"),
        style = VelvetTheme.type.chapter,
        color = { ink },
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Stands this [gap] over the top of the box it is in, taking no room there: the seek row stays where it is. */
private fun Modifier.above(gap: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
    layout(0, 0) { placeable.placeRelative(0, -placeable.height - gap.roundToPx()) }
}

/** What a screen reader hears of the bar: where the film is ([heardPositionMs]) and how long it runs. */
@Immutable private data class Heard(val positionMs: Long, val durationMs: Long?)

private fun SeekReads.heard(exact: Boolean): Heard {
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

/** Tapping the bar seeks there; dragging it scrubs (the reads follow the finger), and the seek happens on lifting. */
private fun Modifier.scrubbing(reads: SeekReads, onStart: () -> Unit, onEnd: (Long) -> Unit): Modifier =
    pointerInput(reads) {
            detectTapGestures { at ->
                onEnd(scrubPositionMs(fractionAt(at.x, size.width.toFloat()), reads.now.durationMs))
            }
        }
        .pointerInput(reads) {
            detectHorizontalDragGestures(
                onDragStart = { at ->
                    onStart()
                    reads.dragTo(fractionAt(at.x, size.width.toFloat()))
                },
                onDragEnd = {
                    onEnd(reads.shownMs())
                    reads.dragTo(null)
                },
                onDragCancel = {
                    onEnd(reads.now.positionMs)
                    reads.dragTo(null)
                },
            ) { change, _ ->
                reads.dragTo(fractionAt(change.position.x, size.width.toFloat()))
            }
        }
