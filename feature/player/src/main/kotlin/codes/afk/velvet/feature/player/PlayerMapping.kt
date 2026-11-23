package codes.afk.velvet.feature.player

import codes.afk.velvet.core.data.EpisodeInfo
import codes.afk.velvet.core.model.WatchProgress
import codes.afk.velvet.core.playback.PlaybackStatus
import codes.afk.velvet.core.playback.PlayerState

private const val SECONDS_PER_MINUTE = 60
private const val MINUTES_PER_HOUR = 60
private const val SECONDS_PER_HOUR = 3_600
private const val MS_PER_SECOND = 1_000L
private const val WATCHED_PERCENT = 90
private const val PERCENT = 100
private const val MIN_RESUME_MS = 10_000L

/**
 * The engine's status as the screen shows it. Buffering is "starting" until the film has played ([hasPlayed]): then the
 * screen shows what is coming, not a stall.
 */
internal fun PlaybackStatus.toUi(hasPlayed: Boolean = true): PlaybackUi =
    when (this) {
        PlaybackStatus.Idle,
        PlaybackStatus.Ready -> PlaybackUi.Preparing
        is PlaybackStatus.Buffering ->
            if (hasPlayed) PlaybackUi.Buffering(progressPercent) else PlaybackUi.Starting(progressPercent)
        PlaybackStatus.Playing -> PlaybackUi.Playing
        PlaybackStatus.Paused -> PlaybackUi.Paused
        PlaybackStatus.Ended -> PlaybackUi.Ended
        is PlaybackStatus.Error -> PlaybackUi.Failed(error.toKind())
    }

/**
 * The track pickers and what their chips say, from the tracks the engine reports: the whole label (the TV's chips) and
 * a word (the phone's options bar: "Atmos" for the sound, "English" for the subtitles).
 */
internal data class TrackPickers(
    val audio: List<TrackRowUi>,
    val subtitles: List<TrackRowUi>,
    val audioLabel: String?,
    val subtitleLabel: String,
    val audioWord: String?,
    val subtitleWord: String,
)

/** Audio as labelled; subtitles with "Off" first, selected when no subtitle track is. */
internal fun trackPickers(state: PlayerState): TrackPickers {
    val audio = state.audioTracks.map { TrackRowUi(it.id, it.label, it.isSelected, it.name, it.badge) }
    val subtitles = state.subtitleTracks.map { TrackRowUi(it.id, it.label, it.isSelected, it.name, it.badge) }
    val noneSelected = subtitles.none { it.selected }
    val playingAudio = audio.firstOrNull { it.selected }
    val showing = subtitles.firstOrNull { it.selected }
    return TrackPickers(
        audio = audio,
        subtitles = listOf(TrackRowUi(null, PlayerUiState.SUBTITLES_OFF, noneSelected)) + subtitles,
        audioLabel = playingAudio?.label,
        subtitleLabel = showing?.label ?: PlayerUiState.SUBTITLES_OFF,
        audioWord = playingAudio?.let { it.tag ?: it.name },
        subtitleWord = showing?.name ?: PlayerUiState.SUBTITLES_OFF,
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

/** "S2, E3 · Who Is Alive?", or as much of that as is known: how the start screen names an episode. */
internal fun episodeWhat(episode: EpisodeInfo): String? =
    listOfNotNull(
            listOfNotNull(episode.season?.let { "S$it" }, episode.number?.let { "E$it" }).joinToString(", ").ifEmpty {
                null
            },
            episode.title?.takeIf { it.isNotBlank() },
        )
        .joinToString(" · ")
        .ifEmpty { null }

/** "S2, E3" for an episode; empty when neither is known. */
internal fun episodeCode(episode: EpisodeInfo): String =
    listOfNotNull(episode.season?.let { "S$it" }, episode.number?.let { "E$it" }).joinToString(", ")

/** "You stopped 18 minutes in.": the resume prompt's line. Whole minutes, and hours from the sixtieth. */
internal fun stoppedLabel(positionMs: Long): String {
    val minutes = (positionMs / (SECONDS_PER_MINUTE * MS_PER_SECOND)).toInt()
    val where =
        when {
            minutes < 1 -> "less than a minute"
            minutes == 1 -> "1 minute"
            minutes < MINUTES_PER_HOUR -> "$minutes minutes"
            else -> "${minutes / MINUTES_PER_HOUR} h ${minutes % MINUTES_PER_HOUR} min"
        }
    return "You stopped $where in."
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
