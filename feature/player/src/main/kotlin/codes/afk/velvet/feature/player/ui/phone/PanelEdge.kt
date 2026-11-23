package codes.afk.velvet.feature.player.ui.phone

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// The side panel's edge (`.ppanel`): `inset 1px 0 0` white at 8 %, and `-24px 0 60px` black at 40 % falling left.
private val EdgeLight = Color.White.copy(alpha = .08f)
private val EdgeWidth = 1.dp

/** Past this far from the panel's edge the shadow is under one level. */
private val ShadowReach = 114.dp

/**
 * The shadow's alpha by its distance from the panel's edge, in dp: a Gaussian of 30 dp (CSS's 60 px blur is twice the
 * deviation) of the panel moved 24 dp left, `.4 * Phi((24 - d) / 30)`, sampled where it changes.
 */
private val ShadowAt =
    listOf(
        0f to .315f,
        12f to .262f,
        24f to .2f,
        36f to .138f,
        48f to .085f,
        60f to .046f,
        72f to .022f,
        90f to .006f,
        114f to 0f,
    )

/** The shadow the panel casts to its left, drawn outside its bounds, under its glass. */
internal fun Modifier.castShadowLeft(): Modifier = drawWithCache {
    val reach = ShadowReach.toPx()
    val stops =
        ShadowAt.reversed()
            .map { (dp, alpha) -> (1f - dp / ShadowReach.value) to Color.Black.copy(alpha = alpha) }
            .toTypedArray()
    val shadow = Brush.horizontalGradient(*stops, startX = -reach, endX = 0f)
    onDrawBehind { drawRect(shadow, Offset(-reach, 0f), Size(reach, size.height)) }
}

/** The hairline of light along the panel's left edge, over its glass. */
internal fun Modifier.litLeftEdge(): Modifier = drawWithContent {
    drawContent()
    drawRect(EdgeLight, size = Size(EdgeWidth.toPx(), size.height))
}
