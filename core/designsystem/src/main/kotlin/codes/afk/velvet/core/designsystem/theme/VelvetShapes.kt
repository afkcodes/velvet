package codes.afk.velvet.core.designsystem.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Hanji's radii (ADR 0020): art at [sm], a choice card or a row at [md], a sheet at [lg]. Pills and circles are fully
 * round ([VelvetShapes.pill], [VelvetShapes.circle]), never a radius.
 */
public object VelvetRadius {
    /** 8: a preview inside a card, a row's leading glyph. */
    public val xs: Dp = 8.dp

    /** 12: art (posters, stills, tiles), an accent picker's option. */
    public val sm: Dp = 12.dp

    /** 16: a choice card, a focused row. */
    public val md: Dp = 16.dp

    /** 20: a sheet. */
    public val lg: Dp = 20.dp

    /** 28: the largest surfaces. */
    public val xl: Dp = 28.dp
}

/**
 * Velvet's shapes. Hanji's (ADR 0020) are [pill], [circle] and the radius scale [xs] to [xl] ([VelvetRadius]); the
 * others are Uta's (ADR 0015) and go once no screen uses them.
 */
public object VelvetShapes {
    /** Hanji's radii as shapes; art is [sm]. */
    public val xs: Shape = RoundedCornerShape(VelvetRadius.xs)
    public val sm: Shape = RoundedCornerShape(VelvetRadius.sm)
    public val md: Shape = RoundedCornerShape(VelvetRadius.md)
    public val lg: Shape = RoundedCornerShape(VelvetRadius.lg)
    public val xl: Shape = RoundedCornerShape(VelvetRadius.xl)

    /** The phone's primary and secondary buttons: continuous corners (a squircle), never an abrupt arc. */
    public val button: Shape = SquircleShape(16.dp)

    /** Buttons, chips, tags' ends and tab pills: fully round. */
    public val pill: Shape = RoundedCornerShape(percent = 50)

    /** Round icon buttons, dots and the watched tick. */
    public val circle: Shape = CircleShape

    /** The corner of posters and stills, which a picture in flight travels from or to. */
    public val artRadius: Dp = 8.dp

    /** Posters and stills. */
    public val art: Shape = RoundedCornerShape(artRadius)

    /** Grouped lists on cards, fields. */
    public val group: Shape = RoundedCornerShape(14.dp)

    /** Panels that sit over video (the player restyle replaces this). */
    public val overlay: Shape = RoundedCornerShape(20.dp)

    /** Release-fact chips. */
    public val chip: Shape = RoundedCornerShape(5.dp)

    /** Outlined quality badges. */
    public val badge: Shape = RoundedCornerShape(4.dp)
}
