package codes.afk.velvet.feature.player

import codes.afk.velvet.core.playback.PlayerController
import codes.afk.velvet.core.playback.PlayerState

/** A track as the viewer would know it again in another file of the same film: by its label, else its language. */
internal data class TrackKey(val label: String, val languageCode: String?)

/**
 * What the viewer was hearing and reading when the media had to be opened again: the audio track, and the subtitle
 * track ([subtitle] null: none was showing, and [hadSubtitles] says there were some to show).
 */
internal data class TrackPick(val audio: TrackKey?, val subtitle: TrackKey?, val hadSubtitles: Boolean)

/** The tracks playing in [state]; null while it knows of none, so there is nothing to put back. */
internal fun trackPickOf(state: PlayerState): TrackPick? {
    if (state.audioTracks.isEmpty() && state.subtitleTracks.isEmpty()) return null
    return TrackPick(
        audio = state.audioTracks.firstOrNull { it.isSelected }?.let { TrackKey(it.label, it.languageCode) },
        subtitle = state.subtitleTracks.firstOrNull { it.isSelected }?.let { TrackKey(it.label, it.languageCode) },
        hadSubtitles = state.subtitleTracks.isNotEmpty(),
    )
}

/** Selects, among the tracks of the reopened media [now], the ones this pick stands for; a track that plays is left. */
internal fun TrackPick.restoreOn(controller: PlayerController, now: PlayerState) {
    val audioTrack = audio?.let { key -> now.audioTracks.matching(key, { it.label }, { it.languageCode }) }
    if (audioTrack != null && !audioTrack.isSelected) controller.selectAudioTrack(audioTrack.id)
    if (subtitle != null) {
        val track = now.subtitleTracks.matching(subtitle, { it.label }, { it.languageCode })
        if (track != null && !track.isSelected) controller.selectSubtitleTrack(track.id)
    } else if (hadSubtitles && now.subtitleTracks.any { it.isSelected }) {
        controller.selectSubtitleTrack(null)
    }
}

/** The track called [key]'s label, else the first in its language. */
private fun <T> List<T>.matching(key: TrackKey, labelOf: (T) -> String, languageOf: (T) -> String?): T? =
    firstOrNull { labelOf(it) == key.label } ?: key.languageCode?.let { code -> firstOrNull { languageOf(it) == code } }
