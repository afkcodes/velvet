package codes.afk.velvet.core.designsystem.frost

import android.os.Build
import android.view.WindowManager
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import java.util.function.Consumer

/**
 * Whether glass is really glass here, or its solid stand-in.
 *
 * Below Android 12 there is no `RenderEffect` (Fire OS is API 28 to 30), so glass is always solid there. From Android
 * 12 on, the platform's word is `WindowManager.isCrossWindowBlurEnabled`: false when the viewer turned window blurs
 * off, in battery saver, or where the device cannot blur. It is followed while the app runs, so battery saver going on
 * makes the glass solid on the next frame.
 */
@Composable
public fun rememberGlassLive(): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
    val context = LocalContext.current
    val windows = remember(context) { context.getSystemService(WindowManager::class.java) }
    return windows != null && rememberBlurEnabled(windows)
}

@RequiresApi(Build.VERSION_CODES.S)
@Composable
private fun rememberBlurEnabled(windows: WindowManager): Boolean {
    var enabled by remember(windows) { mutableStateOf(windows.isCrossWindowBlurEnabled) }
    DisposableEffect(windows) {
        // Called on the main thread, as the listener writes state that composition reads.
        val listener = Consumer<Boolean> { enabled = it }
        windows.addCrossWindowBlurEnabledListener(listener)
        onDispose { windows.removeCrossWindowBlurEnabledListener(listener) }
    }
    return enabled
}
