package codes.afk.velvet.core.designsystem.hanji

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import codes.afk.velvet.core.designsystem.focus.FocusLook
import codes.afk.velvet.core.designsystem.focus.LocalTitleTint
import codes.afk.velvet.core.designsystem.focus.TitleTint
import codes.afk.velvet.core.designsystem.focus.TvFocusProgress
import codes.afk.velvet.core.designsystem.focus.tvFocus
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.theme.VelvetColorScheme
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.noBorder
import codes.afk.velvet.core.designsystem.tv.noGlow

/** A focused button's value is white at 82 % on the title's colour (`.tv-focus.hj-btn .val`). */
private const val FOCUSED_VALUE_ALPHA = 0.82f

/**
 * A pill button on TV (Hanji's `.hj-btn`, 44 dp, ADR 0020): [text] with an optional [icon] before it and a [value]
 * after it ("S1 · E4"), in the fill of [kind]. Focus is the one TV treatment: it grows to 1.06 and takes a 2 dp ring in
 * the accent, and it fills with the colour of the title whose page it is on (`ProvideTitleTint`), its words white,
 * under a soft glow of that colour. Where there is no title, or its colour is not known yet, it takes the lighter
 * surface under its ring instead (the ink button keeps its own fill). Click and [onLongClick] come from tv-material.
 * Moving focus recomposes nothing: the fill, ring, growth and words' ink are read while drawing. While [busy] (saving,
 * checking) the spinner turns where the glyph stands and OK does nothing.
 */
@Composable
public fun TvPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.Secondary,
    icon: VelvetGlyph? = null,
    value: String? = null,
    onLongClick: (() -> Unit)? = null,
    busy: Boolean = false,
) {
    val colors = VelvetTheme.colors
    val tint = LocalTitleTint.current
    val progress = remember { TvFocusProgress() }
    val inks = remember(kind, colors, tint, progress) { ButtonInks(kind, colors, tint, progress) }
    TvFocusSurface(
        onClick = { if (!busy) onClick() },
        onLongClick = onLongClick,
        look = buttonLook(kind, colors, tint),
        progress = progress,
        modifier = modifier.height(ButtonSize.Regular.height),
    ) {
        Box(Modifier.fillMaxHeight(), contentAlignment = Alignment.Center) {
            PillContent(
                text = text,
                style = VelvetTheme.type.button,
                size = ButtonSize.Regular,
                ink = inks.words,
                icon = icon,
                value = value,
                valueInk = inks.value,
                overPicture = kind == ButtonKind.Over,
                glyph = GlyphInk(inks.rest, inks.focused, inks.glyphProgress),
                busy = busy,
            )
        }
    }
}

/**
 * A circle button on TV with only an [icon], [diameter] across (44 by default; the player's Pause is 52, the top bar's
 * 40) with a [glyph] glyph, in the fill of [kind]; [contentDescription] says what it does. Its focus is
 *     [TvPillButton]'s. The glyph is the solid one when [active] (a title on My List); [onLongClick] is a held OK's.
 */
@Composable
public fun TvCircleButton(
    icon: VelvetGlyph,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.Over,
    diameter: Dp = ButtonSize.Regular.height,
    glyph: Dp = 22.dp,
    active: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) {
    val colors = VelvetTheme.colors
    val tint = LocalTitleTint.current
    val progress = remember { TvFocusProgress() }
    val inks = remember(kind, colors, tint, progress) { ButtonInks(kind, colors, tint, progress) }
    TvFocusSurface(
        onClick = onClick,
        onLongClick = onLongClick,
        look = buttonLook(kind, colors, tint),
        progress = progress,
        modifier = modifier.size(diameter),
        contentDescription = contentDescription,
    ) {
        Box(Modifier.size(diameter), contentAlignment = Alignment.Center) {
            if (active) {
                VelvetIcon(
                    icon,
                    contentDescription = null,
                    modifier = Modifier.size(glyph),
                    active = true,
                    tint = inks.rest,
                )
            } else {
                Glyph(icon, glyph, GlyphInk(inks.rest, inks.focused, inks.glyphProgress))
            }
        }
    }
}

/**
 * A button's focus: from its own fill to the title's colour, or to the lighter surface (the ink button keeps its own).
 */
private fun buttonLook(kind: ButtonKind, colors: VelvetColorScheme, tint: TitleTint?): FocusLook =
    FocusLook(
        rest = kind.fill(colors),
        restLine = kind.line(colors),
        plain = if (kind == ButtonKind.Primary) kind.fill(colors) else colors.focusSurface,
        ring = colors.accent,
        tint = tint,
    )

/**
 * A TV button's inks: [rest] at rest, white on the title's colour once focused. Each is read while drawing, from the
 * focus [progress] and whether the title's colour is known, so nothing recomposes.
 */
private class ButtonInks(
    kind: ButtonKind,
    colors: VelvetColorScheme,
    private val tint: TitleTint?,
    progress: TvFocusProgress,
) {
    val rest: Color = kind.ink(colors)
    val focused: Color = if (tint == null) rest else Color.White
    private val restValue = if (kind == ButtonKind.Over) rest else rest.copy(alpha = VALUE_ALPHA)
    private val focusedValue = Color.White.copy(alpha = FOCUSED_VALUE_ALPHA)

    /** How far the words have turned to their focused ink: only on a title's colour. */
    private val turned: () -> Float = { if (tint?.color?.isSpecified == true) progress.value.coerceIn(0f, 1f) else 0f }

    val glyphProgress: (() -> Float)? = if (tint == null) null else turned
    val words: ColorProducer = ColorProducer { lerp(rest, Color.White, turned()) }
    val value: ColorProducer = ColorProducer { lerp(restValue, focusedValue, turned()) }
}

/**
 * The tv-material `Surface` every Hanji TV control shares: focus, click and long-press from the library, and how focus
 * looks from [look] (`tvFocus`), drawn outside the surface so its clip cuts neither the ring nor the glow. The surface
 * itself draws nothing. [interactions] is where its focus is reported: a field passes its own, so focus inside it (the
 * editor, while typing) can keep the focused look.
 */
@Composable
internal fun TvFocusSurface(
    onClick: () -> Unit,
    look: FocusLook,
    progress: TvFocusProgress,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    contentDescription: String? = null,
    interactions: MutableInteractionSource = remember { MutableInteractionSource() },
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = look.corner?.let { RoundedCornerShape(it) } ?: RoundedCornerShape(percent = 50)
    Surface(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier.tvFocus(interactions, progress, look).describedAs(contentDescription),
        shape = ClickableSurfaceDefaults.shape(shape),
        colors =
            ClickableSurfaceDefaults.colors(
                containerColor = Color.Transparent,
                contentColor = Color.Unspecified,
                focusedContainerColor = Color.Transparent,
                focusedContentColor = Color.Unspecified,
                pressedContainerColor = Color.Transparent,
                pressedContentColor = Color.Unspecified,
            ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1f, pressedScale = 1f),
        border = noBorder(),
        glow = noGlow(),
        interactionSource = interactions,
        content = content,
    )
}

private fun Modifier.describedAs(description: String?): Modifier =
    if (description == null) this else semantics { contentDescription = description }
