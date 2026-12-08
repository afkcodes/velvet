package codes.afk.velvet.feature.player

import androidx.compose.ui.input.key.Key

/** What a key does to the player on TV, when it is not the focused button's to handle. */
internal enum class TvKeyAction {
    SeekBack,
    SeekForward,
    TogglePlay,
    ShowControls,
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
        Key.DirectionCenter to TvKeyAction.TogglePlay,
        Key.Enter to TvKeyAction.TogglePlay,
        Key.NumPadEnter to TvKeyAction.TogglePlay,
    )

/**
 * The player's own meaning of [key] (docs/specs/player.md, tv-focus-and-dpad): with the controls hidden any key shows
 * them (with focus on Play), Left and Right also seek and OK plays and pauses. With them shown the arrows and OK belong
 * to whichever control has focus. Media keys work in every state. Back is the navigation's, and an open panel takes
 * every key; null means "not mine".
 */
internal fun tvKeyAction(key: Key, controlsVisible: Boolean, panelOpen: Boolean): TvKeyAction? =
    when {
        key == Key.Back || panelOpen -> null
        key in MediaKeys -> MediaKeys[key]
        controlsVisible -> null
        else -> HiddenKeys[key] ?: TvKeyAction.ShowControls
    }
