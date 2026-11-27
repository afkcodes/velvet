package codes.afk.velvet.feature.player

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.feature.player.preview.PlayerSamples
import codes.afk.velvet.feature.player.preview.PreviewLive
import codes.afk.velvet.feature.player.ui.tv.PlayerTvScreen
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The chapters on TV, with the remote only: the cuts in the seek bar, the list in the side panel with focus on the
 * chapter playing, and holding OK on a jump to go to the previous or next chapter.
 */
@OptIn(ExperimentalTestApi::class)
class PlayerChaptersTvTest : TvScreenshotTest() {
    private val recorder = RecordingActions()

    private fun show(state: PlayerUiState) {
        compose.setContent { VelvetTheme(FormFactor.Tv) { PlayerTvScreen(state, PreviewLive(), recorder.actions) } }
        compose.waitForIdle()
    }

    private fun press(key: Key) {
        compose.onRoot().performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }

    /** OK held as long as a remote's long press, on what has focus. */
    private fun holdOk() {
        compose.onRoot().performKeyInput {
            keyDown(Key.DirectionCenter)
            advanceEventTime(LONG_PRESS_MILLIS)
            keyUp(Key.DirectionCenter)
        }
        compose.waitForIdle()
    }

    private fun focus(tag: String) {
        compose.onNodeWithTag(tag).requestFocus()
        compose.waitForIdle()
    }

    private val chosen
        get() = recorder.calls.filterNot { it == "interaction" }

    @Test
    fun theSeekBarIsCutWhereEachChapterStartsWithTheChapterPlayingNamedOverIt() {
        show(PlayerSamples.withChapters)

        compose.onNodeWithTag("player:play-pause").assertIsFocused()
        compose.onNodeWithTag("player:chapter-line").assertTextEquals("The Drop")
        capture("tv-player-chapters-controls")
    }

    @Test
    fun theChaptersButtonFollowsTheJumpsAndSaysWhatItIsWhileFocused() {
        show(PlayerSamples.withChapters)

        press(Key.DirectionRight)
        press(Key.DirectionRight)
        compose.onNodeWithTag("player:open-chapters").assertIsFocused()
        compose.onNodeWithTag("player:chapter-line").assertTextEquals("Chapters")
        press(Key.DirectionCenter)

        assertEquals(listOf("open(Chapters)"), chosen)
    }

    @Test
    fun aFileWithoutChaptersHasNoButtonNorLineForThem() {
        show(PlayerSamples.playing)

        compose.onNodeWithTag("player:open-chapters").assertDoesNotExist()
        compose.onNodeWithTag("player:chapter-line").assertDoesNotExist()
    }

    @Test
    fun theListOpensWithFocusOnTheChapterPlayingAndOkPlaysTheOneFocused() {
        show(PlayerSamples.chaptersPanel)

        compose.onNodeWithTag("panel:chapter-4").assertIsFocused()
        capture("tv-player-chapters-panel")
        press(Key.DirectionDown)
        compose.onNodeWithTag("panel:chapter-5").assertIsFocused()
        press(Key.DirectionCenter)

        assertEquals(listOf("chapter(5)"), recorder.calls)
    }

    @Test
    fun holdingOkOnAJumpGoesToTheNextOrPreviousChapterAndItsHintSaysSo() {
        show(PlayerSamples.withChapters)

        focus("player:seek-forward")
        compose.onNodeWithTag("player:chapter-line").assertTextEquals("Hold OK for the next chapter")
        capture("tv-player-chapters-hold")
        holdOk()
        focus("player:seek-back")
        compose.onNodeWithTag("player:chapter-line").assertTextEquals("Hold OK for the previous chapter")
        holdOk()
        // A press, not a hold, is still the jump of 10 seconds.
        press(Key.DirectionCenter)

        assertEquals(listOf("nextChapter", "previousChapter", "seekBy(-10000)"), chosen)
    }

    private companion object {
        const val LONG_PRESS_MILLIS = 700L
    }
}
