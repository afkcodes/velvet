package codes.afk.velvet.core.designsystem.support

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.focus.CardKind
import codes.afk.velvet.core.designsystem.focus.FocusStyle
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.TvCard
import codes.afk.velvet.core.designsystem.tv.TvCardRow
import codes.afk.velvet.core.designsystem.tv.TvPillButton
import codes.afk.velvet.core.testing.Track
import codes.afk.velvet.core.testing.TvScreenshotTest

/**
 * A screen with one row of flat grey cards and a button under it, in whichever focus style a test asks for, and the
 * D-pad moves to drive it. Cards are `card:<i>`, each holds a white `marker:<i>` at its top centre (so a test can
 * follow where the card is while it moves), and the button is `button`.
 */
@OptIn(ExperimentalTestApi::class)
abstract class RowHarness(private val style: FocusStyle) : TvScreenshotTest() {
    /** How many times the card at an index was composed, so a test can tell that moving focus recomposes nothing. */
    protected val compositions = IntArray(MAX_CARDS)

    /** What a screen would use to put focus into the row. */
    protected val rowRequester = FocusRequester()

    protected fun show(count: Int = 12, kind: CardKind = CardKind.Poster, withLogo: Boolean = false) {
        compose.setContent {
            VelvetTheme(FormFactor.Tv, focusStyle = style) {
                Column(Modifier.fillMaxSize().background(VelvetColors.ground).padding(top = 40.dp)) {
                    TvCardRow(
                        count,
                        key = { it },
                        modifier = Modifier.testTag("row"),
                        kind = kind,
                        focusRequester = rowRequester,
                    ) { index ->
                        Card(index, kind, withLogo)
                    }
                    TvPillButton("Streams", onClick = {}, modifier = Modifier.testTag("button"))
                }
            }
        }
        compose.waitForIdle()
    }

    @Composable
    private fun Card(index: Int, kind: CardKind, withLogo: Boolean) {
        TvCard(
            artwork = ColorPainter(CARD_GREY),
            contentDescription = "Card $index",
            onClick = {},
            modifier = Modifier.testTag("card:$index"),
            kind = kind,
            logo = if (withLogo) ({ floating -> Logo(index, floating) }) else null,
        ) {
            SideEffect { compositions[index]++ }
            Box(Modifier.fillMaxSize().testTag("fill:$index"))
            Marker(index)
        }
    }

    @Composable
    private fun BoxScope.Logo(index: Int, modifier: Modifier = Modifier) {
        Box(
            Modifier.align(Alignment.BottomStart)
                .padding(8.dp)
                .then(modifier)
                .size(LOGO_WIDTH_DP.dp, LOGO_HEIGHT_DP.dp)
                .background(Color.White)
                .testTag("logo:$index")
        )
    }

    @Composable
    private fun Marker(index: Int) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.size(MARKER_DP.dp).background(Color.White).testTag("marker:$index"))
        }
    }

    /** Asks for focus and lets the clock decide when it arrives. */
    protected fun requestFocus(index: Int) {
        compose.onNodeWithContentDescription("Card $index").requestFocus()
    }

    protected fun focus(index: Int) {
        requestFocus(index)
        compose.waitForIdle()
    }

    protected fun press(key: Key) {
        compose.onRoot().performKeyInput { pressKey(key) }
    }

    protected fun pressAndSettle(key: Key) {
        press(key)
        compose.waitForIdle()
    }

    /** Where, in pixels from the left of the screen, the middle of card [index]'s marker is right now. */
    protected fun markerX(index: Int): Float = node("marker:$index").fetchSemanticsNode().boundsInRoot.center.x

    /** Where, in pixels from the left of the screen, card [index] starts right now (before it grows). */
    protected fun leftOf(index: Int): Float = node("card:$index").fetchSemanticsNode().positionInRoot.x

    /**
     * Runs [action] (a key press) and then lets [frames] frames of 16 ms pass, one at a time, noting where each of the
     * cards [indices] starts after every frame. The first sample is where it was before the action.
     */
    protected fun record(
        frames: Int,
        vararg indices: Int,
        measure: (Int) -> Float = ::leftOf,
        action: () -> Unit,
    ): List<Track> {
        val samples = indices.map { mutableListOf(measure(it)) }
        compose.mainClock.autoAdvance = false
        action()
        repeat(frames) {
            compose.mainClock.advanceTimeBy(Track.FRAME_MILLIS.toLong())
            indices.forEachIndexed { slot, index -> samples[slot] += measure(index) }
        }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        return samples.map { Track(it) }
    }

    protected fun assertFocused(index: Int) = compose.onNodeWithContentDescription("Card $index").assertIsFocused()

    protected fun node(tag: String): SemanticsNodeInteraction = compose.onNodeWithTag(tag)

    protected companion object {
        val CARD_GREY = Color(0xFF909090)
        const val MAX_CARDS = 40
        const val MARKER_DP = 4
        const val LOGO_WIDTH_DP = 40
        const val LOGO_HEIGHT_DP = 16

        /** 106 dp card and a 14 dp gap, at 2x. */
        const val EXTENT_PX = 240f

        /** The row's first card starts 48 dp in, at 2x. */
        const val EDGE_PX = 96f
    }
}
