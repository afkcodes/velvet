package codes.afk.velvet.core.designsystem.theme

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Velvet's spacing: a 4 dp scale, plus the TV layout constants from the standards. */
public object VelvetSpacing {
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

    /** Distance from a row heading to the top of the scaled focused card. */
    public val tvRowHeadingGap: Dp = 20.dp

    /** Long TV text is constrained to this width. */
    public val tvReadableWidth: Dp = 600.dp
}
