package codes.afk.velvet.feature.player

import codes.afk.velvet.core.model.WatchProgress
import codes.afk.velvet.core.playback.PlaybackError
import codes.afk.velvet.core.playback.PlaybackStatus
import codes.afk.velvet.core.playback.PlayerState

private const val SECONDS_PER_MINUTE = 60
private const val SECONDS_PER_HOUR = 3_600
private const val MS_PER_SECOND = 1_000L
private const val WATCHED_PERCENT = 90
private const val PERCENT = 100
private const val MIN_RESUME_MS = 10_000L

internal fun PlaybackStatus.toUi(): PlaybackUi =
    when (this) {
        PlaybackStatus.Idle,
        PlaybackStatus.Ready -> PlaybackUi.Preparing
        is PlaybackStatus.Buffering -> PlaybackUi.Buffering(progressPercent)
        PlaybackStatus.Playing -> PlaybackUi.Playing
        PlaybackStatus.Paused -> PlaybackUi.Paused
        PlaybackStatus.Ended -> PlaybackUi.Ended
        is PlaybackStatus.Error -> PlaybackUi.Failed(error.toKind())
    }

internal fun PlaybackError.toKind(): FailureKind =
    when (this) {
        PlaybackError.Network -> FailureKind.Network
        is PlaybackError.SourceUnavailable -> FailureKind.SourceUnavailable
        PlaybackError.CorruptMedia -> FailureKind.CorruptMedia
        PlaybackError.UnsupportedFormat -> FailureKind.UnsupportedFormat
        PlaybackError.DecoderFailure -> FailureKind.DecoderFailure
        PlaybackError.Unknown -> FailureKind.Unknown
    }

/** The track pickers and what their chips say, from the tracks the engine reports. */
internal data class TrackPickers(
    val audio: List<TrackRowUi>,
    val subtitles: List<TrackRowUi>,
    val audioLabel: String?,
    val subtitleLabel: String,
)

/** Audio as labelled; subtitles with "Off" first, selected when no subtitle track is. */
internal fun trackPickers(state: PlayerState): TrackPickers {
    val audio = state.audioTracks.map { TrackRowUi(it.id, it.label, it.isSelected) }
    val subtitles = state.subtitleTracks.map { TrackRowUi(it.id, it.label, it.isSelected) }
    val noneSelected = subtitles.none { it.selected }
    return TrackPickers(
        audio = audio,
        subtitles = listOf(TrackRowUi(null, PlayerUiState.SUBTITLES_OFF, noneSelected)) + subtitles,
        audioLabel = audio.firstOrNull { it.selected }?.label,
        subtitleLabel = subtitles.firstOrNull { it.selected }?.label ?: PlayerUiState.SUBTITLES_OFF,
    )
}

/** "43:22", or "1:03:22" from an hour up. */
internal fun timeLabel(ms: Long): String {
    val total = (ms.coerceAtLeast(0) / MS_PER_SECOND).toInt()
    val hours = total / SECONDS_PER_HOUR
    val minutes = total % SECONDS_PER_HOUR / SECONDS_PER_MINUTE
    val seconds = total % SECONDS_PER_MINUTE
    val tail = "${minutes.toString().padStart(if (hours > 0) 2 else 1, '0')}:${seconds.toString().padStart(2, '0')}"
    return if (hours > 0) "$hours:$tail" else tail
}

/** Where to start a video the viewer has begun: null when there is nothing worth resuming (see [MIN_RESUME_MS]). */
internal fun resumePositionMs(saved: WatchProgress?): Long? {
    val positionMs = saved?.position?.inWholeMilliseconds ?: return null
    val durationMs = saved.duration.inWholeMilliseconds
    val finished = durationMs > 0 && isWatched(positionMs, durationMs)
    return positionMs.takeIf { it >= MIN_RESUME_MS && !finished }
}

/** True from ninety percent of the way: the point at which a video counts as watched. */
internal fun isWatched(positionMs: Long, durationMs: Long?): Boolean =
    durationMs != null && durationMs > 0 && positionMs * PERCENT >= durationMs * WATCHED_PERCENT
