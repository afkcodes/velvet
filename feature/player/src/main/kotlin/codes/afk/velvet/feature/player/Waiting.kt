package codes.afk.velvet.feature.player

import androidx.compose.runtime.Immutable

/** What the film waits for before it can play on, as the controls say it (TV and phone, docs/specs/player.md). */
@Immutable
internal sealed interface Waiting {
    /** The release is being resolved or opened: there is nothing to measure yet ("Getting ready"). */
    data object Release : Waiting

    /**
     * The buffer fills, before the first frame, at a seek, or after it ran dry: [percent] of what playback waits for.
     */
    data class Buffer(val percent: Int) : Waiting
}

/**
 * What the film waits for, or null while it waits for nothing: it plays, is paused, has ended or failed, or it is ready
 * and waits on the viewer's answer to the resume prompt, which says so itself.
 */
internal val PlayerUiState.waiting: Waiting?
    get() =
        when (val playback = playback) {
            PlaybackUi.Preparing -> Waiting.Release.takeIf { resume == null }
            is PlaybackUi.Starting -> Waiting.Buffer(playback.percent)
            is PlaybackUi.Buffering -> Waiting.Buffer(playback.percent)
            else -> null
        }

private const val PERCENT = 100f

/**
 * How much of the wait is done (0 to 1), or null while nothing can be measured yet: the release is being resolved, or
 * no byte of the buffer has come.
 */
internal val Waiting.done: Float?
    get() = (this as? Waiting.Buffer)?.percent?.takeIf { it > 0 }?.let { it / PERCENT }
