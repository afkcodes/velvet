package codes.afk.velvet.core.ui.sources

import androidx.compose.ui.graphics.Color
import codes.afk.velvet.core.designsystem.theme.Accent
import codes.afk.velvet.core.designsystem.theme.Paper
import codes.afk.velvet.core.designsystem.theme.VelvetColorScheme
import kotlin.math.pow
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A fake's facts in a list of sources (`.src.fake`) are dimmed by colour, not opacity: on both papers they still read
 * at 4.5:1 on the sheet, and stand back from the dim words beside them.
 */
class SourceInksTest {
    private fun luminance(color: Color): Double {
        fun channel(value: Float): Double =
            value.toDouble().let { if (it <= 0.04045) it / 12.92 else ((it + 0.055) / 1.055).pow(2.4) }
        return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
    }

    private fun contrast(a: Color, b: Color): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    @Test
    fun aFakesFactsReadOnEveryPaperAndStandBackFromTheDimWords() {
        for (paper in Paper.entries) {
            val colors = VelvetColorScheme.of(paper, Accent.Scarlet)
            val fake = contrast(colors.fake(), colors.surface2)
            val dim = contrast(colors.fgDim, colors.surface2)
            assertTrue("a fake's facts on $paper are $fake:1", fake >= BODY)
            assertTrue("a fake's facts on $paper ($fake:1) stand back from the dim words ($dim:1)", fake < dim)
        }
    }

    private companion object {
        const val BODY = 4.5
    }
}
