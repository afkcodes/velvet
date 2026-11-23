package codes.afk.velvet.core.designsystem.phone

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import codes.afk.velvet.core.designsystem.motion.PressScale
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow

/**
 * Every tappable surface on the phone (Uta's `Pressable`, ADR 0016).
 *
 * The press feedback is scale alone, and **there is no ripple**: `indication` is null and stays null. One 0-to-1 value
 * goes down from the moment the finger lands, in [PressScale.DOWN_MS] on `Css.EaseOut`, and comes back on
 * `Feels.Press`, overshoot and all, so a press released mid-flight reverses instead of snapping. It is read inside a
 * layer's block, in the draw phase: nothing recomposes while a press moves. A surface at rest carries no animation,
 * coroutine or layer.
 *
 * @param scale how far it goes ([PressScale]): a card goes less than a button, a row not at all (see [rowPress]).
 * @param haptic only for the primary affirmative actions (Play, My List), never on navigation or a row.
 * @param contentDescription what a screen reader calls it; it replaces the words inside when read out.
 */
@Composable
public fun Pressable(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    scale: Float = PressScale.CONTROL,
    haptic: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    role: Role = Role.Button,
    contentDescription: String? = null,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier.pressable(
            onClick = onClick,
            scale = scale,
            haptic = haptic,
            onLongClick = onLongClick,
            role = role,
            contentDescription = contentDescription,
        ),
        contentAlignment = contentAlignment,
        content = content,
    )
}

/**
 * [Pressable] as a modifier, for a layout that is itself the tappable surface.
 *
 * @param contentDescription what a screen reader calls it; it replaces the words inside when read out.
 * @param clickLabel what a screen reader says the tap does, for a surface whose own words stay its name.
 * @param source where the press is reported, when something else has to know: a glyph that fills under the finger, a
 *   switch whose thumb widens as its row is pressed.
 */
@Composable
public fun Modifier.pressable(
    onClick: () -> Unit,
    scale: Float = PressScale.CONTROL,
    haptic: Boolean = false,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    role: Role = Role.Button,
    contentDescription: String? = null,
    clickLabel: String? = null,
    source: PressSource? = null,
): Modifier {
    val press = source ?: remember { PressSource() }
    val click =
        if (haptic) {
            val feedback = LocalHapticFeedback.current
            remember(feedback, onClick) {
                {
                    feedback.performHapticFeedback(HapticFeedbackType.LongPress)
                    onClick()
                }
            }
        } else {
            onClick
        }
    return this.combinedClickable(
            interactionSource = press,
            indication = null,
            enabled = enabled,
            role = role,
            onClickLabel = clickLabel ?: contentDescription,
            onLongClick = onLongClick,
            // The platform buzzes on every long press by default; haptics here are Play and My List and nothing else.
            hapticFeedbackEnabled = false,
            onClick = click,
        )
        // Inside the click handling, so it sees a finger land before that takes it.
        .then(PressLayerElement(press, scale, contentDescription, followsFinger = enabled))
}

/**
 * Where the click handling says a press began or ended. It is the surface's interaction source, so `combinedClickable`
 * hands it every interaction as it happens; the press ones go straight to the layer, with no flow and nothing
 * collecting one. The flow the interface promises is made only if something asks for it.
 */
@Stable
public class PressSource : MutableInteractionSource {

    private var flow: MutableSharedFlow<Interaction>? = null

    /** The layer this source's presses animate, while it is attached. */
    internal var layer: PressLayerNode? = null

    /** The row's wash, while a row is what this source's presses belong to. */
    internal var wash: RowWashNode? = null

    /** Told as a press begins and ends: what else moves with it (a glyph's fill, a switch's thumb). */
    public var onPress: ((Boolean) -> Unit)? = null

    override val interactions: Flow<Interaction>
        get() =
            flow
                ?: MutableSharedFlow<Interaction>(
                        extraBufferCapacity = INTERACTION_BUFFER,
                        onBufferOverflow = BufferOverflow.DROP_OLDEST,
                    )
                    .also { flow = it }

    override suspend fun emit(interaction: Interaction) {
        report(interaction)
        flow?.emit(interaction)
    }

    override fun tryEmit(interaction: Interaction): Boolean {
        report(interaction)
        return flow?.tryEmit(interaction) ?: true
    }

    private fun report(interaction: Interaction) {
        when (interaction) {
            is PressInteraction.Press -> pressed(true)
            is PressInteraction.Release,
            is PressInteraction.Cancel -> pressed(false)
        }
    }

    internal fun pressed(down: Boolean) {
        layer?.press(down)
        wash?.press(down)
        onPress?.invoke(down)
    }

    private companion object {
        /** The buffer `MutableInteractionSource()` itself keeps. */
        const val INTERACTION_BUFFER = 16
    }
}

/**
 * Whether [source] is pressed, as state the click handling sets: for a glyph that is the fill while it is under the
 * finger (ADR 0015). Read it where the glyph is drawn, so only the glyph recomposes.
 */
@Composable
public fun rememberPressed(source: PressSource): State<Boolean> {
    val pressed = remember(source) { mutableStateOf(false) }
    DisposableEffect(source) {
        source.onPress = { pressed.value = it }
        onDispose { source.onPress = null }
    }
    return pressed
}
