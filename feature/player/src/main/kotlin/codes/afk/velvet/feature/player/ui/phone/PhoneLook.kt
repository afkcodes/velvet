package codes.afk.velvet.feature.player.ui.phone

import androidx.compose.runtime.Immutable
import codes.afk.velvet.core.model.PictureFit
import codes.afk.velvet.feature.player.PlaybackUi
import codes.afk.velvet.feature.player.PlayerPanel
import codes.afk.velvet.feature.player.PlayerUiState
import codes.afk.velvet.feature.player.Waiting
import codes.afk.velvet.feature.player.waiting

/** A moment that takes the middle of the screen and keeps the controls away (the mock's `hidectl`). */
internal enum class Moment {
    /** What is starting, over the title's art. */
    Starting,

    /** The film waits on its frame, dimmed, with the two ways in. */
    Resume,

    /** The release failed: why, and the next best one. */
    Failed,

    /** "Still watching?" after three episodes with no touch. */
    StillWatching,

    /** The film plays, but none of its audio can play here: why, and another release or keep watching. */
    NoSound,
}

/**
 * What the phone shows over the picture for [PlayerUiState]: whether the controls are up, which moment holds the
 * middle, whether the up-next card is there, the wait's disc and how far the picture is dimmed. Decided in one place,
 * so the layers never disagree.
 *
 * @property waiting what the film waits for while it shows on its own disc: with the controls away and no moment (the
 *   start screen says it itself); the controls show it in play's place.
 * @property pinches whether a pinch takes the film between Fit and Fill: it stands as one of them, and nothing takes
 *   the screen from it.
 */
@Immutable
internal data class PhoneLook(
    val controls: Boolean,
    val moment: Moment?,
    val upNext: Boolean,
    val waiting: Waiting?,
    val dim: Float,
    val pinches: Boolean = false,
)

/** The mock's `.pl.dim`: brightness .55 behind a moment's card. */
private const val MOMENT_DIM = .45f

/** Brightness .6 while the credits roll under the up-next card. */
private const val CREDITS_DIM = .4f

/** In the picture-in-picture window there is the picture and its subtitles: nothing over them. */
private val PictureInPicture = PhoneLook(false, null, upNext = false, waiting = null, dim = 0f)

internal fun phoneLookOf(state: PlayerUiState): PhoneLook = if (state.pip) PictureInPicture else fullScreenLookOf(state)

private fun fullScreenLookOf(state: PlayerUiState): PhoneLook {
    val moment = momentShown(state)
    val free = state.leavesTheControlsTheirPlace(moment)
    val controls = state.controlsVisible && free
    val upNext = state.upNext != null && !state.controlsVisible && free
    val waiting = state.waiting.takeIf { !controls && moment == null }
    return PhoneLook(controls, moment, upNext, waiting, dimOf(moment, upNext), free && state.isFitOrFill)
}

/** The moments whose "Choose another" opens the sources: they step away while the panel is up, as the controls do. */
private val ChoosingAnother = setOf(Moment.Failed, Moment.NoSound)

private fun momentShown(state: PlayerUiState): Moment? =
    momentOf(state).takeUnless { it in ChoosingAnother && state.sheetPanel != null }

/** Whether the picture stands as one of the two a pinch goes between. */
private val PlayerUiState.isFitOrFill: Boolean
    get() = tuning.fit == PictureFit.Fit || tuning.fit == PictureFit.Fill

/**
 * Whether nothing takes the screen from the controls: no [moment], no lock, and no menu up. While a menu's panel or
 * sheet is up the controls step away (the owner, 2026-11-28): the menu stands alone over the film, and they come back
 * as it goes.
 */
private fun PlayerUiState.leavesTheControlsTheirPlace(moment: Moment?): Boolean =
    moment == null && !lock.locked && sheetPanel == null

/** How far the picture is dimmed: behind a moment's card, and a little under the up-next card. */
private fun dimOf(moment: Moment?, upNext: Boolean): Float =
    when {
        moment != null && moment != Moment.Starting -> MOMENT_DIM
        upNext -> CREDITS_DIM
        else -> 0f
    }

private fun momentOf(state: PlayerUiState): Moment? =
    when {
        state.playback is PlaybackUi.Failed -> Moment.Failed
        state.stillWatching != null -> Moment.StillWatching
        state.resume != null -> Moment.Resume
        state.starting != null -> Moment.Starting
        state.soundNotice != null -> Moment.NoSound
        else -> null
    }

/** Which button of the options bar a panel belongs to: it is lit while the panel's sheet is up. */
internal enum class OptionKey {
    Episodes,
    Subtitles,
    Audio,
    Speed,
    Sources,
    More,
}

/** The button [this] panel was opened from, or null for none. */
internal val PlayerPanel.option: OptionKey?
    get() =
        when (this) {
            PlayerPanel.Episodes -> OptionKey.Episodes
            PlayerPanel.Subtitles,
            PlayerPanel.SubtitleDelay -> OptionKey.Subtitles
            PlayerPanel.Audio,
            PlayerPanel.AudioDelay -> OptionKey.Audio
            PlayerPanel.Speed -> OptionKey.Speed
            PlayerPanel.Sources -> OptionKey.Sources
            PlayerPanel.Menu,
            PlayerPanel.Fit,
            PlayerPanel.Sleep,
            PlayerPanel.Chapters,
            PlayerPanel.Cast,
            PlayerPanel.About -> OptionKey.More
            PlayerPanel.None -> null
        }
