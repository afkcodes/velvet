package codes.afk.velvet.core.designsystem.fog

import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.VelvetShapes

/** Dark enough that white text passes WCAG AA over any frame, white included. */
private val GlassFill = Color(0xFF0C0C0E).copy(alpha = 0.74f)

private val Highlight = Color.White.copy(alpha = 0.18f)

/**
 * Fog glass for panels and buttons that sit over video (DESIGN.md: "player panels fall back to a darker translucent
 * fill"). Video is drawn by the system on its own surface, so nothing in Compose can blur it: this is the dark
 * translucent fill with the hairline highlight on its top edge, the same on every Android version. Over artwork that
 * Compose draws, use [FogGlass] instead.
 */
public fun Modifier.glassOverVideo(shape: Shape = VelvetShapes.overlay): Modifier =
    clip(shape).background(GlassFill).drawWithContent {
        drawContent()
        drawLine(Highlight, start = Offset.Zero, end = Offset(size.width, 0f), strokeWidth = 1.dp.toPx())
    }
