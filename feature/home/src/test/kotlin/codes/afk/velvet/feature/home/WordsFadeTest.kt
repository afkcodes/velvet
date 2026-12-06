package codes.afk.velvet.feature.home

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import codes.afk.velvet.core.designsystem.theme.VelvetMotion
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.feature.home.ui.tv.WordsFade
import org.junit.Test

/** The hero's words as the title changes: the new come in as the old go out, and what has gone out is dropped. */
class WordsFadeTest : TvScreenshotTest() {
    private var title by mutableStateOf(HARBOUR)

    private fun show() {
        compose.setContent { WordsFade(title) { BasicText(it) } }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
    }

    // Written from the test, outside any composition: the screen hears of it once the change is announced.
    private fun change(to: String) = compose.runOnUiThread {
        title = to
        Snapshot.sendApplyNotifications()
    }

    private fun wait(millis: Int) = compose.mainClock.advanceTimeBy(millis.toLong())

    private fun shown(words: String) = compose.onAllNodesWithText(words).fetchSemanticsNodes().size

    @Test
    fun theOldWordsGoOutAsTheNewComeInAndAreThenDropped() {
        show()
        change(CURRENT)
        wait(VelvetMotion.ArtMillis / 2)
        compose.onAllNodesWithText(HARBOUR).assertCountEquals(1)
        compose.onAllNodesWithText(CURRENT).assertCountEquals(1)

        wait(VelvetMotion.ArtMillis)
        compose.onAllNodesWithText(HARBOUR).assertCountEquals(0)
        compose.onAllNodesWithText(CURRENT).assertCountEquals(1)
    }

    @Test
    fun wordsThatComeBackMidFadeAreTheOnesLeft() {
        show()
        change(CURRENT)
        wait(VelvetMotion.ArtMillis / 3)
        check(shown(CURRENT) == 1)
        change(HARBOUR)
        wait(VelvetMotion.ArtMillis * 2)
        compose.onAllNodesWithText(HARBOUR).assertCountEquals(1)
        compose.onAllNodesWithText(CURRENT).assertCountEquals(0)
    }

    private companion object {
        const val HARBOUR = "Harbour Lights"
        const val CURRENT = "Slow Current"
    }
}
