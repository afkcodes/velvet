package codes.afk.velvet.feature.player

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.feature.player.preview.PlayerSamples
import codes.afk.velvet.feature.player.preview.PreviewLive
import codes.afk.velvet.feature.player.ui.tv.PlayerTvScreen
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Focus as the screen's state changes under it, the state set by the test: no focus is lost to the screen behind the
 * controls when what had it goes, and none moves when what is around it changes.
 */
@OptIn(ExperimentalTestApi::class)
class PlayerTvFocusStatesTest : TvScreenshotTest() {
    private var state by mutableStateOf(PlayerSamples.playing)
    private val recorder = RecordingActions()

    private fun show(first: PlayerUiState) {
        state = first
        compose.setContent { VelvetTheme(FormFactor.Tv) { PlayerTvScreen(state, PreviewLive(), recorder.actions) } }
        compose.waitForIdle()
    }

    private fun press(key: Key) {
        compose.onRoot().performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }

    private fun becomes(next: PlayerUiState) {
        state = next
        compose.waitForIdle()
    }

    private fun focusIsOn(tag: String) {
        val focused = compose.onAllNodes(isFocused()).fetchSemanticsNodes()
        assertEquals(listOf(tag), focused.map { it.config.getOrNull(SemanticsProperties.TestTag) })
    }

    @Test
    fun theStepDownOfferGoingWhileItHasFocusGivesFocusToPlay() {
        show(PlayerSamples.stepDownOffer)
        press(Key.DirectionUp)
        press(Key.DirectionUp)
        focusIsOn("player:step-down")

        becomes(PlayerSamples.playing)

        focusIsOn("player:play-pause")
        press(Key.DirectionRight)
        focusIsOn("player:seek-forward")
    }

    @Test
    fun aFailureThatIsOverGivesFocusToPlay() {
        show(PlayerSamples.network)
        focusIsOn("player:retry")

        becomes(PlayerSamples.playing)

        focusIsOn("player:play-pause")
    }

    @Test
    fun chaptersArrivingLeaveFocusWhereItIsAndJoinTheRow() {
        show(PlayerSamples.playing)
        press(Key.DirectionRight)
        focusIsOn("player:seek-forward")

        becomes(PlayerSamples.withChapters)

        focusIsOn("player:seek-forward")
        press(Key.DirectionRight)
        focusIsOn("player:open-chapters")
        press(Key.DirectionRight)
        focusIsOn("player:open-subtitles")
    }

    @Test
    fun theChaptersButtonGoingWhileItHasFocusGivesFocusToPlay() {
        show(PlayerSamples.withChapters)
        press(Key.DirectionRight)
        press(Key.DirectionRight)
        focusIsOn("player:open-chapters")

        becomes(PlayerSamples.playing)

        focusIsOn("player:play-pause")
    }

    @Test
    fun theBufferRingComingAndGoingLeavesFocusOnPlay() {
        show(PlayerSamples.playing)

        becomes(PlayerSamples.buffering)
        focusIsOn("player:play-pause")
        becomes(PlayerSamples.playing)

        focusIsOn("player:play-pause")
    }

    @Test
    fun theChaptersPanelClosingGivesFocusBackToItsButton() {
        show(PlayerSamples.withChapters)
        press(Key.DirectionRight)
        press(Key.DirectionRight)
        focusIsOn("player:open-chapters")

        becomes(PlayerSamples.chaptersPanel)
        becomes(PlayerSamples.withChapters)

        focusIsOn("player:open-chapters")
    }

    @Test
    fun hiddenTheScreenHoldsFocusAndShownAgainTheyComeBackOnPlay() {
        show(PlayerSamples.playing)
        press(Key.DirectionRight)
        focusIsOn("player:seek-forward")

        becomes(PlayerSamples.withSubtitles)
        focusIsOn("screen:player")
        becomes(PlayerSamples.playing)

        focusIsOn("player:play-pause")
    }

    /** Shown again before they have faded out, they come back as they appear: on Play. */
    @Test
    fun shownAgainWhileFadingOutTheyComeBackOnPlay() {
        show(PlayerSamples.playing)
        press(Key.DirectionRight)
        focusIsOn("player:seek-forward")
        compose.mainClock.autoAdvance = false

        state = PlayerSamples.withSubtitles
        repeat(FRAMES_INTO_THE_FADE) {
            compose.waitForIdle()
            compose.mainClock.advanceTimeByFrame()
        }
        compose.onNodeWithTag("player:controls").assertExists()
        focusIsOn("screen:player")
        state = PlayerSamples.playing
        compose.waitForIdle()
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()

        focusIsOn("player:play-pause")
    }

    private companion object {
        /** About half of the controls' 200 ms fade. */
        const val FRAMES_INTO_THE_FADE = 6
    }
}
