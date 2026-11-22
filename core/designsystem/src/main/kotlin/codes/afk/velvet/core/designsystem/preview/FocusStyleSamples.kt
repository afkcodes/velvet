package codes.afk.velvet.core.designsystem.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import codes.afk.velvet.core.designsystem.component.ButtonStyle
import codes.afk.velvet.core.designsystem.focus.DepthFocusStyle
import codes.afk.velvet.core.designsystem.focus.FocusStyle
import codes.afk.velvet.core.designsystem.focus.LoupeFocusStyle
import codes.afk.velvet.core.designsystem.focus.ProjectorFocusStyle
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.TvPillButton

/**
 * The card rows of [TvCardsSample] under three buttons that switch the focus style while it runs, to compare Projector,
 * Loupe and Depth with a remote in hand. Tags are `style:<name>`.
 */
@Composable
internal fun FocusStyleSwitcherSample(modifier: Modifier = Modifier) {
    var style: FocusStyle by remember { mutableStateOf(ProjectorFocusStyle) }
    VelvetTheme(FormFactor.Tv, focusStyle = style) {
        Column(modifier.fillMaxSize().background(VelvetColors.ground).padding(top = VelvetSpacing.xl)) {
            Row(
                Modifier.padding(start = VelvetSpacing.tvEdge),
                horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.md),
            ) {
                StyleButton("Projector", ProjectorFocusStyle, style) { style = it }
                StyleButton("Loupe", LoupeFocusStyle, style) { style = it }
                StyleButton("Depth", DepthFocusStyle, style) { style = it }
            }
            TvCardsSample()
        }
    }
}

@Composable
private fun StyleButton(name: String, style: FocusStyle, current: FocusStyle, onChoose: (FocusStyle) -> Unit) {
    TvPillButton(
        name,
        onClick = { onChoose(style) },
        modifier = Modifier.testTag("style:$name"),
        style = if (style == current) ButtonStyle.Primary else ButtonStyle.Secondary,
    )
}
