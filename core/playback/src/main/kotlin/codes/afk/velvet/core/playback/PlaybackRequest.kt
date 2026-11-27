package codes.afk.velvet.core.playback

import codes.afk.velvet.core.model.ClearKeyInfo
import codes.afk.velvet.core.model.PickedSubtitles
import codes.afk.velvet.core.model.StreamHints
import codes.afk.velvet.core.model.StreamSource
import codes.afk.velvet.core.model.Subtitle

/**
 * What to play. The link and the headers can carry debrid tokens, so [toString] prints neither.
 *
 * @property requestHeaders sent with every request to the stream's host (the add-on's `proxyHeaders`).
 * @property startPositionMs where to begin, such as the saved resume position.
 * @property subtitles external subtitle files to offer next to the ones inside the file.
 * @property preferredAudioLanguages language codes in order of preference, such as `eng` or `en`.
 * @property preferredSubtitleLanguages language codes in order of preference.
 * @property title shown by the system's "Now playing" and media controls.
 * @property release names the release apart from its link, so what the storage buffer holds of it outlives the link;
 *   null when nothing names it, and the link (without its query) stands in.
 * @property pickedSubtitles what the viewer last picked by hand in this title (a language, or off), which the subtitles
 *   start with ahead of the preferred languages' rules; null when they never picked.
 */
public data class PlaybackRequest(
    val url: String,
    val title: String,
    val requestHeaders: Map<String, String> = emptyMap(),
    val startPositionMs: Long = 0,
    val subtitles: List<Subtitle> = emptyList(),
    val preferredAudioLanguages: List<String> = emptyList(),
    val preferredSubtitleLanguages: List<String> = emptyList(),
    val clearKey: ClearKeyInfo? = null,
    val release: ReleaseIdentity? = null,
    val pickedSubtitles: PickedSubtitles? = null,
) {
    override fun toString(): String =
        "PlaybackRequest(title=$title, headers=${requestHeaders.keys}, startPositionMs=$startPositionMs, " +
            "subtitles=${subtitles.size}, audio=$preferredAudioLanguages, text=$preferredSubtitleLanguages, " +
            "clearKey=${clearKey != null}, release=${release != null}, picked=$pickedSubtitles)"

    public companion object {
        /**
         * A request for an add-on's [source], with the request headers and subtitles it declared in [hints]; [release]
         * names it for the storage buffer.
         */
        public fun of(
            source: StreamSource.Url,
            hints: StreamHints,
            title: String,
            subtitles: List<Subtitle> = emptyList(),
            startPositionMs: Long = 0,
            preferredAudioLanguages: List<String> = emptyList(),
            preferredSubtitleLanguages: List<String> = emptyList(),
            release: ReleaseIdentity? = null,
            pickedSubtitles: PickedSubtitles? = null,
        ): PlaybackRequest =
            PlaybackRequest(
                url = source.url,
                title = title,
                requestHeaders = hints.requestHeaders,
                startPositionMs = startPositionMs,
                subtitles = subtitles,
                preferredAudioLanguages = preferredAudioLanguages,
                preferredSubtitleLanguages = preferredSubtitleLanguages,
                clearKey = hints.clearKey,
                release = release,
                pickedSubtitles = pickedSubtitles,
            )
    }
}
