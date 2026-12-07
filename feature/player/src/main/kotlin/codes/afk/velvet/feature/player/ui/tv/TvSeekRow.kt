package codes.afk.velvet.feature.player.ui.tv

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import codes.afk.velvet.core.designsystem.focus.TvFocusProgress
import codes.afk.velvet.core.designsystem.focus.followFocus
import codes.afk.velvet.core.designsystem.hanji.SeekBar
import codes.afk.velvet.core.designsystem.hanji.TimePill
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.feature.player.R
import codes.afk.velvet.feature.player.TransportActions
import codes.afk.velvet.feature.player.scrubbedMs
import codes.afk.velvet.feature.player.ui.SeekReads

/** The seek row (`.vv-scrub`): the times and the bar 16 apart. */
private val SeekGap = VelvetSpacing.s4

/** The bar's focusable room: as tall as its thumb in focus, inside the times' height, so the row keeps its own. */
private val BarRoom = 20.dp

/**
 * The time played, the seek bar cut where each of the video's chapters starts, and the time left, each time in its own
 * dark pill. The position arrives a few times a second and is read only where it is drawn: the bar and the two times
 * draw again in layers of their own, and nothing composes with it.
 *
 * The bar takes focus with the remote (Up from the buttons under it; Down goes back to the one it came from): its line
 * thickens and its thumb grows. Left and Right then move where it would seek, 10 s a press and faster held, the times
 * and the chapter's chip saying where; OK seeks there; Back, or leaving the bar, lets it go and the film plays on where
 * it is. With nothing held, OK plays and pauses. [bar] is the bar's own requester; [up] is where Up goes from it (the
 * step down's offer), else what stands over it.
 */
@Composable
internal fun TvSeekRow(
    reads: SeekReads,
    transport: TransportActions,
    bar: FocusRequester,
    modifier: Modifier = Modifier,
    up: FocusRequester? = null,
) {
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(SeekGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TimePill(reads::elapsed, reads.elapsedShape, Modifier.graphicsLayer().testTag("player:elapsed"))
        TvScrubBar(reads, transport, Modifier.weight(1f).focusRequester(bar), up)
        TimePill(reads::left, reads.leftShape, Modifier.graphicsLayer().testTag("player:remaining"), end = true)
    }
}

@Composable
private fun TvScrubBar(
    reads: SeekReads,
    transport: TransportActions,
    modifier: Modifier = Modifier,
    up: FocusRequester? = null,
) {
    val focus = remember { TvFocusProgress() }
    val keys = remember(reads, transport) { TvScrubKeys(reads, transport) }
    val scrubbing by remember(reads) { derivedStateOf { reads.heldMs != null } }
    // Back lets a scrub go before it does anything else (it is the topmost thing to undo); then it is the route's.
    NavigationBackHandler(
        state = rememberNavigationEventState(currentInfo = NavigationEventInfo.None),
        isBackEnabled = scrubbing,
        onBackCompleted = keys::cancel,
    )
    // A bar that goes (the controls, a failure) never leaves a scrub keeping the controls up.
    DisposableEffect(keys) { onDispose(keys::cancel) }
    val name = stringResource(R.string.player_position)
    Box(
        modifier
            .height(BarRoom)
            .focusProperties { up?.let { this.up = it } }
            .onFocusChanged { if (!it.isFocused) keys.cancel() }
            .onKeyEvent(keys::onKey)
            .followFocus(focus)
            .focusable()
            .semantics { contentDescription = name }
            .testTag("player:scrub"),
        contentAlignment = Alignment.Center,
    ) {
        SeekBar(
            reads::played,
            reads::buffered,
            Modifier.fillMaxWidth().graphicsLayer(),
            chapters = reads.cuts,
            focus = { focus.value },
        )
    }
}

/**
 * The remote on the focused seek bar: Left and Right hold it a step further from where it is held (from where the film
 * is, the first time), [scrubbedMs] apart, faster the longer the key is held; OK seeks where it is held, or plays and
 * pauses while it is held nowhere; [cancel] lets it go without a seek. Every key it takes is consumed, so Left and
 * Right never move focus off the bar.
 */
@Stable
private class TvScrubKeys(private val reads: SeekReads, private val transport: TransportActions) {
    fun onKey(event: KeyEvent): Boolean {
        if (event.type != KeyEventType.KeyDown) return false
        return when (event.key) {
            Key.DirectionLeft -> step(forward = false, event)
            Key.DirectionRight -> step(forward = true, event)
            Key.DirectionCenter,
            Key.Enter,
            Key.NumPadEnter -> ok(event)
            else -> false
        }
    }

    private fun step(forward: Boolean, event: KeyEvent): Boolean {
        val length = reads.length ?: return true
        val from = reads.heldMs ?: reads.now.positionMs.also { transport.onScrubStart() }
        val native = event.nativeKeyEvent
        reads.holdAt(scrubbedMs(from, forward, native.eventTime - native.downTime, length))
        return true
    }

    private fun ok(event: KeyEvent): Boolean {
        // Held, OK would repeat: one press, one seek.
        if (event.nativeKeyEvent.repeatCount > 0) return true
        val target = reads.heldMs
        if (target == null) {
            transport.onTogglePlayPause()
        } else {
            reads.holdAt(null)
            transport.onScrubEnd(target)
        }
        return true
    }

    fun cancel() {
        if (reads.heldMs == null) return
        reads.holdAt(null)
        transport.onScrubCancel()
    }
}
