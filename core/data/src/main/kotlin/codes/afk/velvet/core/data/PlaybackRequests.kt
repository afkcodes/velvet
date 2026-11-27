package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.Release
import codes.afk.velvet.core.model.PlaybackRequest
import codes.afk.velvet.core.model.ReleaseIdentity
import codes.afk.velvet.core.model.StartLead
import codes.afk.velvet.core.model.StreamSource
import codes.afk.velvet.core.model.Subtitle
import codes.afk.velvet.core.model.TitleChoices
import codes.afk.velvet.core.model.key

/**
 * What the player is asked to open for [choice] from [startMs]: the release's link and headers, its own subtitles and
 * the add-ons' [found], what names the release apart from its link, and what the viewer [picked] by hand in the title:
 * its audio language ahead of Settings' (which still decide when the release lacks it), and its subtitles. The one way
 * a request is made: the player and the warm-up that gets a start ready ahead of it build it here, so they file the
 * release under the same key in the storage buffer (the key reads neither the languages nor the subtitles). Null when
 * the release has no link to open.
 */
public fun playbackRequestOf(
    choice: ChosenStream,
    found: Map<String, List<Subtitle>>?,
    startMs: Long,
    lead: StartLead? = null,
    picked: TitleChoices? = null,
): PlaybackRequest? {
    val source = choice.stream.source as? StreamSource.Url ?: return null
    return PlaybackRequest.of(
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
        .copy(lead = lead)
}

/**
 * What names [release] for the storage buffer, the same for every link to it: its add-on's key and its file's name and
 * size, as the add-on's hints say them, else as its name and description do.
 */
public fun identityOf(release: Release): ReleaseIdentity =
    ReleaseIdentity(
        addon = release.addon.key.value,
        fileName = release.stream.hints.filename ?: release.name,
        sizeBytes = release.stream.hints.videoSize ?: release.sizeBytes,
    )

/** What add-ons match subtitles to [choice]'s file by: its hash, size and name. */
internal fun subtitleExtrasOf(choice: ChosenStream): Map<String, String> =
    with(choice.stream.hints) {
        listOfNotNull(
                videoHash?.let { "videoHash" to it },
                videoSize?.let { "videoSize" to it.toString() },
                filename?.let { "filename" to it },
            )
            .toMap()
    }
