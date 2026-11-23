package codes.afk.velvet.core.designsystem.phone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.frost.frostGlass
import codes.afk.velvet.core.designsystem.icon.RemixIcon
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.motion.Css
import codes.afk.velvet.core.designsystem.motion.rememberEased
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

// `.chip`: a capsule of frost 36 tall, 11 dp before a 17 dp glyph at 52 %, 7 dp to its label, 14 dp after it.
private val ChipHeight = 36.dp
private val ChipStart = 11.dp
private val ChipEnd = 14.dp
private val ChipGap = 7.dp
private val ChipGlyph = 17.dp

// `.gives span`: the same, smaller and not tappable: 30 tall, 9 and 12 dp in, a 16 dp glyph, 6 dp to the label.
private val TagHeight = 30.dp
private val TagStart = 9.dp
private val TagEnd = 12.dp
private val TagGap = 6.dp
private val TagGlyph = 16.dp

// `.chiprow button`: 36 tall, 15 dp each side.
private val ChoicePadding = 15.dp

/** Uta's pill: its fill comes in over 220 ms and its ink turns over 250 ms. */
private const val FILL_MS = 220
private const val INK_MS = 250

/**
 * A chip of frost (`.chip`): a line [icon] at 52 % and [text] in the chrome's Bone, over [backdrop]. A recent search,
 * an alternative to try. It goes down to 90 % when pressed; [onLongClick] is what holding it does, if anything.
 */
@Composable
public fun GlassChip(
    text: String,
    icon: RemixIcon,
    onClick: () -> Unit,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
) {
    Row(
        modifier
            .pressable(onClick, onLongClick = onLongClick)
            .height(ChipHeight)
            .frostGlass(backdrop)
            .padding(start = ChipStart, end = ChipEnd),
        horizontalArrangement = Arrangement.spacedBy(ChipGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VelvetIcon(icon, null, Modifier.size(ChipGlyph), tint = VelvetColors.chrome2)
        BasicText(text, style = VelvetTheme.typography.chipLabel, maxLines = 1)
    }
}

/** A small tag of frost that only says something (`.gives span`): what an add-on provides. */
@Composable
public fun GlassTag(text: String, icon: RemixIcon, backdrop: Backdrop?, modifier: Modifier = Modifier) {
    Row(
        modifier.height(TagHeight).frostGlass(backdrop).padding(start = TagStart, end = TagEnd),
        horizontalArrangement = Arrangement.spacedBy(TagGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VelvetIcon(icon, null, Modifier.size(TagGlyph), tint = VelvetColors.chrome2)
        BasicText(text, style = VelvetTheme.typography.tagLabel, maxLines = 1)
    }
}

/**
 * One choice of a row of them (`.chiprow button`, a catalog's genres): a capsule of frost at rest, Bone with near-black
 * semibold words when [selected]. As Uta's pills, the chosen one's Bone slides over from the one it left on
 * `Feels.Snap` (with a [fill] shared by the row) and fades in over 220 ms while its ink turns over 250 ms. It goes down
 * to 90 % when pressed.
 */
@Composable
public fun ChoiceChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    fill: PillFill? = null,
) {
    val slide = remember { PillSlide() }
    val fillAlpha = rememberEased(if (selected) 1f else 0f, FILL_MS, Css.Ease)
    val ink = rememberEased(if (selected) 1f else 0f, INK_MS, Css.Ease)
    LaunchedEffect(selected) { if (selected) slide.arrive(fill) }
    // The frost goes at once, and the Bone comes over where it was.
    val ground = if (selected) Modifier else Modifier.frostGlass(backdrop)
    val label = VelvetTheme.typography.chipLabel
    val style = if (selected) label.copy(fontWeight = FontWeight.SemiBold) else label
    Row(
        modifier
            .pressable(onClick, role = Role.Tab)
            .semantics { this.selected = selected }
            .onPlaced { slide.own = it }
            .height(ChipHeight)
            .then(ground)
            .drawBehind {
                val alpha = fillAlpha.value
                if (alpha > 0f) {
                    val t = slide.value
                    drawRoundRect(
                        VelvetColors.action,
                        topLeft = Offset(slide.fromX * (1f - t), 0f),
                        size = Size(size.width * (slide.fromWidth + (1f - slide.fromWidth) * t), size.height),
                        cornerRadius = CornerRadius(size.height / 2f),
                        alpha = alpha,
                    )
                }
            }
            .padding(horizontal = ChoicePadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            text,
            style = style,
            color = { lerp(VelvetColors.chrome, VelvetColors.onAction, ink.value) },
            maxLines = 1,
        )
    }
}
