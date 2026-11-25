package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import java.util.Locale

/**
 * Turns a track's [Format] into what the viewer sees. Label rules: language name, then the codec with its channel
 * layout, then flags ("Atmos", "Commentary" on audio; "Forced", "SDH" or "CC" and the file format on subtitles), joined
 * with " · ". A track without a language is named by its title in the file, then "Unknown". For a short list the name
 * stands alone with one badge: on audio "Commentary", else "Atmos", else the layout ("Stereo", "5.1"); on subtitles
 * "Forced", else "SDH" or "CC".
 */
@OptIn(UnstableApi::class)
internal object TrackLabeler {
    private const val SEPARATOR = " · "
    private const val UNKNOWN = "Unknown"

    private val atmosTitle = Regex("atmos", RegexOption.IGNORE_CASE)
    private val commentaryTitle = Regex("commentary", RegexOption.IGNORE_CASE)
    private val forcedTitle = Regex("\\bforced\\b", RegexOption.IGNORE_CASE)
    private val sdhTitle = Regex("\\b(sdh|cc|hearing[ -]impaired|closed[ -]captions?)\\b", RegexOption.IGNORE_CASE)
    private val audioCodecNames =
        mapOf(
            MimeTypes.AUDIO_AC3 to "Dolby Digital",
            MimeTypes.AUDIO_E_AC3 to "Dolby Digital Plus",
            MimeTypes.AUDIO_E_AC3_JOC to "Dolby Digital Plus",
            MimeTypes.AUDIO_AC4 to "Dolby AC-4",
            MimeTypes.AUDIO_TRUEHD to "Dolby TrueHD",
            MimeTypes.AUDIO_DTS to "DTS",
            MimeTypes.AUDIO_DTS_HD to "DTS-HD",
            MimeTypes.AUDIO_DTS_EXPRESS to "DTS Express",
            MimeTypes.AUDIO_DTS_UHD_P2 to "DTS:X",
            MimeTypes.AUDIO_AAC to "AAC",
            MimeTypes.AUDIO_MPEG to "MP3",
            MimeTypes.AUDIO_MPEG_L2 to "MP2",
            MimeTypes.AUDIO_OPUS to "Opus",
            MimeTypes.AUDIO_VORBIS to "Vorbis",
            MimeTypes.AUDIO_FLAC to "FLAC",
            MimeTypes.AUDIO_ALAC to "ALAC",
            MimeTypes.AUDIO_RAW to "PCM",
        )

    private val subtitleFormatNames =
        mapOf(
            MimeTypes.APPLICATION_SUBRIP to "SRT",
            MimeTypes.TEXT_VTT to "WebVTT",
            MimeTypes.APPLICATION_MP4VTT to "WebVTT",
            MimeTypes.APPLICATION_TTML to "TTML",
            MimeTypes.TEXT_SSA to "ASS",
            MimeTypes.APPLICATION_PGS to "PGS",
            MimeTypes.APPLICATION_VOBSUB to "VobSub",
            MimeTypes.APPLICATION_DVBSUBS to "DVB",
            MimeTypes.APPLICATION_CEA608 to "CEA-608",
            MimeTypes.APPLICATION_CEA708 to "CEA-708",
        )

    private const val FIVE_POINT_ONE = 6
    private const val SEVEN_POINT_ONE = 8
    private val channelLayouts = mapOf(1 to "1.0", 2 to "2.0", FIVE_POINT_ONE to "5.1", SEVEN_POINT_ONE to "7.1")

    /** How a short list says the layouts that have a word. */
    private val channelBadges = mapOf(1 to "Mono", 2 to "Stereo")
    private const val ATMOS = "Atmos"
    private const val COMMENTARY = "Commentary"

    // Atmos rides on these two codecs; only E-AC-3 JOC says so in the stream itself.
    private val codecsWithAtmosTitle = setOf(MimeTypes.AUDIO_E_AC3, MimeTypes.AUDIO_TRUEHD)

    private const val SDH_ROLES = C.ROLE_FLAG_DESCRIBES_MUSIC_AND_SOUND or C.ROLE_FLAG_CAPTION

