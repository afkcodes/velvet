package codes.afk.velvet.core.designsystem.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.focus.SoftShadow
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.frost.frostGlass
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.motion.PressScale
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

private val PillGap = 8.dp
private val PillGlyph = 20.dp
private const val SHADOW_ALPHA = .45f

/** What the white pill's countdown lays over its left part: near-black at 12 %. */
private val CountdownFill = VelvetColors.onAction.copy(alpha = .12f)

/**
 * A moment's white pill ("Resume from 18:12", "Play this one", "Play in 8"): Bone, near-black words and [icon] (always
 * its fill, as the player's affirmative actions), over the soft shadow of the hero's Play (`0 8 22 -8` black at 45 %).
 * It goes down to 91 % under the finger with Uta's haptic, as a play button does. [filled] is read while drawing: the
 * share of it (0 to 1) a countdown has filled from the left.
 */
@Composable
public fun LightPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: VelvetGlyph? = null,
    size: PillSize = PillSize.Large,
    filled: (() -> Float)? = null,
) {
    val shadow = remember { SoftShadow(0.dp, 8.dp, 22.dp, (-8).dp) }
    val corner = size.height / 2
    Row(
        modifier
            .pressable(onClick, scale = PressScale.PLAY, haptic = true)
            .touchTarget(size.alignment)
            .drawBehind { with(shadow) { drawShadow(SHADOW_ALPHA, corner) } }
            .clip(VelvetShapes.pill)
            .background(VelvetColors.action)
            .then(if (filled != null) Modifier.countdown(filled) else Modifier)
            .height(size.height)
            .padding(horizontal = size.side),
        horizontalArrangement = Arrangement.spacedBy(PillGap, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon?.let { VelvetIcon(it, null, Modifier.size(PillGlyph), active = true, tint = VelvetColors.onAction) }
        BasicText(text, style = size.style(), color = { VelvetColors.onAction }, maxLines = 1)
    }
}

/**
 * A moment's glass pill ("Start over", "Choose another", "Watch credits"): frost over [backdrop], the chrome's ink, its
 * [icon] the line at rest and the fill under the finger. It goes down to 90 %, as Uta's controls do.
 */
@Composable
public fun FrostPill(
    text: String,
    onClick: () -> Unit,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    icon: VelvetGlyph? = null,
    size: PillSize = PillSize.Large,
) {
    val source = remember { PressSource() }
    val pressed = rememberPressed(source)
    Row(
        modifier
            .pressable(onClick, source = source)
            .touchTarget(size.alignment)
            .frostGlass(backdrop)
            .height(size.height)
            .padding(horizontal = size.side),
        horizontalArrangement = Arrangement.spacedBy(PillGap, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon?.let {
            VelvetIcon(it, null, Modifier.size(PillGlyph), active = pressed.value, tint = VelvetColors.chrome)
        }
        BasicText(text, style = size.style(), maxLines = 1)
    }
}

@Composable
private fun PillSize.style() =
    when (this) {
        PillSize.Large -> VelvetTheme.typography.player.pill
        PillSize.Small -> VelvetTheme.typography.player.pillSmall
    }

/** The countdown's fill over the left [filled] of the pill, under its words. */
private fun Modifier.countdown(filled: () -> Float): Modifier = drawWithContent {
    drawRect(CountdownFill, size = Size(size.width * filled().coerceIn(0f, 1f), size.height))
    drawContent()
}
