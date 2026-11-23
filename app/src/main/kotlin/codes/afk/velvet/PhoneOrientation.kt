package codes.afk.velvet

import android.content.pm.ActivityInfo
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.navigation3.runtime.NavKey
import codes.afk.velvet.core.navigation.Player

/**
 * The orientation the phone's window asks for with [top] on screen: the player turns to whichever landscape the sensor
 * says; every page you browse is portrait, however the phone is held or lies. Decided here, by destination, rather than
 * for the whole app in the manifest, so the player keeps turning.
 */
internal fun orientationFor(top: NavKey): Int =
    if (top is Player) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT

/** Asks the window for [top]'s orientation ([orientationFor]) as the page on top changes. */
@Composable
internal fun PhoneOrientation(top: NavKey) {
    val activity = LocalActivity.current ?: return
    val wanted = orientationFor(top)
    SideEffect { if (activity.requestedOrientation != wanted) activity.requestedOrientation = wanted }
}
