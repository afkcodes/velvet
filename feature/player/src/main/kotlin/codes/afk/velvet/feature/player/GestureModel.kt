package codes.afk.velvet.feature.player

import codes.afk.velvet.core.playback.PlayerController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Taps within this long of the last jump go on jumping: the ripple stays, and each tap adds 10 seconds. */
internal const val SEEK_STREAK_MILLIS = 700L

/** The brightness or volume indicator stays this long after the finger last moved. */
internal const val LEVEL_HUD_MILLIS = 900L

/**
 * The touch language of the picture: a tap shows or hides the controls, a double tap on a half jumps 10 seconds that
 * way and the taps after it (+20, +30) add up while the ripple lasts, and a swipe on an edge shows its level. On a
 * locked screen every tap only shows the lock's hint.
 */
internal class GestureModel(
    private val scope: CoroutineScope,
    private val controller: PlayerController,
    private val controls: ControlsModel,
) : GestureActions {
    private var fading: Job? = null

    override fun onTap(side: ScreenSide) {
        if (!controls.locked && controls.local.value.gesture is GestureUi.Seek) jump(side)
        else controls.onToggleControls()
    }

    override fun onDoubleTap(side: ScreenSide) {
        if (controls.locked) controls.onToggleControls() else jump(side)
    }

    override fun onLevelChange(kind: LevelKind, level: Float) {
        if (controls.locked) return
        show(GestureUi.Level(kind, percentOf(level)), LEVEL_HUD_MILLIS)
    }

    private fun jump(side: ScreenSide) {
        controller.seekBy(seekDeltaMs(side))
        controls.touch()
        show(nextSeekHint(controls.local.value.gesture, side), SEEK_STREAK_MILLIS)
    }

    private fun show(gesture: GestureUi, forMillis: Long) {
        controls.local.update { it.copy(gesture = gesture) }
        fading?.cancel()
        fading = scope.launch {
            delay(forMillis)
            controls.local.update { it.copy(gesture = null) }
        }
    }
}
