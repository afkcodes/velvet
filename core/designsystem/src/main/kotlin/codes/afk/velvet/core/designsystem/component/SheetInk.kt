package codes.afk.velvet.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import codes.afk.velvet.core.designsystem.frost.GlassStyle
import codes.afk.velvet.core.designsystem.theme.VelvetColors

/**
 * The inks of the words on a sheet, which its glass decides. The app's sheets stand over the dark pages under the
 * mock's tint, and their quiet words are tertiary. The player's sheet over the film ([GlassStyle.SheetOverFilm]) is
 * lighter frost, so the film shows through it, and there every quiet word is secondary, which keeps 4.5:1 over a frame
 * that is all white where tertiary would not (ADR 0015, amended 2026-11-28).
 */
public object SheetInk {
    /**
     * A quiet word on the sheet that is up: a row's value, a choice's meaning, a title's line, what a row says under
     * its name, an episode's number and length. Off a sheet, tertiary.
     */
    public val quiet: Color
        @Composable @ReadOnlyComposable get() = if (overFilm()) VelvetColors.fg2 else VelvetColors.fg3

    /** A segment's words while it is not the one chosen: the chrome at 52 %, or the quiet ink over the film. */
    internal val segmentRest: Color
        @Composable @ReadOnlyComposable get() = if (overFilm()) VelvetColors.fg2 else VelvetColors.chrome2

    /** The count on the segment chosen: secondary, or primary over the film, where the lit pill is lighter. */
    internal val segmentCountChosen: Color
        @Composable @ReadOnlyComposable get() = if (overFilm()) VelvetColors.fg else VelvetColors.fg2

    /** Whether the sheet the words stand on is the player's over its film. */
    @Composable
    @ReadOnlyComposable
    private fun overFilm(): Boolean = LocalSheet.current?.glass == GlassStyle.SheetOverFilm
}
