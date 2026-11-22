package codes.afk.velvet.feature.home.ui.tv

import androidx.compose.runtime.Stable
import androidx.compose.ui.focus.FocusRequester

@Stable
/**
 * Focus requesters of the screen: the current page of the top bar, the hero's Play button (where focus starts, where Up
 * from the first row and Down from the top bar lead), the rows, which row Back returns to, and where focus was before.
 */
internal class RowFocusTargets(
    val nav: FocusRequester = FocusRequester(),
    val play: FocusRequester = FocusRequester(),
    val content: FocusRequester = FocusRequester(),
    val firstRow: FocusRequester = FocusRequester(),
    val restore: FocusRequester = FocusRequester(),
)
