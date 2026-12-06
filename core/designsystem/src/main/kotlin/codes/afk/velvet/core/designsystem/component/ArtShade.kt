package codes.afk.velvet.core.designsystem.component

import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import codes.afk.velvet.core.designsystem.theme.VelvetColors

/** The edge of a picture a shade grows from; stop positions count from that edge. */
public enum class ShadeEdge {
    Top,
    Bottom,
    Left,
}

/**
 * One stop of a shade: [position] is a share (0 to 1) of the picture's height or width from the edge, [alpha] how dark.
 */
@Immutable public data class ShadeStop(val position: Float, val alpha: Float)

/**
 * The dark shade over key art (over a picture, a gradient of the page colour, never glass): a linear gradient in
 * [VelvetColors.page] from [edge], through [stops] in order of position, drawn over whatever this element holds, so it
 * goes on the art's own box or on an empty box laid over the art alike. Text sits only where the shade is darkest, and
 * is drawn after it. The gradient is built once per size; the soft focus under it is [HeroArt]'s.
 *
 * It is all that blends the art into the page and keeps words over the art readable wherever there is no blur (below
 * Android 12): drawn under the picture, it would leave the picture's edge hard and the words on the bare art.
 */
public fun Modifier.artShade(edge: ShadeEdge, stops: List<ShadeStop>): Modifier = drawWithCache {
    val colors = stops.map { VelvetColors.page.copy(alpha = it.alpha) }
    val positions = stops.map { it.position }
    val (start, end) =
        when (edge) {
            ShadeEdge.Top -> Offset.Zero to Offset(0f, size.height)
            ShadeEdge.Bottom -> Offset(0f, size.height) to Offset.Zero
            ShadeEdge.Left -> Offset.Zero to Offset(size.width, 0f)
        }
    val brush =
        Brush.linearGradient(
            colorStops = positions.zip(colors).toTypedArray(),
            start = start,
            end = end,
        )
    onDrawWithContent {
        drawContent()
        drawRect(brush)
    }
}

/** The shades of the Home mockups. */
public object ArtShades {
    /** Under the status bar on a phone hero: 62 % fading to clear by 15 % of the height. */
    public val PhoneTop: List<ShadeStop> = listOf(ShadeStop(0f, 0.62f), ShadeStop(0.15f, 0f), ShadeStop(1f, 0f))

    /** Behind the phone hero's text: clear by 60 % up, 70 % at 32 %, opaque at the bottom edge. */
    public val PhoneBottom: List<ShadeStop> =
        listOf(ShadeStop(0f, 1f), ShadeStop(0.02f, 1f), ShadeStop(0.32f, 0.7f), ShadeStop(0.6f, 0f), ShadeStop(1f, 0f))

    /** Behind the TV hero's text, on the left: opaque at the edge, 82 % at 30 %, clear by 62 % across. */
    public val TvLeft: List<ShadeStop> =
        listOf(ShadeStop(0f, 1f), ShadeStop(0.3f, 0.82f), ShadeStop(0.62f, 0f), ShadeStop(1f, 0f))

    /** Under the TV's peeking row: opaque at the bottom edge, 60 % at 24 %, clear by 46 %. */
    public val TvBottom: List<ShadeStop> =
        listOf(ShadeStop(0f, 1f), ShadeStop(0.24f, 0.6f), ShadeStop(0.46f, 0f), ShadeStop(1f, 0f))

    /** Where a phone hero's picture goes out of focus behind its text: soft at the bottom, sharp by 55 % up. */
    public val PhoneSoft: SoftFocus =
        SoftFocus(
            ShadeEdge.Bottom,
            listOf(ShadeStop(0f, 1f), ShadeStop(0.3f, 1f), ShadeStop(0.55f, 0f), ShadeStop(1f, 0f)),
        )

    /** Where a TV hero's picture goes out of focus behind its text: soft on the left, sharp by 55 % across. */
    public val TvSoft: SoftFocus =
        SoftFocus(
            ShadeEdge.Left,
            listOf(ShadeStop(0f, 1f), ShadeStop(0.3f, 0.9f), ShadeStop(0.55f, 0f), ShadeStop(1f, 0f)),
        )

    /** Under the TV's top bar. */
    public val TvTop: List<ShadeStop> = listOf(ShadeStop(0f, 0.6f), ShadeStop(0.2f, 0f), ShadeStop(1f, 0f))

    /** Under a tile's name (`.tile::after`): 78 % at the bottom edge, 10 % from 70 % up. */
    public val Tile: List<ShadeStop> = listOf(ShadeStop(0f, 0.78f), ShadeStop(0.7f, 0.1f), ShadeStop(1f, 0.1f))
}
