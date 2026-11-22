package codes.afk.velvet.core.designsystem.focus

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.TitleTint
import codes.afk.velvet.core.designsystem.theme.VelvetMotion
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import kotlin.math.abs

/** The tinted shadow under the focused card: `0 44px 80px -30px`, the title tint mixed 55% with black. */
private val LoupeShadow = SoftShadow(offsetX = 0.dp, offsetY = 22.dp, blur = 40.dp, spread = (-15).dp)
private const val SHADOW_TINT_SHARE = 0.55f
private val LoupeDim = DimLevels(brightness = LoupeProfile.BEYOND_BRIGHTNESS)
private val CardRadius = 12.dp

/**
 * Loupe for one card. In a row, everything it draws is a function of the row's [RowFocus] (where the loupe is and how
 * present it is) and the card's own index, read in layer and draw lambdas; so the whole row moves on the row's one
 * glide and no card runs an animation of its own. A card outside a row (a grid cell) has only itself: it grows when it
 * is focused.
 */
@Stable
internal class LoupeCardEffect(
    private val kind: CardKind,
    private val slot: CardSlot,
    private val tint: State<TitleTint>,
) : CardFocusEffect {
    private val row = slot.place?.row
    private val index = slot.place?.index ?: 0

    /** Stands in for the row's presence on a card that has no row. */
    private val solo = Animatable(0f)

    private fun offset(): Float = if (row == null) 0f else index - row.position

    private fun weight(): Float = row?.presence ?: solo.value

    /** 1 for the focused card, falling to 0 a place away. */
    private fun focusness(): Float = (1f - abs(offset())).coerceAtLeast(0f)

    override val lift: Modifier =
        Modifier.layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                layout(placeable.width, placeable.height) {
                    placeable.place(0, 0, zIndex = if (slot.focused.value) 1f else 0f)
                }
            }
            .graphicsLayer { translationX = LoupeProfile.displacement(offset()) * density * weight() + leanRight() }

    /**
     * How far, in pixels, the whole row is moved right so that its first card stays inside the row's edge padding (the
     * overscan margin). Room opened to the left of the focused card, and the growth of the first card itself, would
     * push it past the edge, so the room opens to the right instead. As the row scrolls the first card away this fades
     * out, and a card a whole place off the start has nothing to keep.
     */
    private fun GraphicsLayerScope.leanRight(): Float {
        if (row == null) return 0f
        val distance = row.position
        val pushedLeft = -LoupeProfile.displacement(-distance) * density * row.presence
        val grown = LoupeProfile.growth(distance) * kind.focusGain * row.presence * size.width
        val pivotLeft = 0.5f * (1f - (1f - distance).coerceAtLeast(0f) * row.pin)
        val scrolledAway = (row.scrollOffset / row.extent).coerceIn(0f, 1f)
        return (pushedLeft + grown * pivotLeft) * (1f - scrolledAway)
    }

    override val frame: Modifier =
        Modifier.graphicsLayer {
                val grown = 1f + LoupeProfile.growth(abs(offset())) * kind.focusGain * weight()
                scaleX = grown
                scaleY = grown
                // The card pinned to the row's start grows to the right; a card on its way to or from being pinned
                // slides between that and growing from its middle, so it never jumps.
                val pinned = if (row == null) 0f else focusness() * row.pin
                transformOrigin = TransformOrigin(pivotFractionX = 0.5f * (1f - pinned), pivotFractionY = 0.5f)
                clip = false
            }
            .drawBehind {
                val strength = focusness() * weight()
                if (strength > 0f) {
                    with(LoupeShadow) { drawShadow(tint.value.tint, SHADOW_TINT_SHARE, strength, CardRadius) }
                }
            }

    override val surface: Modifier = Modifier.graphicsLayer {
        shape = VelvetShapes.card
        clip = true
        colorFilter = LoupeDim.filter(dimLevel())
    }

    override val label: Modifier = Modifier

    override val logo: Modifier = Modifier

    /** Cards beyond the neighbours dim while the screen has a focused card; a row nobody is in dims entirely. */
    private fun dimLevel(): Float {
        if (row == null) return 0f
        val farness = LoupeProfile.farness(abs(offset()))
        return row.dim * (farness + (1f - farness) * (1f - row.presence))
    }

    /** For a card with no row: grows and shrinks as it gains and loses focus, on the standard curve. */
    suspend fun followAlone() {
        snapshotFlow { slot.focused.value }
            .collect { focused ->
                solo.animateTo(
                    if (focused) 1f else 0f,
                    tween(VelvetMotion.ScrollMillis, easing = VelvetMotion.standardEasing),
                )
            }
    }
}
