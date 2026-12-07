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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.motion.Feels
import codes.afk.velvet.core.designsystem.theme.VelvetColorScheme
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

// The TV mock's `.panel` and `.dim` (`tv-sources`): 430 dp from the right, 32 dp over what it shows; what is under it
// at black 55 %; a fade into the panel's surface over its last 44 dp (`.fadefoot`).
private val PanelWidth = 430.dp
private val PanelTop = 32.dp
private const val DIM = .55f
private val FootFade = 44.dp

/** Where a [TvSidePanel]'s words stand: 28 dp in from its left edge (`.panel`'s padding)... */
public val TvPanelStart: Dp = 28.dp

/** ...and 32 dp from its right. */
public val TvPanelEnd: Dp = 32.dp

/**
 * The TV's sheet: a panel sliding in from the right over the page dimmed by black at 55 % (the TV mock's sources),
 * Hanji's: the paper's `surface2` with a hairline at its left edge, no glass. It comes in on `Feels.Sheet` and goes on
 * `Feels.SheetClose`, moved in a layer's block, so nothing recomposes as it moves; what it shows fades into its surface
 * at its foot. Its words stand [TvPanelStart] and [TvPanelEnd] in; a row reaches 14 dp further each way for its focus.
 *
 * While [open], focus is in it and stays in it: it enters at [entry] when there is one (the release Play picks), else
 * at the panel's first focusable; the arrows never leave it, and Back calls [onClose]. The screen puts focus back where
 * the panel was opened from. [backdrop] was what its frost read; Hanji has none, and it is not read (it goes once no
 * screen passes it).
 */
@Composable
public fun TvSidePanel(
    open: Boolean,
    onClose: () -> Unit,
    @Suppress("UnusedParameter") backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    entry: FocusRequester? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shown = remember { Animatable(if (open) 1f else 0f) }
    val focus = remember { FocusRequester() }
    val close by rememberUpdatedState(onClose)
    val holds by rememberUpdatedState(open)
    val outside = remember { OutsidePress() }
    val colors = VelvetTheme.colors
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
        Spacer(Modifier.fillMaxSize().drawBehind { drawRect(Color.Black, alpha = shown.value.coerceIn(0f, 1f) * DIM) })
        Column(
            Modifier.align(Alignment.CenterEnd)
                .width(PanelWidth)
                .fillMaxHeight()
                .graphicsLayer { translationX = (1f - shown.value) * size.width }
                .panelSurface(colors)
                .padding(top = PanelTop)
                .focusRequester(focus)
                .onPreviewKeyEvent(outside::swallows)
                // Closing, it lets focus go back to where the panel was opened from.
                .focusProperties { onExit = { if (holds) cancelFocusChange() } }
                .focusGroup()
                .testTag("panel"),
            content = content,
        )
    }
}

/** The panel's surface, the hairline at its left edge, and the fade into the surface at its foot over what it shows. */
private fun Modifier.panelSurface(colors: VelvetColorScheme): Modifier = drawWithCache {
    val line = 1.dp.toPx()
    val fade = FootFade.toPx().coerceAtMost(size.height)
    val foot = Offset(0f, size.height - fade)
    val brush = Brush.verticalGradient(listOf(Color.Transparent, colors.surface2), foot.y, size.height)
    onDrawWithContent {
        drawRect(colors.surface2)
        drawRect(colors.line, size = Size(line, size.height))
        drawContent()
        drawRect(brush, topLeft = foot, size = Size(size.width, fade))
    }
}

/**
 * A panel opened by a long press of OK is opened while OK is still held, and focus goes into it before the finger
 * lifts. The release then lands on the row focus entered, which a remote's own release would click. A click needs its
 * press inside the panel: a release of OK whose first press (not a repeat of a held key) the panel never saw is the end
 * of the press that opened it, and goes no further.
 */
private class OutsidePress {
    private var pressedHere = false

    /** Whether [event] is the release of a press that began outside the panel, which the panel then swallows. */
    fun swallows(event: KeyEvent): Boolean =
        when {
            event.key !in OkKeys -> false
            event.type == KeyEventType.KeyDown -> {
                if (event.nativeKeyEvent.repeatCount == 0) pressedHere = true
                false
            }
            event.type == KeyEventType.KeyUp -> !pressedHere.also { pressedHere = false }
            else -> false
        }
}

private val OkKeys = setOf(Key.DirectionCenter, Key.Enter, Key.NumPadEnter)
