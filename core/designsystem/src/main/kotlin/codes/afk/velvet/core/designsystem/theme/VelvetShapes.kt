package codes.afk.velvet.core.designsystem.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/** Velvet's shapes (Marquee): rounded-rectangle buttons, fully rounded pills, circular icon buttons, radius-10 art. */
public object VelvetShapes {
    /** Primary and secondary buttons, square icon buttons: continuous corners (a squircle), never an abrupt arc. */
    public val button: Shape = SquircleShape(16.dp)

    /** Filter pills. */
    public val pill: Shape = RoundedCornerShape(percent = 50)

    /** Round icon buttons, dots and the watched tick. */
    public val circle: Shape = CircleShape

    /** Posters and stills. */
    public val art: Shape = RoundedCornerShape(10.dp)

    /** Grouped lists on cards, fields. */
    public val group: Shape = RoundedCornerShape(14.dp)

    /** Panels that sit over video (the player restyle replaces this). */
    public val overlay: Shape = RoundedCornerShape(20.dp)

    /** Release-fact chips. */
    public val chip: Shape = RoundedCornerShape(5.dp)

    /** Outlined quality badges. */
    public val badge: Shape = RoundedCornerShape(4.dp)
}
