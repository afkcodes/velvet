package codes.afk.velvet.core.designsystem.component

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import codes.afk.velvet.core.designsystem.theme.Accent
import codes.afk.velvet.core.designsystem.theme.Paper
import codes.afk.velvet.core.designsystem.theme.VelvetColorScheme
import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Hanji's sheet and side panel (ADR 0020) on every paper with every accent: the paper's `surface2`, opaque, over black
 * at 55 %, the player's over its film too. Every word on it passes WCAG AA (4.5:1), and the tick 3:1. (The grab is the
 * mock's ink at 30 %, a mark that says the sheet can be pulled, not the only way to lower it.)
 */
class SheetContrastTest {
    private fun luminance(color: Color): Double {
        fun channel(value: Float): Double =
            value.toDouble().let { if (it <= 0.04045) it / 12.92 else ((it + 0.055) / 1.055).pow(2.4) }
        return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
    }

    private fun contrast(text: Color, surface: Color): Double {
        val a = luminance(text.compositeOver(surface))
        val b = luminance(surface)
        return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
    }

    private fun assertContrast(minimum: Double, text: Color, surface: Color, what: String) {
        val ratio = contrast(text, surface)
        assertTrue("$what is $ratio:1, needs $minimum:1", ratio >= minimum)
    }

    private fun everyScheme(check: (String, VelvetColorScheme) -> Unit) {
        for (paper in Paper.entries) for (accent in Accent.entries) {
            check("$accent on $paper", VelvetColorScheme.of(paper, accent))
        }
    }

    @Test
    fun theScrimIsBlackAt55AndTheSheetFloats8InWithHanjisLargeCorners() {
        assertEquals(.55f, SheetDims.DIM, .001f)
        assertEquals(8f, SheetDims.Inset.value, .001f)
        assertEquals(20f, SheetDims.Radius.value, .001f)
        assertEquals(.75f, SheetDims.MOST_OF_WINDOW, .001f)
    }

    @Test
    fun everyWordOnTheSheetPassesOnItsSurface() = everyScheme { name, colors ->
        val sheet = colors.surface2
        assertContrast(BODY, colors.fg, sheet, "a title, a row, a size on $name")
        assertContrast(BODY, colors.fgDim, sheet, "a line, a file's name, a service on $name")
        assertContrast(BODY, colors.warningText, sheet, "a fake's warning on $name")
        assertContrast(LARGE, colors.accent, sheet, "the playing one's tick on $name")
    }

    @Test
    fun statusPillsReadOnTheirTintsOnTheSheet() = everyScheme { name, colors ->
        assertContrast(BODY, colors.successText, colors.successSoft, "Ready on $name")
        assertContrast(BODY, colors.infoText, colors.infoSoft, "Downloads first on $name")
    }

    private companion object {
        const val BODY = 4.5
        const val LARGE = 3.0
    }
}
