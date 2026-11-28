package codes.afk.velvet.feature.player

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** Controls hide this long after the last touch, while playing. */
internal const val CONTROLS_HIDE_MILLIS = 3_000L

/** Holding the lock this long unlocks the screen. */
internal const val UNLOCK_HOLD_MILLIS = 1_000L

/** The "hold to unlock" hint stays this long after a tap on the locked screen. */
internal const val LOCK_HINT_MILLIS = 2_000L

/** What decides whether the controls are about to hide. Every touch changes it, which restarts the wait. */
private data class IdleKey(
    val visible: Boolean,
    val playing: Boolean,
    val panel: PlayerPanel,
    val scrubbing: Boolean,
    val touches: Int,
) {
    /** A panel or a scrub in progress keeps the controls where they are. */
    val interrupted: Boolean
        get() = panel != PlayerPanel.None || scrubbing
}

/** A scrub is under way (or over): the controls stay while it is ([hideWhenIdle]). */
internal fun ControlsModel.scrubbing(on: Boolean) {
    local.update { it.copy(scrubbing = on, interactions = it.interactions + 1) }
}

/** Unlocks once the lock has been held for [UNLOCK_HOLD_MILLIS]; letting go sooner starts it over. */
internal suspend fun ControlsModel.unlockWhenHeld() {
    local
        .map { it.lock.unlocking }
        .distinctUntilChanged()
        .collectLatest { holding ->
            if (holding) {
                delay(UNLOCK_HOLD_MILLIS)
                local.update { it.copy(lock = LockUi(), controlsVisible = true, interactions = it.interactions + 1) }
            }
        }
}

/** Takes the hint away [LOCK_HINT_MILLIS] after the last touch on the locked screen, unless the lock is held. */
internal suspend fun ControlsModel.hideLockHintWhenIdle() {
    local
        .map { Triple(it.lock.hintVisible, it.lock.unlocking, it.interactions) }
        .distinctUntilChanged()
        .collectLatest { (visible, holding, _) ->
            if (visible && !holding) {
                delay(LOCK_HINT_MILLIS)
                local.update { it.copy(lock = it.lock.copy(hintVisible = false)) }
            }
        }
}

/**
 * Hides the controls [CONTROLS_HIDE_MILLIS] after the last touch while [playing]. A panel or a scrub in progress keeps
 * them, and so does anything but playing.
 */
internal suspend fun ControlsModel.hideWhenIdle(playing: Flow<Boolean>) {
    combine(local, playing) { local, playing ->
            IdleKey(local.controlsVisible, playing, local.panel, local.scrubbing, local.interactions)
        }
        .distinctUntilChanged()
        .collectLatest { key ->
            if (key.visible && key.playing && !key.interrupted) {
                delay(CONTROLS_HIDE_MILLIS)
                local.update { it.copy(controlsVisible = false) }
            }
        }
}
