package codes.afk.velvet.core.designsystem.hanji

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import codes.afk.velvet.core.designsystem.focus.CARD_FOCUS_SCALE
import codes.afk.velvet.core.designsystem.focus.FocusLook
import codes.afk.velvet.core.designsystem.focus.LocalTitleTint
import codes.afk.velvet.core.designsystem.focus.TitleTint
import codes.afk.velvet.core.designsystem.focus.TvFocusProgress
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.theme.VelvetColorScheme
import codes.afk.velvet.core.designsystem.theme.VelvetRadius
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

/** A focused row glows with its title's colour at half strength (`0 8px 26px` at 50 %). */
private const val ROW_GLOW = 0.5f

/** A row of rich content grows a little in focus; a row of words does not (rows stand edge to edge in a panel). */
private const val RAISED_ROW_SCALE = 1.02f
private const val ROW_SCALE = 1f

/** How a TV row shows focus (ADR 0020, amended 2026-12-07): neither takes a ring. */
public enum class TvRowFocus {
    /**
     * A row of words (a setting, a line of a menu, a choice in a player's panel): it fills with the exact accent and
     * every word and glyph on it turns to the scheme's `onAccentFocus`, its quieter words too (set apart by their size
     * and weight alone).
     */
    Fill,

    /**
     * A row of rich content (a release, with its tags, size, file name and status): no fill of the accent; it grows a
     * little onto the lighter focus surface and its main words ([TvRowInks.fg]) turn the exact accent, the rest keeping
     * their inks.
     */
    Raise,
}

/**
 * The inks of what a focusable TV row shows, each read while drawing: the scheme's at rest and, as focus comes, what
 * [focus] turns them to. A glyph, which cannot take an ink while drawing, cross-fades to its focused copy by [turned]
 * ([RowGlyph] does it). Moving focus recomposes nothing.
 */
@Stable
public class TvRowInks
internal constructor(colors: VelvetColorScheme, focus: TvRowFocus, private val progress: TvFocusProgress) {
    /** Whether the row fills with the accent in focus ([TvRowFocus.Fill]). */
    internal val fills: Boolean = focus == TvRowFocus.Fill

    /** What words and glyphs turn to on the fill: the scheme's `onAccentFocus`. */
    internal val onFill: Color = colors.onAccentFocus

    /** How far the words and glyphs have turned to the fill's ink, 0 to 1: always 0 on a row that does not fill. */
    internal val turned: () -> Float = if (fills) ({ progress.value.coerceIn(0f, 1f) }) else ({ 0f })

    /** Words and glyphs: the ink at rest; the fill's ink, or on a raised row the exact accent, in focus. */
    public val fg: ColorProducer = progress.ink(colors.fg, if (fills) onFill else colors.accent)

    /** Quieter words (a file's name, what follows a status): the dim ink at rest, the fill's ink in focus. */
    public val dim: ColorProducer = turn(colors.fgDim)

    /**
     * [rest] at rest, turning to the fill's ink on a row that fills; a raised row keeps it. Make it once, not while
     * composing again.
     */
    public fun turn(rest: Color): ColorProducer = if (fills) progress.ink(rest, onFill) else ColorProducer { rest }
}

/**
 * The inks of a row's words where nothing focuses the row (a line only to be read, as its focusable neighbours draw
 * theirs): the scheme's, still.
 */
@Composable
public fun rememberStillRowInks(): TvRowInks {
    val colors = VelvetTheme.colors
    // A progress that never moves, on a row that never fills: every ink is the scheme's, each glyph drawn once.
    return remember(colors) { TvRowInks(colors, TvRowFocus.Raise, TvFocusProgress()) }
}

/**
 * [icon] in a focusable TV row, [rest] at rest (the solid glyph when [active]): on a row that fills, it turns to the
 * fill's ink as focus comes, its picture drawn in each ink at alphas that follow focus (no layer); elsewhere it keeps
 * [rest]. Size it with [modifier].
 */
@Composable
public fun RowGlyph(
    icon: VelvetGlyph,
    rest: Color,
    inks: TvRowInks,
    modifier: Modifier = Modifier,
    active: Boolean = false,
) {
    val ink = remember(rest, inks) { if (inks.fills) GlyphInk(rest, inks.onFill, inks.turned) else GlyphInk(rest) }
    FadingGlyph(icon, ink, modifier, active)
}

/**
 * A round picture that takes focus on TV (a person in a cast): its [content] draws it, a circle; focused, it grows as a
 * card does (1.08), with no ring and no fill. Its words under it turn the exact accent through its [progress]
 * (`progress.ink(colors.fg, colors.accent)`), as a card's name does. Click and [onLongClick] come from tv-material.
 */
@Composable
public fun TvFocusCircle(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    progress: TvFocusProgress = remember { TvFocusProgress() },
    content: @Composable () -> Unit,
) {
    TvFocusSurface(
        onClick = onClick,
        look = CircleLook,
        progress = progress,
        modifier = modifier,
        onLongClick = onLongClick,
    ) {
        content()
    }
}

private val CircleLook =
    FocusLook(
        rest = Color.Transparent,
        restLine = Color.Transparent,
        focused = Color.Transparent,
        tint = null,
        scale = CARD_FOCUS_SCALE,
    )

/**
 * A row of a list on TV (a release in the sources panel, a line of a side menu), Hanji's `.tv-row-focus` at its
 * [VelvetRadius.md] corners, focused as [focus] says ([TvRowFocus]): a row of words fills with the exact accent, a row
 * of rich content rises a little onto the lighter surface. Behind it glows the colour of the title whose page it is on
 * (`ProvideTitleTint`), at half strength. [content] draws the row with the inks it is given. Click and [onLongClick]
 * come from tv-material.
 */
@Composable
public fun TvFocusRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    focus: TvRowFocus = TvRowFocus.Fill,
    content: @Composable (TvRowInks) -> Unit,
) {
    val colors = VelvetTheme.colors
    val tint = LocalTitleTint.current
    val progress = remember { TvFocusProgress() }
    val inks = remember(colors, focus, progress) { TvRowInks(colors, focus, progress) }
    val look = remember(colors, focus, tint) { rowLook(colors, focus, tint) }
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

/** A row's focus as [focus] has it, under a glow of [tint]'s colour where there is one. */
internal fun rowLook(colors: VelvetColorScheme, focus: TvRowFocus, tint: TitleTint?): FocusLook =
    FocusLook(
        rest = Color.Transparent,
        restLine = Color.Transparent,
        focused = if (focus == TvRowFocus.Fill) colors.accent else colors.focusSurface,
        tint = tint,
        corner = VelvetRadius.md,
        scale = if (focus == TvRowFocus.Fill) ROW_SCALE else RAISED_ROW_SCALE,
        glow = ROW_GLOW,
    )
