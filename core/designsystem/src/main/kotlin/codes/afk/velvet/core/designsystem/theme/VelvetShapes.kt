package codes.afk.velvet.core.designsystem.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/** Velvet's shapes: buttons are pills, icon-only buttons are circles, cards and rows use the card radius. */
public object VelvetShapes {
    /** Every button with a label. Never a rounded square. */
    public val pill: Shape = RoundedCornerShape(percent = 50)

    /** Icon-only buttons and dots. */
    public val circle: Shape = CircleShape

    /** Data badges. */
    public val badge: Shape = RoundedCornerShape(6.dp)

    /** Cards and list rows. */
    public val card: Shape = RoundedCornerShape(12.dp)

    /** Overlays such as the up-next panel. */
    public val overlay: Shape = RoundedCornerShape(20.dp)

    /** Sheets. */
    public val sheet: Shape = RoundedCornerShape(28.dp)
}
