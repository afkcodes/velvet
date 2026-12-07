package codes.afk.velvet.core.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

// `.vv-tile .logo`: centred at the foot, 10 dp in from the sides and 12 up from the foot, at most 34 tall.
private val LogoSide = 10.dp
private val LogoFoot = 12.dp
private val LogoMaxHeight = 34.dp
private const val NAME_LINES = 3

// `.vv-scrim-foot`: the lower 55 % of a tile, black at 72 % at its foot to clear.
private const val SHADE_SHARE = .55f
private const val SHADE_FOOT = .72f

/**
 * What a title's tile shows over its picture (`.vv-tile`), [width] wide: the shade at its foot and the title's logo
 * there, centred, at most 34 dp tall (in light lettering when it is dark, with its soft shadow baked in: [CardLogo]),
 * or the title's name in words where it has no backdrop or no logo. The words are the scrim's, as on any picture.
 */
@Composable
internal fun TileFoot(art: TitleArt, width: Dp, modifier: Modifier = Modifier) {
    val words = VelvetTheme.colors.onScrim
    Box(modifier.fillMaxSize().footShade()) {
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

/** The shade at the tile's foot, so its logo or name reads on any picture: one gradient over its lower part. */
private fun Modifier.footShade(): Modifier = drawWithCache {
    val top = size.height * (1f - SHADE_SHARE)
    val shade =
        Brush.verticalGradient(
            0f to Color.Transparent,
            1f to Color.Black.copy(alpha = SHADE_FOOT),
            startY = top,
            endY = size.height,
        )
    onDrawBehind { drawRect(shade, topLeft = Offset(0f, top)) }
}
