package codes.afk.velvet.feature.player.preview

import codes.afk.velvet.feature.player.FailureKind
import codes.afk.velvet.feature.player.PlaceholderNoteUi
import codes.afk.velvet.feature.player.PlaybackUi

/** The player after a release opened a placeholder clip: the note once the next one plays, and the card with none. */
internal object PlaceholderSamples {
    private val film = PlaceholderNoteUi(episode = false)

    val phoneNote = PhoneSamples.playing.copy(controlsVisible = false, placeholderNote = film)
    val phoneEpisodeNote = phoneNote.copy(placeholderNote = PlaceholderNoteUi(episode = true))
    val phoneNoneLeft =
        PhoneSamples.playing.copy(
            playback = PlaybackUi.Failed(FailureKind.OnlyPlaceholders),
            durationMs = null,
            starting = null,
        )

    val tvNote = PlayerSamples.withSubtitles.copy(placeholderNote = film)
    val tvNoneLeft = PlayerSamples.playing.copy(playback = PlaybackUi.Failed(FailureKind.OnlyPlaceholders))
}
