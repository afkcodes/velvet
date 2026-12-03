package codes.afk.velvet.feature.player

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** A touch on a locked screen shows its hint and nothing else. */
private fun MutableStateFlow<Local>.showLockHint() {
    update { it.copy(lock = it.lock.copy(hintVisible = true), interactions = it.interactions + 1) }
}

/** Does [action] unless the screen is locked, which only shows the lock's hint. */
private inline fun ControlsModel.unlessLocked(action: () -> Unit) {
    if (locked) local.showLockHint() else action()
}

/**
 * The controls: whether they are shown, which panel is open, the lock and the stats overlay. A locked screen ignores
 * every touch but shows its hint, and unlocks when the lock is held for [UNLOCK_HOLD_MILLIS].
 */
internal class ControlsModel : ControlsActions {
    val local = MutableStateFlow(Local())

    val locked: Boolean
        get() = local.value.lock.locked

    /** Counts as a touch: the controls' hide timer starts again, and so does the wait that asks "still watching?". */
    fun touch() {
        local.update { it.copy(interactions = it.interactions + 1) }
    }

    override fun onToggleControls() = unlessLocked {
        local.update { it.copy(controlsVisible = !it.controlsVisible, interactions = it.interactions + 1) }
    }

    override fun onInteraction() = unlessLocked {
        local.update { it.copy(controlsVisible = true, interactions = it.interactions + 1) }
    }

    /**
     * Opens [panel]; opened from another (More's rows, the delays under the tracks) it takes that one's place and
     * remembers it, for its way back.
     */
    override fun onOpenPanel(panel: PlayerPanel) = unlessLocked {
        local.update {
            val from = it.panel.takeIf { open -> open != PlayerPanel.None && open != panel } ?: PlayerPanel.None
            it.copy(panel = panel, panelFrom = from, controlsVisible = true, interactions = it.interactions + 1)
        }
    }

    /**
     * Back from a panel to the one it was opened from, or closed when it was opened by itself. About, which the sources
     * go back to, is itself More's.
     */
    override fun onPanelBack() {
        local.update {
            val from = if (it.panelFrom == PlayerPanel.About) PlayerPanel.Menu else PlayerPanel.None
            it.copy(panel = it.panelFrom, panelFrom = from, interactions = it.interactions + 1)
        }
    }

    override fun onClosePanel() {
        local.update { it.closed().copy(interactions = it.interactions + 1) }
    }

    override fun onToggleStats() {
        local.update { it.closed().copy(statsOn = !it.statsOn) }
    }

    override fun onLock() {
        local.update { it.closed().copy(lock = LockUi(locked = true), controlsVisible = false) }
    }

    override fun onUnlockPressed() {
        if (locked) local.update { it.copy(lock = it.lock.copy(hintVisible = true, unlocking = true)) }
    }

    override fun onUnlockReleased() {
        local.update { it.copy(lock = it.lock.copy(unlocking = false)) }
    }

    /**
     * The phone's player went into its picture-in-picture window ([on]) or back to full screen. In the window there is
     * only the picture: no panel, no controls. Back on the full screen the controls are there, as after a touch.
     */
    override fun onPictureInPicture(on: Boolean) {
        local.update {
            if (on) it.closed().copy(pip = true, controlsVisible = false)
            else it.copy(pip = false, controlsVisible = true, interactions = it.interactions + 1)
        }
    }
}
