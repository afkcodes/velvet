package codes.afk.velvet.core.designsystem.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Velvet's shapes (Marquee): rounded-rectangle buttons, fully rounded pills, circular icon buttons, radius-8 art. */
public object VelvetShapes {
    /**
     * The phone's primary and secondary buttons and the TV's square icon button: continuous corners (a squircle), never
     * an abrupt arc.
     */
    public val button: Shape = SquircleShape(16.dp)

    /** Filter pills, the TV's buttons (one line or two) and its search field. */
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
