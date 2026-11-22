package codes.afk.velvet.core.designsystem.component

import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import kotlin.math.ceil

/** How far the soft bar reaches below the status bar before it has faded out. */
private val BarReach = 14.dp
private val BarBlur = 20.dp

/** The blur runs on a quarter-size copy: it has no detail finer than that, and it costs a sixteenth. */
private const val BLUR_SCALE = 0.25f

// A light veil of the page colour over the blur keeps the white status icons readable over a white poster.
private const val VEIL_TOP = 0.42f
private const val VEIL_BOTTOM = 0.22f

// Without a live blur (Android 11 and below, Fire OS) the bar is the veil alone, a little stronger.
private const val PLAIN_TOP = 0.72f
private const val PLAIN_BOTTOM = 0.45f
private const val FADE_FROM = 0.62f

/**
 * What scrolls under the status bar, recorded as it draws so [StatusBarBlur] can draw it again, blurred. The recording
 * is a reference to the content's render node: scrolling updates the bar on the render thread and recomposes nothing.
 */
@Stable public class ScrollBackdrop internal constructor(internal val layer: GraphicsLayer)

/** A [ScrollBackdrop] for one screen. */
@Composable
public fun rememberScrollBackdrop(): ScrollBackdrop {
    val layer = rememberGraphicsLayer()
    return remember(layer) { ScrollBackdrop(layer) }
}

/** Draws this content as usual and records it into [backdrop]. Put it on the scrolling container that starts at y 0. */
public fun Modifier.scrollBackdrop(backdrop: ScrollBackdrop): Modifier = drawWithContent {
    backdrop.layer.record { this@drawWithContent.drawContent() }
    drawLayer(backdrop.layer)
}

/**
 * The phone's status bar over a scrolling page, as iOS draws it: what passes under the clock and icons is blurred under
 * a light veil of the page colour, and the bar fades out a few dp below them, with no hard edge and no dark band. Put
 * it last in the screen's full-size box, at the top, over the content that [backdrop] records.
 */
@Composable
public fun StatusBarBlur(backdrop: ScrollBackdrop, modifier: Modifier = Modifier) {
    val live = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    Column(modifier.fillMaxWidth().softBar(backdrop, live)) {
        Spacer(Modifier.windowInsetsTopHeight(WindowInsets.statusBars))
        Spacer(Modifier.height(BarReach))
    }
}

private fun Modifier.softBar(backdrop: ScrollBackdrop, live: Boolean): Modifier = graphicsLayer {
    compositingStrategy = CompositingStrategy.Offscreen
}
    .drawWithCache {
        val page = VelvetColors.page
        val fade = Brush.verticalGradient(0f to Color.Black, FADE_FROM to Color.Black, 1f to Color.Transparent)
        val veil =
            if (live) Brush.verticalGradient(0f to page.copy(alpha = VEIL_TOP), 1f to page.copy(alpha = VEIL_BOTTOM))
            else Brush.verticalGradient(0f to page.copy(alpha = PLAIN_TOP), 1f to page.copy(alpha = PLAIN_BOTTOM))
        val blurred =
            if (live) {
                obtainGraphicsLayer().apply {
                    val radius = BarBlur.toPx() * BLUR_SCALE
                    renderEffect = BlurEffect(radius, radius, TileMode.Clamp)
                    val small = IntSize(ceil(size.width * BLUR_SCALE).toInt(), ceil(size.height * BLUR_SCALE).toInt())
                    // A reference to the page's render node, not a copy: it follows the page as it scrolls.
                    record(this@drawWithCache, layoutDirection, small) {
                        scale(BLUR_SCALE, BLUR_SCALE, pivot = Offset.Zero) { drawLayer(backdrop.layer) }
                    }
                }
            } else {
                null
            }
        onDrawBehind {
            if (blurred != null) {
                scale(1f / BLUR_SCALE, 1f / BLUR_SCALE, pivot = Offset.Zero) { drawLayer(blurred) }
            }
            drawRect(veil)
            drawRect(fade, blendMode = BlendMode.DstIn)
        }
    }
