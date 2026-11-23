package codes.afk.velvet.feature.player

import codes.afk.velvet.core.data.ChosenStream
import codes.afk.velvet.core.data.VideoInfo
import codes.afk.velvet.core.data.mergeSubtitles
import codes.afk.velvet.core.model.StreamSource
import codes.afk.velvet.core.model.Subtitle
import codes.afk.velvet.core.playback.PlaybackRequest

/** What the player is asked to open: the release's link and headers, its own subtitles and the add-ons' [found]. */
internal fun playbackRequestOf(
    choice: ChosenStream,
    source: StreamSource.Url,
    found: Map<String, List<Subtitle>>?,
    startMs: Long,
): PlaybackRequest =
    PlaybackRequest.of(
        source = source,
        hints = choice.stream.hints,
        title = choice.title,
        subtitles = mergeSubtitles(choice.subtitles, found.orEmpty(), choice.preferredSubtitleLanguages),
        startPositionMs = startMs,
        preferredAudioLanguages = choice.preferredAudioLanguages,
        preferredSubtitleLanguages = choice.preferredSubtitleLanguages,
    )

internal fun startOf(at: StartAt): Long = (at as? StartAt.Position)?.ms ?: 0

/** The resume prompt's words for [info] (or the request's [fallbackTitle]) at [positionMs]. */
internal fun resumePromptOf(info: VideoInfo?, fallbackTitle: String, positionMs: Long): ResumePrompt {
    val episode = info?.episode
    val series = info?.name ?: fallbackTitle
    return ResumePrompt(
        kicker = episode?.let { listOfNotNull(series, episodeCode(it)).joinToString(" · ") },
        heading = episode?.title?.takeIf { it.isNotBlank() } ?: series,
        stopped = stoppedLabel(positionMs),
        position = timeLabel(positionMs),
    )
}

/** The state for a video that has just been started: nothing played yet, nothing offered, nothing failed. */
internal fun Local.freshFor(starting: StartingUi): Local =
    copy(
        noStream = false,
        hasPlayed = false,
        starting = starting,
        resume = null,
        failure = null,
        upNext = null,
        stillWatching = null,
        episodes = null,
        episode = null,
        gesture = null,
        skipIntro = null,
        panel = PlayerPanel.None,
    )
