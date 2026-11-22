package codes.afk.velvet.feature.player

import androidx.compose.ui.input.key.Key

/** What a key does to the player on TV, when it is not the focused button's to handle. */
internal enum class TvKeyAction {
    SeekBack,
    SeekForward,
    TogglePlay,
    ShowControls,

    /** Up: the controls appear with focus on the buttons that open the info and the tracks. */
    ShowControlsOnTracks,
}

/** Keys that mean the same whatever is on screen: the remote's media keys. */
private val MediaKeys =
    mapOf(
        Key.MediaPlayPause to TvKeyAction.TogglePlay,
        Key.MediaFastForward to TvKeyAction.SeekForward,
        Key.MediaRewind to TvKeyAction.SeekBack,
    )

/** Keys with a meaning of their own while the controls are hidden. */
private val HiddenKeys =
    mapOf(
        Key.DirectionLeft to TvKeyAction.SeekBack,
        Key.DirectionRight to TvKeyAction.SeekForward,
        Key.DirectionUp to TvKeyAction.ShowControlsOnTracks,
        Key.DirectionCenter to TvKeyAction.TogglePlay,
        Key.Enter to TvKeyAction.TogglePlay,
        Key.NumPadEnter to TvKeyAction.TogglePlay,
    )

/**
 * The player's own meaning of [key] (docs/specs/player.md, tv-focus-and-dpad): with the controls hidden any key shows
 * them, Left and Right seek, OK plays and pauses and Up goes to the info and track buttons. With them shown the arrows
 * and OK belong to whichever button has focus. Media keys work in every state. Back is the navigation's, and an open
 * panel takes every key; null means "not mine".
 */
internal fun tvKeyAction(key: Key, controlsVisible: Boolean, panelOpen: Boolean): TvKeyAction? =
    when {
        key == Key.Back || panelOpen -> null
        key in MediaKeys -> MediaKeys[key]
        controlsVisible -> null
        else -> HiddenKeys[key] ?: TvKeyAction.ShowControls
    }
