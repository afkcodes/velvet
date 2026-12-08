package codes.afk.velvet.core.designsystem.phone

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.motion.Css
import codes.afk.velvet.core.designsystem.motion.PressScale
import codes.afk.velvet.core.designsystem.theme.LocalVelvetColors
import kotlinx.coroutines.launch

/**
 * Uta's row wash: the paper's ink at .07, in over 50 ms and out over 320 ms, 2 dp inside the row's height, radius 10. A
 * row that is its part of a card takes Hanji's pressed tint instead, the ink at .06 over all of its part
 * (`.hj-swipe-actions-content:active`, `.hj-menu-item[data-highlighted]`), on the same clock.
 */
internal object RowWash {
    const val INK_ALPHA: Float = .07f
    const val CARD_INK_ALPHA: Float = .06f
    val InsetY: Dp = 2.dp
    val OutsetX: Dp = 8.dp
    val Radius: Dp = 10.dp
    const val IN_MS: Int = 50
    const val OUT_MS: Int = 320
}

/**
 * A row pressed: it does not move, it washes (Uta's `rowPress`). The wash stands [RowWash.OutsetX] past the row's
 * content on each side ([contentInset] in from the box's sides), so a row inside a card washes inside the card's edge
 * when [contentInset] is its padding. Like [pressable] it costs nothing until pressed.
 *
 * @param source where the press is reported, when something else in the row moves with it (a switch's thumb).
 * @param place the row's part of a grouped card ([GroupRow]): then all of that part takes Hanji's pressed tint, in the
 *   card's corners, and [contentInset] is not read.
 */
@Composable
public fun Modifier.rowPress(
    onClick: () -> Unit,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    role: Role = Role.Button,
    contentDescription: String? = null,
    contentInset: Dp = 0.dp,
    source: PressSource? = null,
    place: GroupPlace? = null,
): Modifier {
    val press = source ?: remember { PressSource() }
    return this.pressable(
            onClick = onClick,
            scale = PressScale.NONE,
            enabled = enabled,
            onLongClick = onLongClick,
            role = role,
            contentDescription = contentDescription,
            source = press,
        )
        .then(RowWashElement(press, contentInset, place))
}

private data class RowWashElement(
    private val source: PressSource,
    private val contentInset: Dp,
    private val place: GroupPlace?,
) : ModifierNodeElement<RowWashNode>() {
    override fun create() = RowWashNode(source, contentInset, place)

    override fun update(node: RowWashNode) = node.update(source, contentInset, place)

    override fun InspectorInfo.inspectableProperties() {
        name = "rowWash"
    }
}

internal class RowWashNode(
    private var source: PressSource,
    private var contentInset: Dp,
    private var place: GroupPlace?,
) : Modifier.Node(), DrawModifierNode, CompositionLocalConsumerModifierNode {

    private var wash: Animatable<Float, *>? by mutableStateOf(null)

    override fun onAttach() {
        source.wash = this
    }

    override fun onDetach() {
        if (source.wash === this) source.wash = null
        wash = null
    }

    /** A recycled row starts dry, as a new one does. */
    override fun onReset() {
        wash = null
    }

    fun update(source: PressSource, contentInset: Dp, place: GroupPlace?) {
        if (source !== this.source) {
            if (this.source.wash === this) this.source.wash = null
            this.source = source
            if (isAttached) source.wash = this
        }
        this.contentInset = contentInset
        this.place = place
    }

    fun press(down: Boolean) {
        if (!isAttached) return
        val value = wash ?: Animatable(0f).also { wash = it }
        coroutineScope.launch {
            value.animateTo(if (down) 1f else 0f, tween(if (down) RowWash.IN_MS else RowWash.OUT_MS, easing = Css.Ease))
        }
    }

    override fun ContentDrawScope.draw() {
        val alpha = wash?.value ?: 0f
        val place = place
        if (alpha > 0f && place != null) {
            drawCardPart(currentValueOf(LocalVelvetColors).fg, place, alpha * RowWash.CARD_INK_ALPHA)
        } else if (alpha > 0f) {
            val outset = contentInset.toPx() - RowWash.OutsetX.toPx()
            val inset = RowWash.InsetY.toPx()
            drawRoundRect(
                color = currentValueOf(LocalVelvetColors).fg,
                topLeft = Offset(outset, inset),
                size = Size(size.width - outset * 2f, size.height - inset * 2f),
                cornerRadius = CornerRadius(RowWash.Radius.toPx()),
                alpha = alpha * RowWash.INK_ALPHA,
            )
        }
        drawContent()
    }
}
