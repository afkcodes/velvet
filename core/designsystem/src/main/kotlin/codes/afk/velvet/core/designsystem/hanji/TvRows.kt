package codes.afk.velvet.core.designsystem.hanji

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.lerp
import codes.afk.velvet.core.designsystem.focus.CARD_FOCUS_SCALE
import codes.afk.velvet.core.designsystem.focus.FocusLook
import codes.afk.velvet.core.designsystem.focus.LocalTitleTint
import codes.afk.velvet.core.designsystem.focus.TitleTint
import codes.afk.velvet.core.designsystem.focus.TvFocusProgress
import codes.afk.velvet.core.designsystem.theme.VelvetColorScheme
import codes.afk.velvet.core.designsystem.theme.VelvetRadius
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

/** The title's colour is this share of a focused row's fill, over the panel's surface (`.tv-row-focus`, 45 %)... */
private const val ROW_TINT_MIX = 0.45f

/** ...under a glow of it at half strength (`0 8px 26px` at 50 %). */
private const val ROW_GLOW = 0.5f

/** On the title's colour a row's quieter words are white at 80 % (`.tv-row-focus .name`). */
private const val FOCUSED_DIM_ALPHA = 0.8f

/**
 * The inks of what a [TvFocusRow] shows, each read while drawing: the scheme's at rest and, once the row is focused on
 * the title's colour, white ([fg]) or white at 80 % ([dim]); a glyph that cannot take an ink while drawing cross-fades
 * to its white copy by [turned]. Where there is no title's colour the words keep their inks on the lighter surface.
 * Moving focus recomposes nothing.
 */
@Stable
public class TvRowInks
internal constructor(colors: VelvetColorScheme, private val tint: TitleTint?, private val progress: TvFocusProgress) {
    /** How far the words have turned to white, 0 to 1: only on a title's colour. Read it while drawing. */
    public val turned: () -> Float = {
        if (tint?.color?.isSpecified == true) progress.value.coerceIn(0f, 1f) else 0f
    }

    /** Words and glyphs: the ink at rest. */
    public val fg: ColorProducer = turn(colors.fg, Color.White)

    /** Quieter words (a file's name, what follows a status): the dim ink at rest. */
    public val dim: ColorProducer = turn(colors.fgDim, Color.White.copy(alpha = FOCUSED_DIM_ALPHA))

    /** [rest] at rest, [focused] on the title's colour. Make it once, not while composing again. */
    public fun turn(rest: Color, focused: Color = Color.White.copy(alpha = FOCUSED_DIM_ALPHA)): ColorProducer =
        ColorProducer {
            lerp(rest, focused, turned())
        }
}

/**
 * A round picture that takes focus on TV (a person in a cast): its [content] draws it, a circle; focused, it grows as a
 * card does (1.08) and takes the accent's ring around it. It has no picture of a title to take a colour from. Click and
 * [onLongClick] come from tv-material.
 */
@Composable
public fun TvFocusCircle(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val colors = VelvetTheme.colors
    val progress = remember { TvFocusProgress() }
    val look =
        remember(colors) {
            FocusLook(
                rest = Color.Transparent,
                restLine = Color.Transparent,
                plain = Color.Transparent,
                ring = colors.accent,
                tint = null,
                scale = CARD_FOCUS_SCALE,
            )
        }
    TvFocusSurface(
        onClick = onClick,
        look = look,
        progress = progress,
        modifier = modifier,
        onLongClick = onLongClick,
    ) {
        content()
    }
}

/**
 * A row of a list on TV (a release in the sources panel, a line of a side menu), Hanji's `.tv-row-focus`: it never
 * grows (rows stand edge to edge in a panel); focused, it takes the accent's ring on its [VelvetRadius.md] corners and
 * the colour of the title whose page it is on (`ProvideTitleTint`) mixed into the panel's surface, under a soft glow of
 * it, its words white ([TvRowInks]). With no title's colour it lies on the lighter surface. [content] draws the row
 * with the inks it is given. Click and [onLongClick] come from tv-material.
 */
@Composable
public fun TvFocusRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    content: @Composable (TvRowInks) -> Unit,
) {
    val colors = VelvetTheme.colors
    val tint = LocalTitleTint.current
    val progress = remember { TvFocusProgress() }
    val inks = remember(colors, tint, progress) { TvRowInks(colors, tint, progress) }
    val look =
        remember(colors, tint) {
            FocusLook(
                rest = Color.Transparent,
                restLine = Color.Transparent,
                plain = colors.focusSurface,
                ring = colors.accent,
                tint = tint,
                corner = VelvetRadius.md,
                scale = 1f,
                tintMix = ROW_TINT_MIX,
                ground = colors.surface2,
                glow = ROW_GLOW,
            )
        }
    TvFocusSurface(
        onClick = onClick,
        look = look,
        progress = progress,
        modifier = modifier,
        onLongClick = onLongClick,
    ) {
        content(inks)
    }
}
