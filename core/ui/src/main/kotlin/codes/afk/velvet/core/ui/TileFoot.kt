package codes.afk.velvet.core.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.VelvetRadius
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

// `.vv-tile .logo`: centred at the foot, 10 dp in from the sides and 12 up from the foot, at most 34 tall.
private val LogoSide = 10.dp
private val LogoFoot = 12.dp
private val LogoMaxHeight = 34.dp
private const val NAME_LINES = 3

/**
 * What a title's tile shows over its picture (`.vv-tile`), [width] wide and as large as [modifier] makes it: the shade
 * at its foot and the title's logo there, centred, at most 34 dp tall (in light lettering when it is dark, with its
 * soft shadow baked in: [CardLogo]), or the title's name in words where it has no backdrop or no logo. The words are
 * the scrim's, as on any picture. A TV tile's [shadedPicture] has the shade in it ([TileShade], cut where it is
 * decoded): the shade is then drawn only while that picture has nothing to show, its lower corners rounded as the
 * art's, since a TV card draws no clip.
 */
@Composable
internal fun TileFoot(art: TitleArt, width: Dp, modifier: Modifier = Modifier, shadedPicture: Painter? = null) {
    val words = VelvetTheme.colors.onScrim
    Box(modifier.footShade(shadedPicture)) {
        val logo = art.logo
        if (art.background != null && logo != null) {
            TileLogo(logo, art.name, width - LogoSide * 2)
        } else {
            BasicText(
                art.name,
                Modifier.align(Alignment.BottomCenter).padding(horizontal = LogoSide, vertical = LogoFoot),
                style = VelvetTheme.type.cardTitle.copy(textAlign = TextAlign.Center),
                color = { words },
                maxLines = NAME_LINES,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The logo, centred at the tile's foot, at most [width] wide and 34 dp tall. */
@Composable
private fun BoxScope.TileLogo(logo: String, name: String, width: Dp) {
    CardLogo(
        logo,
        width,
        LogoMaxHeight,
        name,
        Modifier.align(Alignment.BottomCenter)
            .offset(y = CardLogoRoom - LogoFoot)
            .width(width + CardLogoRoom * 2)
            .height(LogoMaxHeight + CardLogoRoom * 2),
    )
}

/**
 * The shade at the tile's foot ([TileShade]), so its logo or name reads on any picture: one gradient over its lower
 * part, or, over a [shadedPicture], none once it has come (and until then the same, its corners rounded).
 */
private fun Modifier.footShade(shadedPicture: Painter?): Modifier = drawWithCache {
    val top = size.height * (1f - TileShade.share)
    val shade =
        Brush.verticalGradient(
            0f to Color.Transparent,
            1f to Color.Black.copy(alpha = TileShade.alpha),
            startY = top,
            endY = size.height,
        )
    if (shadedPicture == null) {
        onDrawBehind { drawRect(shade, topLeft = Offset(0f, top)) }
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
        onDrawBehind { if (!shadedPicture.intrinsicSize.isSpecified) drawPath(foot, shade) }
    }
}
