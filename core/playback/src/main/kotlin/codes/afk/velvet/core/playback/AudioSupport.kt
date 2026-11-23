package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi

private const val UNKNOWN_FORMAT = "Unknown"

/**
 * The media's audio formats, by name ("DTS:X"), when none of its audio tracks can play here: no decoder on the device
 * or in Velvet takes them and the output can't pass them through, so the picture would play without sound. Empty when a
 * track can play, and for media without audio.
 *
 * A track the decoder handles beyond its stated limits still counts as playable, as Media3's track selector plays it.
 */
@OptIn(UnstableApi::class)
internal fun Tracks.unplayableAudio(): List<String> {
    val audio = groups.filter { it.type == C.TRACK_TYPE_AUDIO }
    if (audio.isEmpty() || audio.any { it.isSupported(/* allowExceedsCapabilities= */ true) }) return emptyList()
    return audio
        .flatMap { group -> (0 until group.length).map(group::getTrackFormat) }
        .map { TrackLabeler.audioCodecName(it.sampleMimeType) ?: UNKNOWN_FORMAT }
        .distinct()
}
