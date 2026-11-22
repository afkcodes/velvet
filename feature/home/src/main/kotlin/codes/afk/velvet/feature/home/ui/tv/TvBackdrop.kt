package codes.afk.velvet.feature.home.ui.tv

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import codes.afk.velvet.core.designsystem.component.ArtShades
import codes.afk.velvet.core.designsystem.component.ShadeEdge
import codes.afk.velvet.core.designsystem.component.artShade
import codes.afk.velvet.core.designsystem.theme.VelvetMotion
import codes.afk.velvet.core.ui.ArtworkDecoding
import codes.afk.velvet.core.ui.rememberArtwork

// Where the picture is anchored: object-position 70% 25% of the mockup, as an alignment bias (-1 to 1).
private val ArtAlignment = BiasAlignment(horizontalBias = 0.4f, verticalBias = -0.5f)

/**
 * The art of the TV's Home: the title's backdrop fills the screen (cross-fading when it changes), under a shade on the
 * left and bottom behind the text and the row, and at the top under the bar. With no [url] there is nothing here: the
 * page colour.
 */
@Composable
internal fun TvBackdrop(url: String?, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        Crossfade(
            url,
            animationSpec = tween(VelvetMotion.ArtMillis, easing = VelvetMotion.standardEasing),
            label = "backdrop",
        ) { current ->
            if (current != null) {
                Image(
                    rememberArtwork(current, maxWidth, maxHeight, ArtworkDecoding.Backdrop),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    alignment = ArtAlignment,
                    contentScale = ContentScale.Crop,
                )
            }
        }
        Box(
            Modifier.fillMaxSize()
                .artShade(ShadeEdge.Left, ArtShades.TvLeft)
                .artShade(ShadeEdge.Bottom, ArtShades.TvBottom)
                .artShade(ShadeEdge.Top, ArtShades.TvTop)
        )
    }
}
