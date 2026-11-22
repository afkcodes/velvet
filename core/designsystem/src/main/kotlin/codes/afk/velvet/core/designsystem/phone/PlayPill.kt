package codes.afk.velvet.core.designsystem.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.focus.SoftShadow
import codes.afk.velvet.core.designsystem.icon.RemixIcon
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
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

/**
 * The hero's one white button: the play glyph (always solid) and [text] ("Play", "Resume") in a Bone pill 48 dp tall
 * and at least 156 wide, 16 bold near-black, over a soft shadow (`0 8 22 -8` black at 45 %). It sinks to 95 % under the
 * finger.
 */
@Composable
public fun PlayPill(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interactions = remember { MutableInteractionSource() }
    val scale = rememberPressScale(interactions, PressScales.PILL, PressScales.MILLIS)
    val shadow = remember { SoftShadow(0.dp, 8.dp, 22.dp, (-8).dp) }
    Row(
        modifier
            .pressScale(scale)
            .drawBehind { with(shadow) { drawShadow(SHADOW_ALPHA, PillHeight / 2) } }
            .background(VelvetColors.action, VelvetShapes.pill)
            .tappable(interactions, onClick)
            .height(PillHeight)
            .defaultMinSize(minWidth = PillMinWidth)
            .padding(start = PillStart, end = PillEnd),
        horizontalArrangement = Arrangement.spacedBy(PillGap, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VelvetIcon(
            RemixIcon.Play,
            contentDescription = null,
            modifier =
                Modifier.layout { measurable, constraints ->
                        val glyph = measurable.measure(constraints)
                        val pull = GlyphPull.roundToPx()
                        layout(glyph.width - pull, glyph.height) { glyph.place(-pull, 0) }
                    }
                    .size(PillGlyph),
            tint = VelvetColors.onAction,
        )
        BasicText(text, style = VelvetTheme.typography.button, color = { VelvetColors.onAction })
    }
}
