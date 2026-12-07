package codes.afk.velvet.core.designsystem.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import codes.afk.velvet.core.designsystem.component.Spinner
import codes.afk.velvet.core.designsystem.focus.SoftShadow
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.frost.frostGlass
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.motion.PressScale
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

private val PillHeight = 48.dp
private val PillMinWidth = 156.dp
private val PillStart = 22.dp
private val PillEnd = 26.dp
private val PillGap = 8.dp
private val PillGlyph = 22.dp

/** The play triangle sits 2 dp into its own box's left margin, so the glyph and the word look centred together. */
private val GlyphPull = 2.dp
private const val SHADOW_ALPHA = .45f

/** The spinner stands for the 22 dp glyph at 18: the glyph's triangle is drawn inside its box with that margin. */
private val SpinnerInset = 2.dp

/**
 * Where the white button would be when there is nothing to start: the same pill in frost, quiet ([text] in the chrome
 * at 52 %), taking no press. [backdrop] is what it frosts.
 */
@Composable
public fun QuietPill(text: String, backdrop: Backdrop?, modifier: Modifier = Modifier) {
    Box(
        modifier
            .height(PillHeight)
            .defaultMinSize(minWidth = PillMinWidth)
            .frostGlass(backdrop)
            .padding(horizontal = PillEnd),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(text, style = VelvetTheme.typography.button, color = { VelvetColors.chrome2 })
    }
}

/**
 * How big a [PlayPill] is: [Hero] (`.pillplay`: 48 tall, at least 156 wide, 22 and 26 dp in, a 22 dp glyph, 16 bold),
 * [Result] (`.topres .pillplay`: 42 tall, 16 and 20 dp in, a 20 dp glyph, 15 bold) and [Wide] (`.cta2 .pillplay`: a
 * sheet's one action, 52 tall and as wide as it is laid out, otherwise the hero's).
 */
public enum class PlayPillSize(
    internal val height: Dp,
    internal val minWidth: Dp,
    internal val start: Dp,
    internal val end: Dp,
    internal val glyph: Dp,
    internal val fontSize: TextUnit,
) {
    Hero(48.dp, 156.dp, 22.dp, 26.dp, 22.dp, 16.sp),
    Result(42.dp, 0.dp, 16.dp, 20.dp, 20.dp, 15.sp),
    Wide(52.dp, 0.dp, 22.dp, 26.dp, 22.dp, 16.sp),
}

/**
 * The one white button: the play glyph (always solid) and [text] ("Play", "Resume") in a Bone pill as big as [size],
 * bold near-black, over a soft shadow (`0 8 22 -8` black at 45 %). It goes down to 91 % under the finger, as Uta's play
 * button does, with Uta's haptic for an affirmative action. While [busy] (a release is being looked for) the glyph is
 * Uta's spinner and the pill keeps its size and takes no press. A sheet's one action takes another [icon] ("Save
 * backup"), drawn whole as Play is.
 */
@Composable
public fun PlayPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    busy: Boolean = false,
    size: PlayPillSize = PlayPillSize.Hero,
    icon: VelvetGlyph = VelvetGlyph.Play,
) {
    val shadow = remember { SoftShadow(0.dp, 8.dp, 22.dp, (-8).dp) }
    Row(
        modifier
            .pressable(onClick, scale = PressScale.PLAY, haptic = true, enabled = !busy)
            .drawBehind { with(shadow) { drawShadow(SHADOW_ALPHA, size.height / 2) } }
            .background(VelvetColors.action, VelvetShapes.pill)
            .height(size.height)
            .defaultMinSize(minWidth = size.minWidth)
            .padding(start = size.start, end = size.end),
        horizontalArrangement = Arrangement.spacedBy(PillGap, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Only the play triangle leans right in its box; any other glyph stands as drawn.
        val pullBy = if (icon == VelvetGlyph.Play) GlyphPull else 0.dp
        val glyph =
            Modifier.layout { measurable, constraints ->
                    val placed = measurable.measure(constraints)
                    val pull = pullBy.roundToPx()
                    layout(placed.width - pull, placed.height) { placed.place(-pull, 0) }
                }
                .size(size.glyph)
        if (busy) {
            Spinner(glyph.padding(SpinnerInset), size = size.glyph - SpinnerInset * 2, color = VelvetColors.onAction)
        } else {
            VelvetIcon(icon, contentDescription = null, modifier = glyph, active = true, tint = VelvetColors.onAction)
        }
        BasicText(
            text,
            style = VelvetTheme.typography.button.copy(fontSize = size.fontSize),
            color = { VelvetColors.onAction },
        )
    }
}

// `.cta .pillplay`: 52 tall, the page's width, 16.5 bold.
private val ActionHeight = 52.dp
private val ActionFont = 16.5.sp

/**
 * A page's one way on, at its foot (`.cta`, Setup's Continue): [text] in a Bone pill 52 tall as wide as it is given,
 * over the Play pill's soft shadow. It goes down as Play does, without its haptic.
 */
@Composable
public fun ActionPill(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shadow = remember { SoftShadow(0.dp, 8.dp, 22.dp, (-8).dp) }
    Box(
        modifier
            .pressable(onClick, scale = PressScale.PLAY)
            .drawBehind { with(shadow) { drawShadow(SHADOW_ALPHA, ActionHeight / 2) } }
            .background(VelvetColors.action, VelvetShapes.pill)
            .height(ActionHeight),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text,
            style = VelvetTheme.typography.button.copy(fontSize = ActionFont),
            color = { VelvetColors.onAction },
        )
    }
}
