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
import codes.afk.velvet.core.designsystem.theme.VelvetColorScheme
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.noBorder
import codes.afk.velvet.core.designsystem.tv.noGlow

/** On a focused button the value after its label is the label's ink at 80 % (`.tv-focus.hj-btn .val`). */
internal const val FOCUSED_VALUE_ALPHA = 0.8f

/**
 * A pill button on TV (Hanji's `.hj-btn`, 44 dp, ADR 0020): [text] with an optional [icon] before it and a [value]
 * after it ("S1 · E4"), in the fill of [kind]. Focus is the one TV treatment (amended 2026-12-07): it grows to 1.06 and
 * fills with the exact accent, its words and glyph in the scheme's `onAccentFocus`, with no ring. Behind it glows the
 * colour of the title whose page it is on (`ProvideTitleTint`); with none, Hanji's paper shadow on the light paper and
 * nothing on the dark ones. Click and [onLongClick] come from tv-material. Moving focus recomposes nothing: the fill,
 * growth, glow and words' ink are read while drawing. While [busy] (saving, checking) the spinner turns where the glyph
 * stands and OK does nothing.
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
    val inks = remember(kind, colors, progress) { ButtonInks(kind, colors, progress) }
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
                glyph = inks.glyph,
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
    val inks = remember(kind, colors, progress) { ButtonInks(kind, colors, progress) }
    TvFocusSurface(
        onClick = onClick,
        onLongClick = onLongClick,
        look = buttonLook(kind, colors, tint),
        progress = progress,
        modifier = modifier.size(diameter),
        contentDescription = contentDescription,
    ) {
        Box(Modifier.size(diameter), contentAlignment = Alignment.Center) { Glyph(icon, glyph, inks.glyph, active) }
    }
}

/** A button's focus: from its own fill to the exact accent, under a glow of the title's colour where there is one. */
private fun buttonLook(kind: ButtonKind, colors: VelvetColorScheme, tint: TitleTint?): FocusLook =
    FocusLook(rest = kind.fill(colors), restLine = kind.line(colors), focused = colors.accent, tint = tint)

/**
 * A TV button's inks: [kind]'s at rest, turning to the scheme's `onAccentFocus` on the accent as focus comes (the value
 * at 80 %). Each is read while drawing, from the focus [progress], so nothing recomposes.
 */
private class ButtonInks(kind: ButtonKind, colors: VelvetColorScheme, progress: TvFocusProgress) {
    private val rest: Color = kind.ink(colors)
    private val restValue = if (kind == ButtonKind.Over) rest else rest.copy(alpha = VALUE_ALPHA)
    private val focused = colors.onAccentFocus

    val glyph = GlyphInk(rest, focused) { progress.value }
    val words: ColorProducer = progress.ink(rest, focused)
    val value: ColorProducer = progress.ink(restValue, focused.copy(alpha = FOCUSED_VALUE_ALPHA))
}

/**
 * The tv-material `Surface` every Hanji TV control shares: focus, click and long-press from the library, and how focus
 * looks from [look] (`tvFocus`), drawn outside the surface so its clip does not cut the glow. The surface itself draws
 * nothing. [interactions] is where its focus is reported: a field passes its own, so focus inside it (the editor, while
 * typing) can keep the focused look.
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
