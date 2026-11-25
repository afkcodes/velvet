package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioSink
import java.util.Locale

/**
 * The tracks of the media as the stats tell them: how many of each kind, and where the audio and subtitles shown are.
 */
internal data class TrackFacts(
    val counts: TrackCounts,
    val audio: TrackPlace?,
    val subtitle: Format?,
    val subtitlePlace: TrackPlace?,
) {
    companion object {
        /** Counts every track of the media, playable here or not, in the order the file has them. */
        @OptIn(UnstableApi::class)
        fun of(tracks: Tracks): TrackFacts? {
            if (tracks.isEmpty) return null
            val video = Kind()
            val audio = Kind()
            val text = Kind()
            tracks.groups.forEach { group ->
                val kind =
                    when (group.type) {
                        C.TRACK_TYPE_VIDEO -> video
                        C.TRACK_TYPE_AUDIO -> audio
                        C.TRACK_TYPE_TEXT -> text
                        else -> return@forEach
                    }
                for (index in 0 until group.length) kind.add(group.getTrackFormat(index), group.isTrackSelected(index))
            }
            return TrackFacts(TrackCounts(video.count, audio.count, text.count), audio.place, text.selected, text.place)
        }
    }

    /** One kind of track as the file lists them: how many, and the one selected, with its number from 1. */
    private class Kind {
        var count = 0
            private set

        var selected: Format? = null
            private set

        private var number = 0

        val place: TrackPlace?
            get() = selected?.let { TrackPlace(number, count) }

        fun add(format: Format, isSelected: Boolean) {
            count++
            if (!isSelected) return
            selected = format
            number = count
        }
    }
}

/** Reads the tracks, the source and the audio output for the stats. Pure, so it is tested without a player. */
@OptIn(UnstableApi::class)
internal object TrackMapping {
    private val containers =
        mapOf(
            MimeTypes.VIDEO_MATROSKA to "Matroska",
            MimeTypes.AUDIO_MATROSKA to "Matroska",
            MimeTypes.APPLICATION_MATROSKA to "Matroska",
            MimeTypes.VIDEO_WEBM to "WebM",
            MimeTypes.AUDIO_WEBM to "WebM",
            MimeTypes.APPLICATION_WEBM to "WebM",
            MimeTypes.VIDEO_MP4 to "MP4",
            MimeTypes.AUDIO_MP4 to "MP4",
            MimeTypes.APPLICATION_MP4 to "MP4",
            MimeTypes.VIDEO_MP2T to "MPEG-TS",
            MimeTypes.VIDEO_PS to "MPEG-PS",
            MimeTypes.VIDEO_AVI to "AVI",
            MimeTypes.VIDEO_FLV to "FLV",
            MimeTypes.VIDEO_OGG to "Ogg",
            MimeTypes.AUDIO_OGG to "Ogg",
            MimeTypes.APPLICATION_M3U8 to "HLS",
        )

    private val pcmBits =
        mapOf(
            C.ENCODING_PCM_8BIT to PCM_8,
            C.ENCODING_PCM_16BIT to PCM_16,
            C.ENCODING_PCM_16BIT_BIG_ENDIAN to PCM_16,
            C.ENCODING_PCM_24BIT to PCM_24,
            C.ENCODING_PCM_24BIT_BIG_ENDIAN to PCM_24,
            C.ENCODING_PCM_32BIT to PCM_32,
            C.ENCODING_PCM_32BIT_BIG_ENDIAN to PCM_32,
            C.ENCODING_PCM_FLOAT to PCM_32,
        )

    /** The container's name, such as "Matroska" for `video/x-matroska`; null for one it doesn't know. */
    fun containerName(containerMimeType: String?): String? = containers[containerMimeType]

    /**
     * The host of [url] and nothing else: no scheme, credentials, port, path, query or fragment, which hold debrid
     * tokens and keys. Null when the link has none.
     */
    fun hostOf(url: String): String? {
        val authority = url.substringAfter("://", missingDelimiterValue = "").takeWhile { it !in "/?#" }
        val hostAndPort = authority.substringAfterLast('@')
        val host =
            if (hostAndPort.startsWith('[')) hostAndPort.substringBefore(']') + "]"
            else hostAndPort.substringBefore(':')
        return host.lowercase(Locale.ROOT).ifEmpty { null }
    }

    /** An audio track's own facts: its language and title, its codec as the box names it, Atmos and PCM's depth. */
    fun audioTrack(format: Format, place: TrackPlace?, locale: Locale): AudioTrackDetails =
        AudioTrackDetails(
            language = LanguageCodes.displayName(format.language, locale),
            title = format.label?.takeIf { it.isNotBlank() },
            codecName = TrackLabeler.audioCodecName(format.sampleMimeType),
            atmos = TrackLabeler.isAtmos(format),
            bitDepth = pcmBits[format.pcmEncoding],
            place = place,
        )

    fun audioOutput(config: AudioSink.AudioTrackConfig): AudioOutputDetails =
        AudioOutputDetails(
            sampleRateHz = config.sampleRate,
            channels = Integer.bitCount(config.channelConfig),
            offload = config.offload,
            tunneling = config.tunneling,
        )

    /** The subtitle track shown: its label as the picker words it, its title, and whether an add-on gave it. */
    fun subtitle(format: Format, place: TrackPlace, externalIds: Set<String>, locale: Locale): SubtitleDiagnostics =
        SubtitleDiagnostics(
            label = TrackLabeler.subtitleLabel(format, locale),
            title = format.label?.takeIf { it.isNotBlank() },
            external = format.id != null && format.id in externalIds,
            place = place,
        )

    private const val PCM_8 = 8
    private const val PCM_16 = 16
    private const val PCM_24 = 24
    private const val PCM_32 = 32
}
