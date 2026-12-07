package codes.afk.velvet.core.designsystem.focus

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow

/** Tells the card's row when the card [slot] gains or loses focus, so the row can glide to it. */
@Composable
internal fun ReportFocus(slot: CardSlot) {
    val place = slot.place ?: return
    val report = remember(place) { FocusReport(place) }
    LaunchedEffect(report, slot) { snapshotFlow { slot.focused.value }.collect(report::onFocusChanged) }
    // A card removed while focused must not leave the row focusing a card that is gone.
    DisposableEffect(report) { onDispose { report.onFocusChanged(false) } }
}

private class FocusReport(private val place: CardPlace) {
    private var focused = false

    fun onFocusChanged(now: Boolean) {
        if (now == focused) return
        focused = now
        place.row.report(place.index, now)
    }
}
