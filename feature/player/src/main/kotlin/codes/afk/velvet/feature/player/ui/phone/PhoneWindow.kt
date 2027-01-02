package codes.afk.velvet.feature.player.ui.phone

import android.app.Activity
import android.content.Context
import android.media.AudioManager
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import codes.afk.velvet.core.playback.FrameRateMatcher
import codes.afk.velvet.feature.player.VideoFrame
import kotlin.math.roundToInt

private const val MAX_SYSTEM_BRIGHTNESS = 255f
private const val MID_BRIGHTNESS = 0.5f

/** A level from 0 to 1 that can be read and changed, such as the screen's brightness or the media volume. */
@Stable internal class Level(val read: () -> Float, val write: (Float) -> Unit)

/** The two levels the swipe gestures change: brightness of this window, and the media volume. */
@Stable internal class LevelControls(val brightness: Level, val volume: Level)

/** The levels of this window and this device, for the swipe gestures. */
@Composable
internal fun rememberLevelControls(): LevelControls {
    val context = LocalContext.current
    val activity = LocalActivity.current
    return remember(context, activity) {
        LevelControls(brightness = brightnessOf(context, activity), volume = volumeOf(context))
    }
}

/** This window's brightness. It starts from the system's setting, and the window gives it back on leaving. */
private fun brightnessOf(context: Context, activity: Activity?): Level =
    Level(
        read = {
            val own =
                activity?.window?.attributes?.screenBrightness ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            if (own >= 0f) own else systemBrightness(context)
        },
        write = { level ->
            activity?.window?.let { window ->
                window.attributes = window.attributes.apply { screenBrightness = level }
            }
        },
    )

private fun systemBrightness(context: Context): Float = runCatching {
    Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS) / MAX_SYSTEM_BRIGHTNESS
}
    .getOrDefault(MID_BRIGHTNESS)

private fun volumeOf(context: Context): Level {
    val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    return Level(
        read = { audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max },
        write = { level -> audio.setStreamVolume(AudioManager.STREAM_MUSIC, (level * max).roundToInt(), 0) },
    )
}

/**
 * Sets the window up for watching on the phone, and puts it back on leaving: the system bars hidden (a swipe from the
 * edge shows them for a moment), the picture under the camera cutout, the screen kept on, and brightness given back to
 * the system. The app turns the window to landscape for the player, as it keeps every other page portrait.
 *
 * While the film is alone on the screen ([filmAlone]: nothing drawn over it, [OverFilm]) the display is held at its
 * rate once the video says what it is, as on TV ([FrameRateMatcher]: the lowest mode at a whole multiple of it), and
 * given back to the phone's own choice while anything is up and on leaving. Other apps' controls run at the phone's own
 * rate, so Velvet's do while they are used, and the film keeps its rate while it is watched. Measured on the motorola
 * signature (2026-12-29), which caps a fullscreen video at 60 Hz: with no mode asked for, a 23.976 film stayed at 60
 * Hz, 3:2, the whole film (0 of 1431 frames even, though Media3 told the surface 23.98); held at its 24 Hz mode every
 * frame was even (1437 of 1441) but the controls drew at 24 fps too (41.7 ms a frame, against 16.7 at 60 Hz).
 */
@Composable
internal fun PhonePlayerWindow(videoFrame: VideoFrame?, filmAlone: Boolean) {
    val activity = LocalActivity.current ?: return
    val view = LocalView.current
    val matcher = remember(activity) { FrameRateMatcher(activity.window) }
    DisposableEffect(activity) {
        val window = activity.window
        val cutoutMode = window.attributes.layoutInDisplayCutoutMode
        window.attributes =
            window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val bars = WindowCompat.getInsetsController(window, view)
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            bars.show(WindowInsetsCompat.Type.systemBars())
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            window.attributes =
                window.attributes.apply {
                    layoutInDisplayCutoutMode = cutoutMode
                    screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                }
            matcher.restore()
        }
    }
    LaunchedEffect(videoFrame, filmAlone) {
        if (videoFrame != null && filmAlone) {
            matcher.match(videoFrame.frameRate, videoFrame.widthPx, videoFrame.heightPx)
        } else {
            matcher.restore()
        }
    }
}
