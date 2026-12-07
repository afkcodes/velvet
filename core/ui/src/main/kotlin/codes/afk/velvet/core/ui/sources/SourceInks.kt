package codes.afk.velvet.core.ui.sources

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import codes.afk.velvet.core.designsystem.hanji.TvRowInks
import codes.afk.velvet.core.designsystem.theme.VelvetColorScheme
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

/**
 * A fake is dimmed by colour, not opacity: the ink mixed into the surface in sRGB, as CSS's `color-mix` does
 * (`.src.fake`). The mock mixes half of each, which is 3.5:1 on Paper and 4.3 on Charcoal; 58 % of the ink is the least
 * that keeps 4.5:1 on every paper, still well under the dim words' 7 to 8.
 */
internal const val FAKE_INK: Float = .58f

/**
 * The inks a release's row is drawn in, each read while drawing: the sheet's at rest, and in a focused TV row white on
 * the title's colour, [turned] (0 to 1) of the way. [faded] is a fake's facts and name.
 */
@Stable
internal class SourceInks(
    val fg: ColorProducer,
    val dim: ColorProducer,
    val faded: ColorProducer,
    val turned: () -> Float,
)

/** The inks of a row on a sheet: the paper's, which do not move. */
@Composable
internal fun rememberSheetInks(): SourceInks {
    val colors = VelvetTheme.colors
    return remember(colors) {
        val fake = colors.fake()
        SourceInks(fg = { colors.fg }, dim = { colors.fgDim }, faded = { fake }, turned = { 0f })
    }
}

/** The inks of a TV row's [inks], which turn white as focus comes. */
@Composable
internal fun rememberRowInks(inks: TvRowInks): SourceInks {
    val colors = VelvetTheme.colors
    return remember(inks, colors) { SourceInks(inks.fg, inks.dim, inks.turn(colors.fake()), inks.turned) }
}

/** A fake's ink: [FAKE_INK] of the ink in the surface, mixed in sRGB. */
internal fun VelvetColorScheme.fake(): Color =
    Color(
        red = surface2.red + (fg.red - surface2.red) * FAKE_INK,
        green = surface2.green + (fg.green - surface2.green) * FAKE_INK,
        blue = surface2.blue + (fg.blue - surface2.blue) * FAKE_INK,
    )
