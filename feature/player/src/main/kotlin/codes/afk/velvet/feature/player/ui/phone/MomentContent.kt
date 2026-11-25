package codes.afk.velvet.feature.player.ui.phone

import androidx.compose.runtime.Immutable
import codes.afk.velvet.feature.player.FailureKind
import codes.afk.velvet.feature.player.FailureUi
import codes.afk.velvet.feature.player.PlaybackUi
import codes.afk.velvet.feature.player.PlayerUiState
import codes.afk.velvet.feature.player.ResumePrompt
import codes.afk.velvet.feature.player.SoundNoticeUi
import codes.afk.velvet.feature.player.StartingUi
import codes.afk.velvet.feature.player.StillWatchingUi

/** What a moment shows, kept whole so that it fades out as it was even after the state has moved on. */
@Immutable
internal sealed interface MomentContent {
    data class Starting(val starting: StartingUi, val title: String, val percent: Int) : MomentContent

    data class Resume(val prompt: ResumePrompt) : MomentContent

    data class Failed(val kind: FailureKind, val failure: FailureUi?) : MomentContent

    data class Still(val still: StillWatchingUi) : MomentContent

    data class NoSound(val notice: SoundNoticeUi) : MomentContent
}

internal fun momentContentOf(state: PlayerUiState, moment: Moment?): MomentContent? =
    when (moment) {
        Moment.Starting ->
            state.starting?.let {
                MomentContent.Starting(it, state.title, (state.playback as? PlaybackUi.Starting)?.percent ?: 0)
            }
        Moment.Resume -> state.resume?.let(MomentContent::Resume)
        Moment.Failed -> (state.playback as? PlaybackUi.Failed)?.let { MomentContent.Failed(it.kind, state.failure) }
        Moment.StillWatching -> state.stillWatching?.let(MomentContent::Still)
        Moment.NoSound -> state.soundNotice?.let(MomentContent::NoSound)
        null -> null
    }
