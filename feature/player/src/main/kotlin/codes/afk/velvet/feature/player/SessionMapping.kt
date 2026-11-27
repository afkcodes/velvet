package codes.afk.velvet.feature.player

import codes.afk.velvet.core.addons.Release
import codes.afk.velvet.core.data.ChosenStream
import codes.afk.velvet.core.data.VideoInfo
import codes.afk.velvet.core.data.mergeSubtitles
import codes.afk.velvet.core.model.StreamSource
import codes.afk.velvet.core.model.Subtitle
import codes.afk.velvet.core.model.TitleChoices
import codes.afk.velvet.core.model.key
import codes.afk.velvet.core.playback.PlaybackRequest
import codes.afk.velvet.core.playback.ReleaseIdentity

/**
 * What the player is asked to open: the release's link and headers, its own subtitles and the add-ons' [found], what
 * names the release apart from its link, and what the viewer [picked] by hand in the title: its audio language ahead of
 * Settings' (which still decide when the release lacks it), and its subtitles.
 */
internal fun playbackRequestOf(
    choice: ChosenStream,
    source: StreamSource.Url,
    found: Map<String, List<Subtitle>>?,
    startMs: Long,
    picked: TitleChoices? = null,
): PlaybackRequest =
    PlaybackRequest.of(
        source = source,
        hints = choice.stream.hints,
        title = choice.title,
        subtitles = mergeSubtitles(choice.subtitles, found.orEmpty(), choice.preferredSubtitleLanguages),
        startPositionMs = startMs,
        preferredAudioLanguages = listOfNotNull(picked?.audioLanguage) + choice.preferredAudioLanguages,
        preferredSubtitleLanguages = choice.preferredSubtitleLanguages,
        release = choice.release?.let(::identityOf),
        pickedSubtitles = picked?.subtitles,
    )

/**
 * What names [release] for the storage buffer, the same for every link to it: its add-on's key and its file's name and
 * size, as the add-on's hints say them, else as its name and description do.
 */
internal fun identityOf(release: Release): ReleaseIdentity =
    ReleaseIdentity(
        addon = release.addon.key.value,
        fileName = release.stream.hints.filename ?: release.name,
        sizeBytes = release.stream.hints.videoSize ?: release.sizeBytes,
    )

internal fun startOf(at: StartAt): Long = (at as? StartAt.Position)?.ms ?: 0

/** The top row's words for [info]: an episode by its title, over its series and number; a film by its name alone. */
internal fun headlineOf(info: VideoInfo): Headline {
    val episode = info.episode ?: return Headline(info.name, null)
    val code = episodeCode(episode).ifEmpty { null }
    val title = episode.title?.takeIf { it.isNotBlank() }
    return if (title == null) Headline(info.name, code)
    else Headline(title, listOfNotNull(info.name, code).joinToString(" · "))
}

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

/**
 * The state for a video that has just been started in a release that is [about]: nothing played yet, nothing offered,
 * nothing failed, no next episode known yet.
 */
internal fun Local.freshFor(starting: StartingUi, about: ReleaseAboutUi?): Local =
    copy(
        noStream = false,
        hasPlayed = false,
        starting = starting,
        about = about,
        next = null,
        headline = null,
        resume = null,
        failure = null,
        linkStage = LinkStage.Fresh,
        silentAccepted = false,
        upNext = null,
        stillWatching = null,
        episodes = null,
        episode = null,
        gesture = null,
        skip = null,
        stepDown = null,
        steppedDown = null,
        panel = PlayerPanel.None,
    )
