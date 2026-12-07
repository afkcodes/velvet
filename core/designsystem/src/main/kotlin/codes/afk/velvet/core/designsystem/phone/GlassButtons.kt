package codes.afk.velvet.core.designsystem.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.frost.frostGlass
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.motion.PressScale
import codes.afk.velvet.core.designsystem.motion.popOnChange
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

private val CircleSize = 48.dp
private val CircleGlyph = 22.dp
private val CapsuleSize = 44.dp
private val CapsuleInset = 2.dp

/** The least square a finger is given (ENGINEERING_STANDARDS): a button drawn smaller still answers in this much. */
public val MinimumTouchTarget: Dp = 48.dp

/** The capsule takes touches 2 dp past its edge all round, so its target is 48 dp. */
private val CapsuleTarget = MinimumTouchTarget
private val CapsuleGlyph = 21.dp

/** Uta's like pops from .6 of its size. */
private const val LIKE_POP_FROM = .6f

/**
 * A round button of frost over artwork (48 dp, the hero's Info and My List): its [icon] in the chrome's Bone, the line
 * at rest and the fill while [active] (a saved title) or under the finger. It goes down to 90 % when pressed, as Uta's
 * controls do, or to [scale] (a play button's 91 %). [backdrop] is what it frosts; [tracks] is read while drawing, for
 * a button that moves across it (a pager's page). [contentDescription] says what it does: there is no visible label.
 * [popKey] pops the glyph from .6 on `Feels.Press` each time it changes, never at first: Uta's like, for My List.
 * [haptic] for the affirmative actions. [diameter] is 48 on a hero, 44 in a top row (a title page's Back and ⋯), and
 * the player's mock has its own (40 in its top row, 56 for the jumps), each with its [glyph]. [content] stands in for
 * [touchTarget] is the square that answers a finger and that the button takes in a layout, the circle centred in it. It
 * is never under [MinimumTouchTarget], so a circle drawn smaller (a 44 dp top bar's, a 40 dp player's) takes the margin
 * this adds (2 dp each side of a 44 dp circle) and its parent gives it out of its own gaps and padding: the drawing
 * stays where the mock puts it. [content] stands in for the glyph where something else fills the circle (the player's
 * play button, which shows the buffer's ring).
 */
@Composable
public fun GlassCircleButton(
    icon: VelvetGlyph,
    contentDescription: String,
    onClick: () -> Unit,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    tracks: (() -> Unit)? = null,
    popKey: Any? = null,
    haptic: Boolean = false,
    diameter: Dp = CircleSize,
    glyph: Dp = CircleGlyph,
    touchTarget: Dp = maxOf(diameter, MinimumTouchTarget),
    scale: Float = PressScale.CONTROL,
    content: (@Composable BoxScope.() -> Unit)? = null,
) {
    val source = remember { PressSource() }
    val pressed = rememberPressed(source)
    Box(
        modifier
            .pressable(onClick, scale, haptic, contentDescription = contentDescription, source = source)
            .size(touchTarget),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(diameter).frostGlass(backdrop, tracks = tracks), contentAlignment = Alignment.Center) {
            if (content != null) {
                content()
            } else {
                VelvetIcon(
                    icon,
                    null,
                    Modifier.size(glyph).popOnChange(popKey, LIKE_POP_FROM),
                    tint = VelvetColors.chrome,
                    active = active || pressed.value,
                )
            }
        }
    }
}

/**
 * A button in a small capsule of frost (44 dp, padding 2), the top row's Settings: a 40 dp circle whose [icon] is Bone,
 * the line at rest and the fill under the finger, when the circle also lights with the chrome's 10 %. It goes down to
 * 90 % when pressed. It is laid out 48 dp square, the capsule centred in it, so the whole of a thumb's target answers;
 * place it 2 dp further out than the capsule should stand.
 */
@Composable
public fun GlassCapsuleButton(
    icon: VelvetGlyph,
    contentDescription: String,
    onClick: () -> Unit,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
) {
    val source = remember { PressSource() }
    val pressed = rememberPressed(source)
    Box(
        modifier.size(CapsuleTarget).pressable(onClick, contentDescription = contentDescription, source = source),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(CapsuleSize)
                .frostGlass(backdrop)
                .padding(CapsuleInset)
                .background(if (pressed.value) VelvetColors.chromeOn else Color.Transparent, VelvetShapes.circle),
            contentAlignment = Alignment.Center,
        ) {
            VelvetIcon(icon, null, Modifier.size(CapsuleGlyph), tint = VelvetColors.fg, active = pressed.value)
        }
    }
}

// `.pill2`: a pill of frost 46 tall, 22 dp each side, a 20 dp glyph 8 dp before 15 semibold words.
private val GlassPillHeight = 46.dp
private val GlassPillPadding = 22.dp
private val GlassPillGap = 8.dp
private val GlassPillGlyph = 20.dp

/**
 * A pill of frost with an [icon] and [text] (`.pill2`): the one way on from a page's message ("Try again"). The glyph
 * is the line at rest and the fill under the finger; it goes down to 90 % when pressed.
 */
@Composable
public fun GlassPillButton(
    text: String,
    icon: VelvetGlyph,
    onClick: () -> Unit,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
) {
    val source = remember { PressSource() }
    val pressed = rememberPressed(source)
    // Laid out 48 tall for the thumb, the 46 dp pill centred in it.
    Box(modifier.pressable(onClick, source = source).height(CircleSize), contentAlignment = Alignment.Center) {
        Row(
            Modifier.height(GlassPillHeight).frostGlass(backdrop).padding(horizontal = GlassPillPadding),
            horizontalArrangement = Arrangement.spacedBy(GlassPillGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VelvetIcon(icon, null, Modifier.size(GlassPillGlyph), tint = VelvetColors.chrome, active = pressed.value)
            BasicText(text, style = VelvetTheme.typography.glassPill)
        }
    }
}

// `.badge2`: a circle of frost 64 across with a 28 dp glyph.
private val BadgeSize = 64.dp
private val BadgeGlyph = 28.dp

/** A circle of frost that shows what a page's message is about (`.badge2`: offline). It only says something. */
@Composable
public fun GlassBadge(icon: VelvetGlyph, backdrop: Backdrop?, modifier: Modifier = Modifier) {
    Box(modifier.size(BadgeSize).frostGlass(backdrop), contentAlignment = Alignment.Center) {
        VelvetIcon(icon, null, Modifier.size(BadgeGlyph), tint = VelvetColors.chrome)
    }
}
