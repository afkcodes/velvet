package codes.afk.velvet.core.designsystem.phone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.motion.PressScale
import codes.afk.velvet.core.designsystem.theme.VelvetColorScheme
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

// Hanji's chip (`.hj-chip`, an assist chip's glyph `.hj-chip.assist .ic`): a pill 32 tall, 13 dp in (11 before a
// glyph), a 16 dp glyph 6 dp before its label; the first surface under a hairline.
private val ChipHeight = 32.dp
private val ChipSide = 13.dp
private val ChipGlyphStart = 11.dp
private val ChipGap = 6.dp
private val ChipGlyph = 16.dp
private val Hairline = 1.dp

/**
 * A chip (Hanji's assist chip, `.hj-chip.assist`): [text] in the ink, after an optional [icon] in the dim ink, on the
 * first surface under a hairline. A recent search, a title to try instead. It goes down a little when pressed and takes
 * a finger over 48 dp however small it is drawn; [onLongClick] is what holding it does, if anything.
 */
@Composable
public fun Chip(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: VelvetGlyph? = null,
    onLongClick: (() -> Unit)? = null,
) {
    ChipBody(text, icon, modifier.pressable(onClick, scale = PressScale.TAB, onLongClick = onLongClick).touchTarget())
}

/** A chip that only says something (what an add-on provides): [Chip]'s look, with nothing to press. */
@Composable
public fun ChipLabel(text: String, modifier: Modifier = Modifier, icon: VelvetGlyph? = null) {
    ChipBody(text, icon, modifier)
}

@Composable
private fun ChipBody(text: String, icon: VelvetGlyph?, modifier: Modifier = Modifier) {
    val colors = VelvetTheme.colors
    Row(
        modifier
            .height(ChipHeight)
            .chipFill(colors)
            .padding(start = if (icon != null) ChipGlyphStart else ChipSide, end = ChipSide),
        horizontalArrangement = Arrangement.spacedBy(ChipGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) VelvetIcon(icon, null, Modifier.size(ChipGlyph), tint = colors.fgDim)
        BasicText(text, style = VelvetTheme.type.segment, color = { colors.fg }, maxLines = 1)
    }
}

private fun Modifier.chipFill(colors: VelvetColorScheme): Modifier = drawWithCache {
    val corner = CornerRadius(size.height / 2f)
    val half = Hairline.toPx() / 2f
    val stroke = Stroke(Hairline.toPx())
    onDrawBehind {
        drawRoundRect(colors.surface, cornerRadius = corner)
        drawRoundRect(
            colors.line,
            topLeft = Offset(half, half),
            size = Size(size.width - 2 * half, size.height - 2 * half),
            cornerRadius = CornerRadius(corner.x - half),
            style = stroke,
        )
    }
}
