package codes.afk.velvet.feature.player

import codes.afk.velvet.core.data.PlayerChoicesRepository
import codes.afk.velvet.core.model.PickedSubtitles
import codes.afk.velvet.core.playback.PlayerController
import codes.afk.velvet.core.playback.SubtitleTrackOption
import codes.afk.velvet.core.playback.TrackId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Remembers what the viewer picks by hand in the track pickers, for the title playing ([titleId]): the audio's
 * language, and the subtitles' language or off. Only the pickers call it, so what the defaults choose is never
 * remembered. Every video of the title then starts with it ([PlayerSession]), and Play ranks the title's releases by
 * its audio language (`ViewingLoader`). A later pick replaces it.
 */
internal class PickMemory(
    private val controller: PlayerController,
    private val choices: PlayerChoicesRepository,
    private val titleId: () -> String?,
    private val scope: CoroutineScope,
) {
    /** The viewer picked the audio track [id]: its language is remembered, or forgotten when it names none. */
    fun audio(id: TrackId) {
        val title = titleId() ?: return
        val track = controller.state.value.audioTracks.firstOrNull { it.id == id } ?: return
        scope.launch { choices.setAudioLanguage(title, track.languageCode) }
    }

    /** The viewer picked the subtitle track [id], or Off when it is null. */
    fun subtitles(id: TrackId?) {
        val title = titleId() ?: return
        val picked =
            if (id == null) {
                PickedSubtitles.Off
            } else {
                val track = controller.state.value.subtitleTracks.firstOrNull { it.id == id } ?: return
                pickedOf(track)
            }
        scope.launch { choices.setSubtitles(title, picked) }
    }
}

/**
 * What picking [track] says to remember: its language; off for a forced track, as forced subtitles are shown anyway
 * when they translate the language heard, which is what picking one asks for; nothing for a track that names no
 * language.
 */
internal fun pickedOf(track: SubtitleTrackOption): PickedSubtitles? =
    when {
        track.isForced -> PickedSubtitles.Off
        else -> track.languageCode?.let(PickedSubtitles::InLanguage)
    }
