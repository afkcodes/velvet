package codes.afk.velvet.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import codes.afk.velvet.core.designsystem.theme.VelvetMotion
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.feature.home.ui.tv.WordsFade
import org.junit.Assert.assertEquals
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

    /**
     * The hero's first words are laid out off the main thread, so they come a frame or two after the screen: over none,
     * they are simply there, as before, and only words that replace words fade.
     */
    @Test
    fun theFirstWordsOverNoneAreSimplyThere() {
        var words by mutableStateOf<String?>(null)
        compose.setContent {
            WordsFade(words, Modifier.background(Color.Black).testTag("words")) {
                if (it != null) BasicText(it, color = { Color.White })
            }
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread {
            words = HARBOUR
            Snapshot.sendApplyNotifications()
        }
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeByFrame()
        assertEquals("whole on the frame they come", 255, brightest())

        compose.runOnUiThread {
            words = CURRENT
            Snapshot.sendApplyNotifications()
        }
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeByFrame()
        // Words that replace words fade: both are on screen.
        compose.onAllNodesWithText(HARBOUR).assertCountEquals(1)
        compose.onAllNodesWithText(CURRENT).assertCountEquals(1)
    }

    /** The brightest channel of the words drawn now. */
    private fun brightest(): Int {
        val image = compose.onNodeWithTag("words").captureToImage().asAndroidBitmap()
        var most = 0
        for (y in 0 until image.height) for (x in 0 until image.width) most = maxOf(most, image.getPixel(x, y) and 0xFF)
        return most
    }

    private companion object {
        const val HARBOUR = "Harbour Lights"
        const val CURRENT = "Slow Current"
    }
}
