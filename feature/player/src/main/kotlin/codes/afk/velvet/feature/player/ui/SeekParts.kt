package codes.afk.velvet.feature.player.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import codes.afk.velvet.core.playback.PlaybackProgress
import codes.afk.velvet.feature.player.ChapterUi
import codes.afk.velvet.feature.player.PlayerLive
import codes.afk.velvet.feature.player.scrubPositionMs
import codes.afk.velvet.feature.player.timeLabel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** The minus before the time left ("−26:48"). */
internal const val LEFT_SIGN = "−"

private const val NOT_HELD = -1L

/**
 * What the seek bar and its times need of the position that changes a few times a second, read only where they are
 * drawn: the share played and buffered, and the two times; where the bar is held (a finger on the phone, [dragTo]; the
 * remote on TV, [holdAt]) in place of where the film is. Its [length] and the [cuts] of its chapters change only when
 * the video's length does, and the times' shapes ([elapsedShape], [leftShape]) only when a time gains or loses a figure
 * ("9:59" to "10:00"), so what reads them composes again only then.
 */
@Stable
internal class SeekReads(private val progress: State<PlaybackProgress>, chapters: ImmutableList<ChapterUi>) {
    private val held = mutableLongStateOf(NOT_HELD)

    /** Where the film is, as the player reports it. */
    val now: PlaybackProgress
        get() = progress.value

    /** Where a finger or the remote holds the bar, or null while neither does. */
    val heldMs: Long?
        get() = held.longValue.takeIf { it >= 0L }

    /** A finger holds the bar at [fraction] (0 to 1) of the film, or has let go (null). */
    fun dragTo(fraction: Float?) {
        holdAt(fraction?.let { scrubPositionMs(it, now.durationMs) })
    }

    /** The bar is held at [positionMs], or let go (null). */
    fun holdAt(positionMs: Long?) {
        held.longValue = positionMs ?: NOT_HELD
    }

    /** The video's length, once known. Composition reads it: it changes once. */
    val length: Long? by derivedStateOf { now.durationMs?.takeIf { it > 0 } }

    /**
     * The time played as its figures' shape ("00:00"): DM Mono gives every figure one width, so its pill is laid out as
     * wide as the time is, as the mock's, and the bar beside it moves only when a figure comes or goes.
     */
    val elapsedShape: String by derivedStateOf { shapeOf(elapsed()) }

    /** The time left as its figures' shape ("−00:00"). */
    val leftShape: String by derivedStateOf { shapeOf(left()) }

    /** Where each chapter starts, as shares of the length (none while it is unknown). */
    val cuts: ImmutableList<Float> by derivedStateOf {
        val duration = length ?: return@derivedStateOf persistentListOf()
        chapters.map { it.startMs.toFloat() / duration }.toImmutableList()
    }

    /** The position shown: where the bar is held, else where the film is. */
    fun shownMs(): Long = heldMs ?: now.positionMs

    fun played(): Float = length?.let { shownMs().toFloat() / it } ?: 0f

    fun buffered(): Float = length?.let { now.bufferedPositionMs.toFloat() / it } ?: 0f

    fun elapsed(): String = timeLabel(shownMs())

    /** "−26:48", or nothing while the length is unknown. */
    fun left(): String = length?.let { LEFT_SIGN + timeLabel(it - shownMs()) }.orEmpty()
}

/** [time] with every figure a nought: what it is as wide as, in DM Mono. */
private fun shapeOf(time: String): String = String(CharArray(time.length) { if (time[it].isDigit()) '0' else time[it] })

/** The seek bar's reads of [live]'s position, for a video with [chapters]. */
@Composable
internal fun rememberSeekReads(live: PlayerLive, chapters: ImmutableList<ChapterUi>): SeekReads {
    val progress = live.progress.collectAsStateWithLifecycle()
    return remember(progress, chapters) { SeekReads(progress, chapters) }
}