    fun audio(format: Format, id: TrackId, isSelected: Boolean, locale: Locale): AudioTrackOption {
        val title = format.label.orEmpty()
        val atmos = isAtmos(format)
        val commentary = format.roleFlags and C.ROLE_FLAG_COMMENTARY != 0 || commentaryTitle.containsMatchIn(title)
        val name = name(format, locale)
        val label =
            listOfNotNull(name, codecAndChannels(format), ATMOS.takeIf { atmos }, COMMENTARY.takeIf { commentary })
                .joinToString(SEPARATOR)
        val badge =
            when {
                commentary -> COMMENTARY
                atmos -> ATMOS
                else -> channelBadges[format.channelCount] ?: channelLayout(format.channelCount)
            }
        val language = LanguageCodes.normalize(format.language)
        return AudioTrackOption(id, label, language, commentary, atmos, isSelected, name, badge)
    }

    fun subtitle(format: Format, id: TrackId, isSelected: Boolean, locale: Locale): SubtitleTrackOption {
        val facts = SubtitleFacts.of(format)
        val name = name(format, locale)
        val badge = if (facts.forced) "Forced" else facts.captions
        val language = LanguageCodes.normalize(format.language)
        return SubtitleTrackOption(id, label(name, facts), language, facts.forced, facts.sdh, isSelected, name, badge)
    }

    /** What a subtitle track is, as the picker says it: "English · Forced · PGS". */
    fun subtitleLabel(format: Format, locale: Locale): String = label(name(format, locale), SubtitleFacts.of(format))

    private fun label(name: String, facts: SubtitleFacts): String =
        listOfNotNull(name, "Forced".takeIf { facts.forced }, facts.captions, facts.formatName).joinToString(SEPARATOR)

    /** A subtitle track's flags, from the stream and from its title: forced, for the deaf (SDH, or CC), its format. */
    private class SubtitleFacts(val forced: Boolean, val sdh: Boolean, val captions: String?, val formatName: String?) {
        companion object {
            fun of(format: Format): SubtitleFacts {
                val title = format.label.orEmpty()
                val mimeType = originalMimeType(format)
                val closedCaptions =
                    mimeType == MimeTypes.APPLICATION_CEA608 || mimeType == MimeTypes.APPLICATION_CEA708
                val forced =
                    format.selectionFlags and C.SELECTION_FLAG_FORCED != 0 || forcedTitle.containsMatchIn(title)
                val sdh = closedCaptions || format.roleFlags and SDH_ROLES != 0 || sdhTitle.containsMatchIn(title)
                val captions = (if (closedCaptions) "CC" else "SDH").takeIf { sdh }
                return SubtitleFacts(forced, sdh, captions, mimeType?.let { subtitleFormatNames[it] })
            }
        }
    }

    /** Commentary goes after every other track; each group keeps the order the file has. */
    fun commentaryLast(options: List<AudioTrackOption>): List<AudioTrackOption> =
        options.filterNot { it.isCommentary } + options.filter { it.isCommentary }

    private fun name(format: Format, locale: Locale): String =
        LanguageCodes.displayName(format.language, locale) ?: format.label?.takeIf { it.isNotBlank() } ?: UNKNOWN

    /**
     * Whether an audio track carries Dolby Atmos. Containers rarely mark it on the stream itself, so E-AC-3 and TrueHD
     * rely on the title the muxer wrote.
     */
    fun isAtmos(format: Format): Boolean =
        format.sampleMimeType == MimeTypes.AUDIO_E_AC3_JOC ||
            (format.sampleMimeType in codecsWithAtmosTitle && atmosTitle.containsMatchIn(format.label.orEmpty()))

    private fun codecAndChannels(format: Format): String? =
        listOfNotNull(audioCodecName(format.sampleMimeType), channelLayout(format.channelCount))
            .joinToString(" ")
            .takeIf { it.isNotEmpty() }

    private fun channelLayout(channels: Int): String? =
        channelLayouts[channels] ?: "$channels ch".takeIf { channels > 0 }

    // Subtitles parsed during extraction keep their real format in `codecs` and report Media3's own cue type.
    fun originalMimeType(format: Format): String? =
        if (format.sampleMimeType == MimeTypes.APPLICATION_MEDIA3_CUES) format.codecs else format.sampleMimeType

    fun audioCodecName(mimeType: String?): String? = mimeType?.let {
        audioCodecNames[it] ?: it.substringAfter('/').uppercase()
    }
}
