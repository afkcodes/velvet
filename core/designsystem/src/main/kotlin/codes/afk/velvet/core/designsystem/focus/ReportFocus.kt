package codes.afk.velvet.core.designsystem.focus

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow

/**
 * Tells the screen's spotlight, and the card's row, when the card [slot] gains or loses focus. It is the same for every
 * focus style, so a style only has to draw.
 */
@Composable
internal fun ReportFocus(slot: CardSlot) {
    val spotlight = LocalSpotlight.current
    val report = remember(slot, spotlight) { FocusReport(slot, spotlight) }
    LaunchedEffect(report) { snapshotFlow { slot.focused.value }.collect(report::onFocusChanged) }
    // A card removed while focused must not leave the others dimmed, nor the row focusing a card that is gone.
    DisposableEffect(report) { onDispose { report.onFocusChanged(false) } }
}

private class FocusReport(private val slot: CardSlot, private val spotlight: Spotlight) {
    private var focused = false

    fun onFocusChanged(now: Boolean) {
        if (now == focused) return
        focused = now
        if (now) spotlight.enter() else spotlight.leave()
        slot.place?.let { it.row.report(it.index, now) }
    }
}
