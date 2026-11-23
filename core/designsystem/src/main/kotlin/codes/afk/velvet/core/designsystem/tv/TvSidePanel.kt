package codes.afk.velvet.core.designsystem.tv

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.frost.GlassStyle
import codes.afk.velvet.core.designsystem.frost.frostGlass
import codes.afk.velvet.core.designsystem.motion.Feels

// The TV mock's `.panel` and `.dim`: 440 dp from the right, 34 from the top; the page under it at 55 % of the dim.
private val PanelWidth = 440.dp
private val PanelTop = 34.dp
private val Dim = Color(0xFF050506)
private const val DIM = .55f

/**
 * The TV's sheet: a panel of frost sliding in from the right over the dimmed page (the TV Title mock's sources). It
 * comes in on `Feels.Sheet` and goes on `Feels.SheetClose`, moved in a layer's block, so nothing recomposes as it
 * moves.
 *
 * While [open], focus is in it and stays in it: it enters at [entry] when there is one (the release Play picks), else
 * at the panel's first focusable; the arrows never leave it, and Back calls [onClose]. The screen puts focus back where
 * the panel was opened from. Its glass reads [backdrop], which must not contain the panel: the page under it.
 */
@Composable
public fun TvSidePanel(
    open: Boolean,
    onClose: () -> Unit,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    entry: FocusRequester? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shown = remember { Animatable(if (open) 1f else 0f) }
    val focus = remember { FocusRequester() }
    val close by rememberUpdatedState(onClose)
    val holds by rememberUpdatedState(open)
    LaunchedEffect(open) {
        if (open) {
            withFrameNanos {}
            (entry ?: focus).requestFocus()
            shown.animateTo(1f, Feels.Sheet.progress())
        } else {
            shown.animateTo(0f, Feels.SheetClose.progress())
        }
    }
    val gone by remember { derivedStateOf { shown.value <= 0f } }
    if (!open && gone) return
    if (open) {
        NavigationBackHandler(
            state = rememberNavigationEventState(currentInfo = NavigationEventInfo.None),
            onBackCompleted = { close() },
        )
    }
    Box(modifier.fillMaxSize()) {
        Spacer(Modifier.fillMaxSize().drawBehind { drawRect(Dim, alpha = shown.value.coerceIn(0f, 1f) * DIM) })
        Column(
            Modifier.align(Alignment.CenterEnd)
                .width(PanelWidth)
                .fillMaxHeight()
                .graphicsLayer { translationX = (1f - shown.value) * size.width }
                .frostGlass(backdrop, radius = 0.dp, tracks = { shown.value }, style = GlassStyle.Sheet)
                .padding(top = PanelTop)
                .focusRequester(focus)
                // Closing, it lets focus go back to where the panel was opened from.
                .focusProperties { onExit = { if (holds) cancelFocusChange() } }
                .focusGroup()
                .testTag("panel"),
            content = content,
        )
    }
}
