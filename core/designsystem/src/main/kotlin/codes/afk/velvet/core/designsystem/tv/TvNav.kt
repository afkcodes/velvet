package codes.afk.velvet.core.designsystem.tv

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.focus.FocusLook
import codes.afk.velvet.core.designsystem.focus.LocalTitleTint
import codes.afk.velvet.core.designsystem.focus.TitleTint
import codes.afk.velvet.core.designsystem.focus.TvFocusProgress
import codes.afk.velvet.core.designsystem.hanji.ButtonKind
import codes.afk.velvet.core.designsystem.hanji.Glyph
import codes.afk.velvet.core.designsystem.hanji.GlyphInk
import codes.afk.velvet.core.designsystem.hanji.TvFocusSurface
import codes.afk.velvet.core.designsystem.hanji.fill
import codes.afk.velvet.core.designsystem.hanji.ink
import codes.afk.velvet.core.designsystem.hanji.line
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.theme.VelvetColorScheme
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

// `.th-tabs a`: 36 tall, 16 to each side of the word, the ink at 84 %. `.th-tools`: circles of 40 with 20 dp glyphs.
private val TabHeight = 36.dp
private val TabPadding = 16.dp
private const val TAB_INK = 0.84f
private val ToolSize = 40.dp
private val ToolGlyph = 20.dp

/**
 * A page of the TV's top bar (`.th-tabs a`): its [text] in a pill 36 dp tall, in the ink at 84 %; the [current] page is
 * chosen, accent-soft with its words in the accent's `-text`. Focus is the one TV treatment (ADR 0020): it grows to
 * 1.06 and takes the accent's ring, and it fills with the colour of the title the screen is about (`ProvideTitleTint`),
 * its words white; with no such title, the lighter surface under the ring. Focus, click and the D-pad come from
 * tv-material; moving focus recomposes nothing.
 */
@Composable
public fun TvNavLabel(text: String, current: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = VelvetTheme.colors
    val tint = LocalTitleTint.current
    val progress = remember { TvFocusProgress() }
    val rest = if (current) colors.accentText else colors.fg.copy(alpha = TAB_INK)
    val words = remember(rest, tint, progress) { ColorProducer { lerp(rest, Color.White, turned(tint, progress)) } }
    TvFocusSurface(
        onClick = onClick,
        look = navLook(if (current) colors.accentSoft else Color.Transparent, Color.Transparent, colors, tint),
        progress = progress,
        modifier = modifier.height(TabHeight).semantics { selected = current },
    ) {
        Box(Modifier.fillMaxHeight().padding(horizontal = TabPadding), contentAlignment = Alignment.Center) {
            BasicText(text, style = VelvetTheme.type.tab, color = words, maxLines = 1)
        }
    }
}

/**
 * An icon-only page of the TV's top bar (Search and Settings): a circle of 40 dp with a 20 dp [icon], over a picture
 * ([onPicture]) a control that carries its own dark (`.hj-btn.icon.over`), else Hanji's secondary fill. The [current]
 * page is chosen: accent-soft, its glyph the solid in the accent's `-text`. Focus as [TvNavLabel]'s.
 * [contentDescription] names it for screen readers.
 */
@Composable
public fun TvNavIcon(
    icon: VelvetGlyph,
    contentDescription: String,
    current: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onPicture: Boolean = false,
) {
    val colors = VelvetTheme.colors
    val tint = LocalTitleTint.current
    val progress = remember { TvFocusProgress() }
    val kind = if (onPicture) ButtonKind.Over else ButtonKind.Secondary
    val look =
        if (current) navLook(colors.accentSoft, Color.Transparent, colors, tint)
        else navLook(kind.fill(colors), kind.line(colors), colors, tint)
    TvFocusSurface(
        onClick = onClick,
        look = look,
        progress = progress,
        modifier = modifier.size(ToolSize).semantics { selected = current },
        contentDescription = contentDescription,
    ) {
        Box(Modifier.size(ToolSize), contentAlignment = Alignment.Center) {
            if (current) {
                VelvetIcon(icon, null, Modifier.size(ToolGlyph), active = true, tint = colors.accentText)
            } else {
                val rest = kind.ink(colors)
                val turned = remember(tint, progress) { { turned(tint, progress) } }
                Glyph(icon, ToolGlyph, GlyphInk(rest, if (tint == null) rest else Color.White, turned))
            }
        }
    }
}

/** A page's focus: from its own fill to the title's colour, or to the lighter surface where there is none. */
private fun navLook(rest: Color, restLine: Color, colors: VelvetColorScheme, tint: TitleTint?): FocusLook =
    FocusLook(rest = rest, restLine = restLine, plain = colors.focusSurface, ring = colors.accent, tint = tint)

/** How far the words have turned white: only on a title's colour, as far as focus has come. */
private fun turned(tint: TitleTint?, progress: TvFocusProgress): Float =
    if (tint?.color?.isSpecified == true) progress.value.coerceIn(0f, 1f) else 0f
