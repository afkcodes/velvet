package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import java.util.Locale

/**
 * Names one track of the current media for selection: the index of its group among all track groups and its index
 * inside the group. Only valid for the media it was read from.
 */
public data class TrackId(val groupIndex: Int, val trackIndex: Int)

/**
 * An audio track a viewer can choose, with a label that says what it is: "English · Dolby Digital Plus 5.1 · Atmos". A
 * short list names it by its [name] ("English") and one [badge] ("Atmos", "5.1", "Stereo", "Commentary").
 */
public data class AudioTrackOption(
    val id: TrackId,
    val label: String,
    /** ISO 639-2 language code (such as `eng`), or null when the file doesn't say. */
    val languageCode: String?,
    val isCommentary: Boolean,
    val isAtmos: Boolean,
    val isSelected: Boolean,
    /** The language, else the track's title: the label's first part. */
    val name: String = label,
    /** What sets it apart in a word, or null when nothing does. */
    val badge: String? = null,
)

/**
 * A subtitle track a viewer can choose, with a label such as "English · Forced · PGS". A short list names it by its
 * [name] ("English") and one [badge] ("Forced", "SDH", "CC").
 */
public data class SubtitleTrackOption(
    val id: TrackId,
    val label: String,
    /** ISO 639-2 language code (such as `eng`), or null when the file doesn't say. */
    val languageCode: String?,
    val isForced: Boolean,
    /** Subtitles for the deaf and hard of hearing (SDH) or closed captions. */
    val isSdh: Boolean,
    val isSelected: Boolean,
    /** The language, else the track's title: the label's first part. */
    val name: String = label,
    /** What sets it apart in a word, or null when nothing does. */
    val badge: String? = null,
)

internal data class TrackOptions(val audio: List<AudioTrackOption>, val subtitles: List<SubtitleTrackOption>) {
    companion object {
        val Empty = TrackOptions(emptyList(), emptyList())
    }
}

/**
 * The tracks a viewer can choose from. Tracks the device can't play are left out: choosing one would do nothing. Audio
 * puts commentary last.
 */
@OptIn(UnstableApi::class)
internal fun Tracks.toOptions(locale: Locale): TrackOptions {
    val audio = mutableListOf<AudioTrackOption>()
    val subtitles = mutableListOf<SubtitleTrackOption>()
    groups.forEachIndexed { groupIndex, group ->
        if (group.type != C.TRACK_TYPE_AUDIO && group.type != C.TRACK_TYPE_TEXT) return@forEachIndexed
        for (trackIndex in 0 until group.length) {
            if (!group.isTrackSupported(trackIndex)) continue
            val id = TrackId(groupIndex, trackIndex)
            val format = group.getTrackFormat(trackIndex)
            val selected = group.isTrackSelected(trackIndex)
            if (group.type == C.TRACK_TYPE_AUDIO) {
                audio += TrackLabeler.audio(format, id, selected, locale)
            } else {
                subtitles += TrackLabeler.subtitle(format, id, selected, locale)
            }
        }
    }
    return TrackOptions(TrackLabeler.commentaryLast(audio), subtitles)
}
