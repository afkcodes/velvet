package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import codes.afk.velvet.core.model.PlaybackRequest
import codes.afk.velvet.core.model.Subtitle

/** Turns a [PlaybackRequest] into what the engine plays. */
@OptIn(UnstableApi::class)
internal object MediaItems {
    private val subtitleMimeTypesByExtension =
        mapOf(
            "srt" to MimeTypes.APPLICATION_SUBRIP,
            "vtt" to MimeTypes.TEXT_VTT,
            "ass" to MimeTypes.TEXT_SSA,
            "ssa" to MimeTypes.TEXT_SSA,
            "ttml" to MimeTypes.APPLICATION_TTML,
            "dfxp" to MimeTypes.APPLICATION_TTML,
        )

    /**
     * Only the title is published to media controllers: the link carries credentials, so it is deliberately not set as
     * request metadata or media id, which the system's "Now playing" would pass on. A file's media carries the key the
     * storage buffer keeps it under ([StorageKeys]), which every request for it then carries.
     */
    fun of(request: PlaybackRequest): MediaItem =
        MediaItem.Builder()
            .setUri(request.url)
            .setMediaMetadata(MediaMetadata.Builder().setTitle(request.title).build())
            .setSubtitleConfigurations(request.subtitles.map(::subtitleConfiguration))
            .apply {
                if (request.clearKey != null) {
                    setDrmConfiguration(MediaItem.DrmConfiguration.Builder(C.CLEARKEY_UUID).build())
                }
                StorageKeys.of(request)?.let(::setCustomCacheKey)
            }
            .build()

    /**
     * The format of an external subtitle file. Add-ons serve SubRip far more than anything else, often without a file
     * extension, so SubRip is the default.
     */
    fun subtitleMimeType(url: String): String {
        val extension = url.toUri().path.orEmpty().substringAfterLast('.', "").lowercase()
        return subtitleMimeTypesByExtension[extension] ?: MimeTypes.APPLICATION_SUBRIP
    }

    private fun subtitleConfiguration(subtitle: Subtitle): MediaItem.SubtitleConfiguration =
        MediaItem.SubtitleConfiguration.Builder(subtitle.url.toUri())
            .setId(subtitle.id)
            .setMimeType(subtitleMimeType(subtitle.url))
            .setLanguage(LanguageCodes.normalize(subtitle.language))
            .build()
}
