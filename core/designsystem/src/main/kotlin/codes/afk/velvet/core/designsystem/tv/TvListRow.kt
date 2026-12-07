package codes.afk.velvet.core.designsystem.tv

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import codes.afk.velvet.core.designsystem.hanji.TvFocusRow
import codes.afk.velvet.core.designsystem.hanji.TvRowFocus
import codes.afk.velvet.core.designsystem.hanji.TvRowInks

/**
 * A row of words in a list on TV: a setting, a choice in a dialog or a player's panel. Focus is the one TV treatment
 * for words (ADR 0020, amended 2026-12-07): the row fills with the exact accent at Hanji's medium radius and does not
 * grow; [content] draws its words and glyphs in the [TvRowInks] it is given, which turn to the scheme's `onAccentFocus`
 * on the fill. Give the row's words room inside the fill with the [content]'s padding. Click and long-press come from
 * tv-material; moving focus recomposes nothing.
 */
@Composable
public fun TvListRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    content: @Composable BoxScope.(TvRowInks) -> Unit,
) {
    TvFocusRow(onClick, modifier, onLongClick, TvRowFocus.Fill) { inks -> Box { content(inks) } }
}
