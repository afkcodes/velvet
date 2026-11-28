package codes.afk.velvet.feature.player.ui.tv

import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import codes.afk.velvet.core.playback.FrameRateMatcher
import codes.afk.velvet.feature.player.VideoFrame

/**
 * Sets the window up for watching on TV, and puts it back on leaving: the screen stays on, and the display is switched
 * to the video's frame rate (and up to its size, when the video is taller than the display's mode and the TV has a mode
 * for it) once the video says what they are, then handed back to the system's own choice.
 */
@Composable
internal fun TvPlayerWindow(videoFrame: VideoFrame?) {
    val activity = LocalActivity.current ?: return
    val matcher = remember(activity) { FrameRateMatcher(activity.window) }
    DisposableEffect(activity) {
        activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            matcher.restore()
        }
    }
    LaunchedEffect(videoFrame) { videoFrame?.let { matcher.match(it.frameRate, it.widthPx, it.heightPx) } }
}
