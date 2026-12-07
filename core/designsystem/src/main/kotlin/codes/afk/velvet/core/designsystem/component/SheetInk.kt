package codes.afk.velvet.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

/**
 * The inks of the words on a sheet. Hanji's sheet is the paper's surface over the same dim everywhere, the player's
 * over its film too (ADR 0020), so its quiet words are the paper's dim ink, at 4.5:1 on its surface.
 */
public object SheetInk {
    /**
     * A quiet word on a sheet: a row's value, a choice's meaning, a title's line, what a row says under its name, an
     * episode's number and length.
     */
    public val quiet: Color
        @Composable @ReadOnlyComposable get() = VelvetTheme.colors.fgDim

    /** Uta's frost segments' counts at rest (`GlassSegments`, which goes once no screen uses it). */
    internal val segmentCountRest: Color
        @Composable @ReadOnlyComposable get() = VelvetColors.fg3

    /** Uta's frost segments' words at rest (`GlassSegments`, which goes once no screen uses it). */
    internal val segmentRest: Color
        @Composable @ReadOnlyComposable get() = VelvetColors.chrome2

    /** Uta's frost segments' count on the one chosen (`GlassSegments`, which goes once no screen uses it). */
    internal val segmentCountChosen: Color
        @Composable @ReadOnlyComposable get() = VelvetColors.fg2
}
