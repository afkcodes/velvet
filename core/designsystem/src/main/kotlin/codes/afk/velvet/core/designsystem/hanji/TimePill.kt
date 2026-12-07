package codes.afk.velvet.core.designsystem.hanji

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

/** `.vv-time`: 9 to each side of the figures, 3 above and below them. */
private val Side = 9.dp
private val Above = 3.dp

/** Layouts kept: the times of the last few ticks. */
private const val CACHE = 8

/**
 * A time of the player's (`.vv-time`: "38:12", "−26:48") in a small dark pill of its own over the film: DM Mono, the
 * words' ink on the scheme's scrim at 60 %. [text] is read while drawing, so the time changes with the position and
 * nothing recomposes, and nothing a screen reader reads changes with it (the seek bar says where the film is). It is
 * laid out as wide as [widest] (DM Mono gives every figure one width: pass the time's shape, "00:00", which changes
 * only when a figure comes or goes), and the pill hugs what it says at its start, or its [end]. An empty [text] draws
 * nothing.
 */
@Composable
public fun TimePill(text: () -> String, widest: String, modifier: Modifier = Modifier, end: Boolean = false) {
    val style = VelvetTheme.type.time
    val colors = VelvetTheme.colors
    val measurer = rememberTextMeasurer(cacheSize = CACHE)
    val density = LocalDensity.current
    val slot =
        remember(measurer, style, widest, density) {
            val laid = measurer.measure(widest, style, maxLines = 1).size
            with(density) {
                Size(laid.width + Side.toPx() * 2, laid.height + Above.toPx() * 2)
            }
        }
    Spacer(
        modifier.size(with(density) { slot.width.toDp() }, with(density) { slot.height.toDp() }).drawWithCache {
            val side = Side.toPx()
            val above = Above.toPx()
            val drawn = Drawn(measurer)
            onDrawBehind {
                val laid = drawn.layout(text(), style) ?: return@onDrawBehind
                val width = laid.size.width + side * 2
                val atEnd = end != (layoutDirection == LayoutDirection.Rtl)
                val left = if (atEnd) size.width - width else 0f
                drawRoundRect(
                    colors.over,
                    Offset(left, 0f),
                    Size(width, size.height),
                    CornerRadius(size.height / 2f),
                )
                drawText(laid, colors.onScrim, Offset(left + side, above))
            }
        }
    )
}

/** The last time laid out, kept: a frame that draws the same time again lays out nothing. */
private class Drawn(private val measurer: TextMeasurer) {
    private var words: String? = null
    private var laid: TextLayoutResult? = null

    fun layout(text: String, style: TextStyle): TextLayoutResult? {
        if (text.isEmpty()) return null
        if (text != words) {
            laid = measurer.measure(text, style, maxLines = 1)
            words = text
        }
        return laid
    }
}
