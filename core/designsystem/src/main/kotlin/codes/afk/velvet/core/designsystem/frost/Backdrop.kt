package codes.afk.velvet.core.designsystem.frost

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalGraphicsContext

/**
 * What lies behind frost: a part of the screen, drawn where it always was and recorded as it draws, so glass and the
 * soft strips elsewhere can draw it again through a blur. This is Velvet's one blur mechanism (ADR 0015).
 *
 * The recording is a reference to the content's render node, not a picture of it: a list moving under glass only
 * invalidates the draw of what moved, nothing recomposes, and the blur is redrawn on the render thread in the same
 * frame.
 *
 * A backdrop must never contain the glass or strip that reads it (a recording that draws itself has no end). Home has
 * two: its stage (the room and the hero's art), which its glass buttons read, and its whole page, which the status bar
 * strip reads; the app records the pages for the tab bar and the strip under it.
 */
@Stable
public class Backdrop
internal constructor(internal val layer: GraphicsLayer, internal val shared: SharedBlurs? = null) {
    /** False where blur is not available: the source records nothing and glass over it is solid. */
    internal var live: Boolean by mutableStateOf(false)

    /** Where the recorded content stands. Written as it is placed, read while drawing. */
    internal var coordinates: LayoutCoordinates? = null
}

/** Where this backdrop's content stands, when it can be blurred now: it is live and on screen. */
internal fun Backdrop.blurrable(): LayoutCoordinates? = coordinates?.takeIf { live && it.isAttached }

/**
 * A [Backdrop] for one part of a screen. [live] is false where glass is solid (see [rememberGlassLive]).
 *
 * [shared]: the glass over it blurs it once between them, each piece drawing its part of the one blur, instead of each
 * blurring what lies behind it. For a backdrop that changes many times a second under several pieces of glass at once
 * (the player's film under its controls), where blurring it once for each costs the render thread a frame's budget.
 */
@Composable
public fun rememberBackdrop(live: Boolean = rememberGlassLive(), shared: Boolean = false): Backdrop {
    val layer = rememberGraphicsLayer()
    val context = LocalGraphicsContext.current
    val blurs = if (shared) remember(context) { SharedBlurs(context) } else null
    val backdrop = remember(layer, blurs) { Backdrop(layer, blurs) }
    SideEffect { backdrop.live = live }
    return backdrop
}

/**
 * Draws this content as it would be drawn, and records it into [backdrop] for glass elsewhere to blur. Content that is
 * not [shown] is recorded and not drawn: a stand-in for what is on screen some other way, which the window cannot read
 * (the player's video, on a surface of its own).
 */
public fun Modifier.backdropSource(backdrop: Backdrop, shown: Boolean = true): Modifier = onPlaced {
    backdrop.coordinates = it
}
    .drawWithContent {
        if (!backdrop.live) {
            if (shown) drawContent()
            return@drawWithContent
        }
        backdrop.layer.record { this@drawWithContent.drawContent() }
        if (shown) drawLayer(backdrop.layer)
    }
