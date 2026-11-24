package codes.afk.velvet.feature.player.ui.phone

import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Rect
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.unit.IntSize
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.content.ContextCompat
import androidx.core.util.Consumer
import androidx.lifecycle.Lifecycle
import codes.afk.velvet.core.ui.videoFrame
import codes.afk.velvet.feature.player.PlayerActions
import codes.afk.velvet.feature.player.PlayerUiState
import codes.afk.velvet.feature.player.SEEK_STEP_MS
import codes.afk.velvet.feature.player.WindowActions
import kotlin.math.roundToInt

/**
 * The phone player's picture-in-picture window. The app has one activity for every page, so the window is that
 * activity's: the player tells it what the window is while the player is open ([update]) and takes it back when it
 * leaves ([close]), so no other page goes into the window by itself.
 */
internal class PictureInPictureWindow(private val activity: ComponentActivity) : WindowActions {
    private val icons by lazy(LazyThreadSafetyMode.NONE) { PipIcons(activity) }
    private var spec: PipSpec? = null

    /** The window as [state] wants it: the film's shape and whether it plays. Tells the platform only of a change. */
    fun update(state: PlayerUiState) {
        val aspect = pipAspectOf(state.videoAspect)
        // In the window the screen is the window: where the picture stood on the full screen is kept for the next time.
        val source = if (state.pip) spec?.source else pictureOnScreen(state.videoAspect)
        val next = PipSpec(aspect, state.isPlaying, source)
        if (next == spec) return
        spec = next
        activity.setPictureInPictureParams(pipParamsOf(activity, next, icons))
    }

    /** The top row's button: the film goes into the window now. */
    override fun onPictureInPicture() {
        val current = spec ?: return
        try {
            activity.enterPictureInPictureMode(pipParamsOf(activity, current, icons))
        } catch (_: IllegalStateException) {
            // The viewer turned picture-in-picture off for Velvet in the system's settings: the button does nothing.
        }
    }

    /** Before Android 12 the window cannot go in by itself: going home while the film plays takes it in here. */
    fun onUserLeaving() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && spec?.playing == true) onPictureInPicture()
    }

    /** The player is leaving: the window has no buttons, and going home no longer takes anything into it. */
    fun close() {
        spec = null
        activity.setPictureInPictureParams(pipParamsOff())
    }

    /**
     * Where the picture stands on the full screen now, shown whole and centred: the window grows out of it. Null until
     * the screen has turned to landscape, as the player always is, and while the picture's shape is unknown.
     */
    private fun pictureOnScreen(aspect: Float?): Rect? {
        val decor = activity.window.decorView
        if (decor.height == 0 || decor.width <= decor.height || aspect == null) return null
        val frame = videoFrame(IntSize(decor.width, decor.height), aspect)
        return Rect(
            frame.left.roundToInt(),
            frame.top.roundToInt(),
            frame.right.roundToInt(),
            frame.bottom.roundToInt(),
        )
    }
}

/** The window of the activity the player is in, where the device has picture-in-picture; null where it has none. */
@Composable
internal fun rememberPictureInPictureWindow(): PictureInPictureWindow? {
    val activity = LocalActivity.current as? ComponentActivity
    return remember(activity) {
        activity
            ?.takeIf { it.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE) }
            ?.let(::PictureInPictureWindow)
    }
}

/**
 * Keeps [window] as [state] wants it and hears it: going into it and out (out to the full screen brings the controls
 * back; the window closed is the end of watching, so the player leaves, the film already paused and saved by the stop
 * that came first), its three buttons, and, before Android 12, the viewer going home.
 */
@Composable
internal fun PictureInPictureEffects(window: PictureInPictureWindow?, state: PlayerUiState, actions: PlayerActions) {
    if (window == null) return
    val activity = LocalActivity.current as? ComponentActivity ?: return
    SideEffect { window.update(state) }
    val current = rememberUpdatedState(actions)
    DisposableEffect(window, activity) {
        val mode =
            Consumer<PictureInPictureModeChangedInfo> { info ->
                onWindowMode(info.isInPictureInPictureMode, activity.lifecycle.currentState, current.value)
            }
        val leaving = Runnable { window.onUserLeaving() }
        val receiver = PipControlReceiver { control -> current.value.onPipControl(control) }
        activity.addOnPictureInPictureModeChangedListener(mode)
        activity.addOnUserLeaveHintListener(leaving)
        ContextCompat.registerReceiver(
            activity,
            receiver,
            IntentFilter(ACTION_PIP_CONTROL),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        onDispose {
            activity.removeOnPictureInPictureModeChangedListener(mode)
            activity.removeOnUserLeaveHintListener(leaving)
            activity.unregisterReceiver(receiver)
            window.close()
        }
    }
}

/**
 * The window opened ([inWindow]) or went. Brought back to the full screen the activity is still started; closed, it was
 * stopped first, so [lifecycle] tells the two apart.
 */
internal fun onWindowMode(inWindow: Boolean, lifecycle: Lifecycle.State, actions: PlayerActions) {
    actions.controls.onPictureInPicture(inWindow)
    if (!inWindow && !lifecycle.isAtLeast(Lifecycle.State.STARTED)) actions.leave.onBack()
}

/** What a button of the window does: the same as the full screen's jumps and play. */
internal fun PlayerActions.onPipControl(control: PipControl) {
    when (control) {
        PipControl.SeekBack -> transport.onSeekBy(-SEEK_STEP_MS)
        PipControl.PlayPause -> transport.onTogglePlayPause()
        PipControl.SeekForward -> transport.onSeekBy(SEEK_STEP_MS)
    }
}
