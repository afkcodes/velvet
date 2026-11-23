package codes.afk.velvet.core.designsystem.phone

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.ArtShades
import codes.afk.velvet.core.designsystem.component.ShadeEdge
import codes.afk.velvet.core.designsystem.component.artShade
import codes.afk.velvet.core.designsystem.motion.PressScale
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

/** `.tile`: 98 tall, radius 12, a hairline rim of white at 10 %; the name 12 in and 10 up from the bottom-left. */
public val ArtTileHeight: Dp = 98.dp
private val TileShape = RoundedCornerShape(12.dp)
private val TileRim = Color.White.copy(alpha = .1f)
private val NameStart = 12.dp
private val NameBottom = 10.dp

/**
 * A tile of art with a name on it (a genre to browse, `search.html`'s `.tile`): [art] fills it under a shade of ink
 * from the bottom, the card's colour standing behind a picture still on its way, and [label] sits at the bottom-left.
 * Tap calls [onClick]; it goes down as Uta's tiles do.
 */
@Composable
public fun ArtTile(art: Painter?, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .height(ArtTileHeight)
            .pressable(onClick, PressScale.TILE, contentDescription = label)
            .clip(TileShape)
            .background(VelvetColors.card)
    ) {
        if (art != null) {
            Image(art, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        Box(Modifier.fillMaxSize().artShade(ShadeEdge.Bottom, ArtShades.Tile).border(.5.dp, TileRim, TileShape))
        BasicText(
            label,
            Modifier.align(Alignment.BottomStart).padding(start = NameStart, end = NameStart, bottom = NameBottom),
            style = VelvetTheme.typography.tileLabel,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
