package codes.afk.velvet.core.designsystem.theme

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextStyle
import kotlin.math.max
import kotlin.math.roundToInt

/** Figtree's own line, its ascent and descent: 0.95 + 0.25 em. */
private const val FIGTREE_LINE_EM = 1.2f

/**
 * Lays this text out the way CSS lays its lines where [style]'s line height is less than the font's own height (the
 * pages' 30/34 title, the 23/25 and 26/30 names): each line takes the line height, the glyphs centred in it and free to
 * overflow it, as a browser draws them. Compose keeps such a line as tall as the font, which would stand a 30/34 title
 * 2.4 dp taller than the mock's and move everything under it. Put it last in the text's modifiers. Where the line
 * height is the taller, it changes nothing.
 */
public fun Modifier.cssLineBox(style: TextStyle): Modifier = layout { measurable, constraints ->
    val text = measurable.measure(constraints.copy(minHeight = 0))
    val fontPx = style.fontSize.toPx()
    val natural = fontPx * FIGTREE_LINE_EM
    val line = if (style.lineHeight.isEm) style.lineHeight.value * fontPx else style.lineHeight.toPx()
    if (line >= natural) {
        layout(text.width, text.height) { text.place(0, 0) }
    } else {
        val lines = max(1, (text.height / natural).roundToInt())
        val box = (line * lines).roundToInt()
        layout(text.width, box) { text.place(0, (box - text.height) / 2) }
    }
}
