package codes.afk.velvet.core.designsystem.theme

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Velvet's spacing: Hanji's scale ([s1] to [s12], ADR 0020) and the TV's layout constants. [xs] to [xxl] are the same
 * steps under Uta's names, kept until no screen uses them.
 */
public object VelvetSpacing {
    public val s1: Dp = 4.dp
    public val s2: Dp = 8.dp
    public val s3: Dp = 12.dp
    public val s4: Dp = 16.dp
    public val s5: Dp = 20.dp
    public val s6: Dp = 24.dp
    public val s8: Dp = 32.dp
    public val s10: Dp = 40.dp
    public val s12: Dp = 48.dp

    /** The phone's side margin (Hanji's gutter, `--s5`). */
    public val gutter: Dp = s5

    public val xs: Dp = 4.dp
    public val sm: Dp = 8.dp
    public val md: Dp = 12.dp
    public val lg: Dp = 16.dp
    public val xl: Dp = 24.dp
    public val xxl: Dp = 32.dp

    /** Overscan-safe padding at the sides of every TV screen: where a row's first card starts. */
    public val tvEdge: Dp = 48.dp

    /** Overscan-safe padding at the root of every TV screen: 48 dp on the sides, 24 dp top and bottom. */
    public val tvOverscan: PaddingValues = PaddingValues(horizontal = tvEdge, vertical = 24.dp)

    /** From a TV row's heading to the top of its cards at rest (`.th-rail`'s padding-top). */
    public val tvRowHeadingGap: Dp = 14.dp

    /** Long TV text is constrained to this width. */
    public val tvReadableWidth: Dp = 600.dp
}
