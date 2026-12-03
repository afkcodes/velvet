package codes.afk.velvet.feature.player

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.tapAt
import codes.afk.velvet.feature.player.preview.PhoneSamples
import codes.afk.velvet.feature.player.preview.SampleLevels
import codes.afk.velvet.feature.player.preview.phoneLive
import codes.afk.velvet.feature.player.ui.phone.PlayerPhoneScreen
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Every control of the phone player answers a finger where it is drawn: a tap at its centre on the window, through hit
 * testing as a finger goes, so nothing lying over a control can take its touch unseen. With the stats off, and with the
 * stats on as the controls come up over them.
 */
class PlayerRealTapsTest : PhonePlayerTouchTest() {
    /** The top bar, the transport and the bottom bar, each with what a tap on it does, in the order tapped. */
    private val controls =
        listOf(
            "player:back" to "back",
            "player:pip" to "enterPictureInPicture",
            "player:lock" to "lock",
            "player:seek-back" to "seekBy(-10000)",
            "player:play-pause" to "togglePlayPause",
            "player:seek-forward" to "seekBy(10000)",
            "player:open-episodes" to "open(Episodes)",
            "player:open-subtitles" to "open(Subtitles)",
            "player:open-audio" to "open(Audio)",
            "player:open-speed" to "open(Speed)",
            "player:open-sources" to "open(Sources)",
            "player:next" to "playEpisode(tt11280740:2:4)",
            "player:open-menu" to "open(Menu)",
        )

    private fun tapCentreOf(tag: String) {
        val bounds = compose.onNodeWithTag(tag).getBoundsInRoot()
        compose.tapAt((bounds.left + bounds.right) / 2, (bounds.top + bounds.bottom) / 2)
    }

    private fun assertEveryControlAnswersATapAtItsCentre() {
        controls.forEach { (tag, _) -> tapCentreOf(tag) }
        assertEquals(controls.map { it.second }, recorder.calls)
        recorder.calls.clear()
    }

    /** A tap a third of the way along the scrub bar, as a finger lands on it: it seeks there. */
    private fun assertTheScrubBarSeeksWhereTapped() {
        val bar = compose.onNodeWithTag("player:scrub").getBoundsInRoot()
        compose.tapAt(bar.left + (bar.right - bar.left) / 3, (bar.top + bar.bottom) / 2)
        val positionMs = recorder.calls.single { it.startsWith("scrubEnd") }.substringAfter('(').trimEnd(')').toLong()
        assertTrue("seeked to $positionMs", abs(positionMs - EPISODE_MS / 3) < SCRUB_TOLERANCE_MS)
        recorder.calls.clear()
    }

    @Test
    fun withTheControlsUpEveryControlAnswersATapAtItsCentre() {
        show(PhoneSamples.playing)

        assertEveryControlAnswersATapAtItsCentre()
        assertTheScrubBarSeeksWhereTapped()
    }

    @Test
    fun withTheStatsOnTheControlsComeUpOverThemAndEveryControlStillAnswers() {
        var state by mutableStateOf(PhoneSamples.stats)
        compose.setContent {
            VelvetTheme(FormFactor.Phone) { PlayerPhoneScreen(state, phoneLive(), recorder.actions, SampleLevels) }
        }
        compose.waitForIdle()

        state = PhoneSamples.stats.copy(controlsVisible = true)
        compose.waitForIdle()

        assertEquals(0, compose.onAllNodesWithTag("player:stats").fetchSemanticsNodes().size)
        assertEveryControlAnswersATapAtItsCentre()
        assertTheScrubBarSeeksWhereTapped()
    }

    @Test
    fun whileTheStatsShowTheCardTakesItsOwnDragAndTapAndTheFilmBesideItKeepsItsTaps() {
        show(PhoneSamples.stats)

        compose.onNodeWithTag("player:stats").performTouchInput {
            swipeUp(startY = bottom - 8.dp.toPx(), endY = top + 8.dp.toPx())
        }
        val card = compose.onNodeWithTag("player:stats").getBoundsInRoot()
        compose.tapAt((card.left + card.right) / 2, (card.top + card.bottom) / 2)
        // The film waits to see whether a second tap follows before it takes one.
        compose.tapAt(card.right + 200.dp, (card.top + card.bottom) / 2)
        compose.mainClock.advanceTimeBy(DOUBLE_TAP_WAIT_MS)

        assertEquals(listOf("toggleControls", "tap(Right)"), recorder.calls)
    }

    private companion object {
        const val EPISODE_MS = 49 * 60_000L + 16_000L
        const val SCRUB_TOLERANCE_MS = 1_500L
        const val DOUBLE_TAP_WAIT_MS = 400L
    }
}
