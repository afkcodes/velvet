package codes.afk.velvet.feature.player

import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.testing.tapAt
import codes.afk.velvet.feature.player.preview.PhoneSamples
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The player's small controls on the phone answer a thumb in 48 dp each way, drawn where the mock has them. A tap 1 dp
 * inside the edge of the 48 dp square centred on a control, past what it draws, does what the control does; where two
 * meet, the tap on one's side of the line between them is that one's; and a row of a stack with no gap is itself 48
 * tall, since there is no room for its target to be more.
 */
class PlayerTouchTargetsTest : PhonePlayerTouchTest() {
    private fun bounds(tag: String) = compose.onNodeWithTag(tag).getBoundsInRoot()

    /** Two rows of a stack with no gap: each at least 48 tall, meeting on one line. */
    private fun assertMeetTall(upper: String, lower: String) {
        val a = bounds(upper)
        val b = bounds(lower)
        assertTrue("$upper is ${a.bottom - a.top} tall", (a.bottom - a.top).value >= 47.9f)
        assertTrue("$lower is ${b.bottom - b.top} tall", (b.bottom - b.top).value >= 47.9f)
        assertEquals(a.bottom.value, b.top.value, 0.1f)
    }

    @Test
    fun twoSpeedsOnTheSheetAreEachAtLeast48TallAndATapJustAboveTheirLineIsTheUppers() {
        show(PhoneSamples.speed)
        assertMeetTall("sheet:choice:1.25×", "sheet:choice:1.5×")
        val a = bounds("sheet:choice:1.25×")
        compose.tapAt((a.left + a.right) / 2, a.bottom - 1.dp)
        assertEquals(listOf("speed(1.25)", "closePanel"), recorder.calls)
    }

    @Test
    fun aTapJustBelowTheLineBetweenTwoSpeedsIsTheLowers() {
        show(PhoneSamples.speed)
        val b = bounds("sheet:choice:1.5×")
        compose.tapAt((b.left + b.right) / 2, b.top + 1.dp)
        assertEquals(listOf("speed(1.5)", "closePanel"), recorder.calls)
    }

    @Test
    fun theTracksOnTheSheetAreEachAtLeast48TallAndMeetWithoutAGap() {
        show(PhoneSamples.tracksPanel)
        assertMeetTall("sheet:choice:Off", "sheet:choice:English · SRT")
        val off = bounds("sheet:choice:Off")
        compose.tapAt((off.left + off.right) / 2, off.bottom - 1.dp)
        assertEquals(listOf("subtitle(null)", "closePanel"), recorder.calls)
    }

    @Test
    fun theDelayRowUnderTheTracksAnswersAcrossItsWholeHeight() {
        show(PhoneSamples.tracksPanel)
        compose.onNodeWithTag("sheet:action:Subtitle delay").performScrollTo()
        compose.waitForIdle()
        val row = bounds("sheet:action:Subtitle delay")
        assertTrue("the row is ${row.bottom - row.top} tall", (row.bottom - row.top).value >= 47.9f)
        compose.tapAt((row.left + row.right) / 2, row.bottom - 1.dp)
        compose.tapAt((row.left + row.right) / 2, row.top + 1.dp)
        assertEquals(listOf("open(SubtitleDelay)", "open(SubtitleDelay)"), recorder.calls)
    }

    @Test
    fun theDelaysStepsDrawn40AnswerA48DpThumbTo1DpInsideEachEdge() {
        show(PhoneSamples.audioDelay)
        // The step's target is its 48 dp square, the 40 dp circle drawn in its middle.
        val step = bounds("player:delay-Later")
        assertEquals(48f, (step.right - step.left).value, 0.1f)
        assertEquals(48f, (step.bottom - step.top).value, 0.1f)
        val middleX = (step.left + step.right) / 2
        val middleY = (step.top + step.bottom) / 2
        compose.tapAt(step.left + 1.dp, middleY)
        compose.tapAt(step.right - 1.dp, middleY)
        compose.tapAt(middleX, step.top + 1.dp)
        compose.tapAt(middleX, step.bottom - 1.dp)
        assertEquals(List(4) { "audioDelay(1)" }, recorder.calls)
    }

    /** A pill laid out in 48 dp: its box is 48 tall, and a tap 1 dp inside the top edge, past the drawing, answers. */
    private fun assertTargetAnswersAtItsTop(tag: String, call: String) {
        val box = bounds(tag)
        assertTrue("$tag is ${box.bottom - box.top} tall", (box.bottom - box.top).value >= 47.9f)
        compose.tapAt((box.left + box.right) / 2, box.top + 1.dp)
        assertEquals(listOf(call), recorder.calls)
        recorder.calls.clear()
    }

    @Test
    fun theResumePillsDrawn46TallAreLaidOutIn48() {
        show(PhoneSamples.resume)
        assertTargetAnswersAtItsTop("player:resume-from", "resume")
        assertTargetAnswersAtItsTop("player:start-over", "startOver")
    }

    @Test
    fun theUpNextPillsDrawn40TallAreLaidOutIn48() {
        show(PhoneSamples.upNext)
        assertTargetAnswersAtItsTop("player:play-next", "playNext")
        assertTargetAnswersAtItsTop("player:watch-credits", "watchCredits")
    }

    @Test
    fun theSkipPillDrawn44TallAnswersIn48AboveItsFootLine() {
        show(PhoneSamples.skipIntro)
        val target = compose.onNodeWithText("Skip intro").getBoundsInRoot()
        val drawn = bounds("player:skip")
        assertTrue("the target is ${target.bottom - target.top} tall", (target.bottom - target.top).value >= 47.9f)
        assertEquals(drawn.bottom.value, target.bottom.value, 0.1f)
        compose.tapAt((target.left + target.right) / 2, target.top + 1.dp)
        assertEquals(listOf("skip"), recorder.calls)
    }
}
