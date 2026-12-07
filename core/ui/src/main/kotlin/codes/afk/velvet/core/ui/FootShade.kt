package codes.afk.velvet.core.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.painter.Painter
import codes.afk.velvet.core.designsystem.theme.VelvetRadius

/**
 * A shade over the lower [share] of a picture, black from [alpha] at its foot to clear (`.vv-scrim-foot`), so words or
 * a logo there read on any picture.
 */
public class FootShade(public val share: Float, public val alpha: Float)

/**
 * The shade at a TV tile's foot (`.vv-tile`'s `.vv-scrim-foot`): its lower 55 %, black at 72 % at the foot to clear.
 */
internal val TileShade: FootShade = FootShade(share = .55f, alpha = .72f)

/**
 * [shade] at the foot of a card's art, so its logo, name or bar reads on any picture: one gradient over its lower part,
 * or, over a [shadedPicture] (a TV card's, with the shade in it, [rememberCardArtwork]), none once that has come, and
 * until then the same with its lower corners rounded as the art's (a TV card draws no clip).
 */
public fun Modifier.footShade(shade: FootShade, shadedPicture: Painter? = null): Modifier = drawWithCache {
    val top = size.height * (1f - shade.share)
    val gradient =
        Brush.verticalGradient(
            0f to Color.Transparent,
            1f to Color.Black.copy(alpha = shade.alpha),
            startY = top,
            endY = size.height,
        )
    if (shadedPicture == null) {
        onDrawBehind { drawRect(gradient, topLeft = Offset(0f, top)) }
    } else {
        val corner = CornerRadius(VelvetRadius.sm.toPx())
        val foot =
            Path().apply {
                addRoundRect(
                    RoundRect(
                        0f,
                        top,
                        size.width,
                        size.height,
                        bottomRightCornerRadius = corner,
                        bottomLeftCornerRadius = corner,
                    )
                )
            }
        // Read while drawing: the picture coming takes the shade away, and composes nothing.
        onDrawBehind { if (!shadedPicture.intrinsicSize.isSpecified) drawPath(foot, gradient) }
    }
}
