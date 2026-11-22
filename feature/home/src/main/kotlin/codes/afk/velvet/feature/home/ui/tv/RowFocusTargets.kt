package codes.afk.velvet.feature.home.ui.tv

import androidx.compose.runtime.Stable
import androidx.compose.ui.focus.FocusRequester

@Stable
/** Focus requesters of the screen: where Up and Down lead, which row Back returns to, and where focus was before. */
internal class RowFocusTargets(
    val nav: FocusRequester = FocusRequester(),
    val content: FocusRequester = FocusRequester(),
    val firstRow: FocusRequester = FocusRequester(),
    val restore: FocusRequester = FocusRequester(),
)
