package codes.afk.velvet.feature.player

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update

/** Controls hide this long after the last touch, while playing. */
internal const val CONTROLS_HIDE_MILLIS = 3_000L

/** The parts of the screen's state the ViewModel owns, apart from what the engine reports. */
internal data class Local(
    val controlsVisible: Boolean = true,
    val locked: Boolean = false,
    val panel: PlayerPanel = PlayerPanel.None,
    val statsOn: Boolean = false,
    val scrubbing: Boolean = false,
    val resume: ResumeOffer? = null,
    val noStream: Boolean = false,
    val episode: String? = null,
    val videoFrame: VideoFrame? = null,
    /** Counts touches, so each one starts the hide timer again. */
    val interactions: Int = 0,
)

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

/**
 * The controls: whether they are shown, which panel is open, the lock and the stats overlay. A locked screen ignores
 * every touch until it is unlocked.
 */
internal class ControlsModel : ControlsActions {
    val local = MutableStateFlow(Local())

    val locked: Boolean
        get() = local.value.locked

    private inline fun unlessLocked(action: () -> Unit) {
        if (!locked) action()
    }

    override fun onToggleControls() = unlessLocked {
        local.update { it.copy(controlsVisible = !it.controlsVisible, interactions = it.interactions + 1) }
    }

    override fun onInteraction() = unlessLocked {
        local.update { it.copy(controlsVisible = true, interactions = it.interactions + 1) }
    }

    override fun onOpenPanel(panel: PlayerPanel) = unlessLocked {
        local.update { it.copy(panel = panel, controlsVisible = true) }
    }

    override fun onClosePanel() {
        local.update { it.copy(panel = PlayerPanel.None, interactions = it.interactions + 1) }
    }

    override fun onToggleStats() {
        local.update { it.copy(statsOn = !it.statsOn, panel = PlayerPanel.None) }
    }

    override fun onLock() {
        local.update { it.copy(locked = true, controlsVisible = false, panel = PlayerPanel.None) }
    }

    override fun onUnlock() {
        local.update { it.copy(locked = false, controlsVisible = true, interactions = it.interactions + 1) }
    }

    /** A scrub is under way (or over): the controls stay while it is. */
    fun scrubbing(on: Boolean) {
        local.update { it.copy(scrubbing = on, interactions = it.interactions + 1) }
    }

    /**
     * Hides the controls [CONTROLS_HIDE_MILLIS] after the last touch while [playing]. A panel or a scrub in progress
     * keeps them, and so does anything but playing.
     */
    suspend fun hideWhenIdle(playing: Flow<Boolean>) {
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
}
