package codes.afk.velvet.core.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * The status bar's icons over a page that puts a picture under them on the light paper (the phone's Home, whose hero
 * stays dark on every paper): light while [overPicture] says the picture is under the bar, the paper's dark ones once
 * the page has scrolled it away, and the paper's again when the page goes. On a dark paper the icons are always light
 * and this does nothing. [overPicture] is read as it changes (a scroll), never while composing.
 */
@Composable
public fun StatusBarOverPicture(overPicture: () -> Boolean) {
    if (VelvetTheme.colors.isDark) return
    val view = LocalView.current
    val over = rememberUpdatedState(overPicture)
    LaunchedEffect(view) {
        val window = view.context.activity()?.window ?: return@LaunchedEffect
        val bars = WindowCompat.getInsetsController(window, view)
        try {
            snapshotFlow { over.value() }.distinctUntilChanged().collect { bars.isAppearanceLightStatusBars = !it }
        } finally {
            bars.isAppearanceLightStatusBars = true
        }
    }
}

private tailrec fun Context.activity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.activity()
        else -> null
    }
