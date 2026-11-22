package codes.afk.velvet.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** How far the shade reaches below the status bar, fading out. */
private val ShadeReach = 20.dp

/**
 * A shade of the page colour behind the status bar, fixed over a phone screen that scrolls under it, so the clock and
 * icons never sit on a row's text or a poster. Put it last in the screen's full-size box, at the top.
 */
@Composable
public fun StatusBarShade(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .artShade(ShadeEdge.Top, ArtShades.StatusBar)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(bottom = ShadeReach)
    )
}
