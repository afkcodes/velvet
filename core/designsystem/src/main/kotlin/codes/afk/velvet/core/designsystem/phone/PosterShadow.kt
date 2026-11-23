package codes.afk.velvet.core.designsystem.phone

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.flight.painter
import codes.afk.velvet.core.designsystem.motion.CoverShadow

/** `.topres .im`: `0 14px 30px -12px` black at 70 % under a radius-8 poster. A flight from it carries it. */
public val PosterShadow: CoverShadow = CoverShadow(y = 14.dp, blur = 30.dp, spread = 12.dp, alpha = .7f)

private val ArtRadius = 8.dp

/**
 * The soft shadow under a poster that stands on a page by itself (Search's top result), drawn behind it and outside its
 * bounds: put it before the poster's clip.
 */
@Composable
public fun Modifier.posterShadow(): Modifier {
    val shadow = remember { PosterShadow.painter() }
    return drawBehind { with(shadow) { drawShadow(PosterShadow.alpha, ArtRadius) } }
}
