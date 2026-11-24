package codes.afk.velvet.feature.player

import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.testing.Edge
import codes.afk.velvet.core.testing.tapAt
import codes.afk.velvet.core.testing.tapJustInsideTheTarget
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

    @Test
    fun aSpeedDrawn38TallAnswersIn48AndTheNextOneIsTheNextsAcrossTheirGap() {
        show(PhoneSamples.speed)
        compose.tapJustInsideTheTarget(compose.onNodeWithTag("player:speed-1.5"), Edge.Top)
        compose.tapJustInsideTheTarget(compose.onNodeWithTag("player:speed-1.5"), Edge.Bottom)
        assertEquals(listOf("speed(1.5)", "closePanel", "speed(1.5)", "closePanel"), recorder.calls)
    }

    @Test
    fun twoSpeedsSideBySideEachKeepTheirOwnSideOfTheGap() {
        show(PhoneSamples.speed)
        val a = bounds("player:speed-1.25")
        val b = bounds("player:speed-1.5")
        assertEquals(2f, (b.left - a.right).value, 0.5f)
        val middle = (a.top + a.bottom) / 2
        compose.tapAt(a.right - 1.dp, middle)
        compose.tapAt(b.left + 1.dp, middle)
        assertEquals(listOf("speed(1.25)", "closePanel", "speed(1.5)", "closePanel"), recorder.calls)
    }

    @Test
    fun theSidePanelsCloseCircleDrawn36AnswersIn48OnEverySide() {
        show(PhoneSamples.tracksPanel)
        for (edge in Edge.entries) {
            compose.tapJustInsideTheTarget(compose.onNodeWithTag("player:close-panel"), edge)
        }
        assertEquals(List(Edge.entries.size) { "closePanel" }, recorder.calls)
    }

    @Test
    fun theTracksOfASidePanelAreEach48TallAndMeetWithoutAGap() {
        show(PhoneSamples.tracksPanel)
        val off = bounds("panel:off")
        val english = bounds("panel:2-0")
        assertTrue("a choice is ${off.bottom - off.top} tall", (off.bottom - off.top).value >= 47.9f)
        assertEquals(off.bottom.value, english.top.value, 0.1f)
        val x = (off.left + off.right) / 2
        compose.tapAt(x, off.bottom - 1.dp)
        compose.tapAt(x, english.top + 1.dp)
        assertEquals(listOf("subtitle(null)", "subtitle(2, 0)"), recorder.calls)
    }

    @Test
    fun theDelayLinkUnderTheTracksIs48Tall() {
        show(PhoneSamples.tracksPanel)
        val link = compose.onNodeWithText("Subtitle delay").getBoundsInRoot()
        assertTrue("the link is ${link.bottom - link.top} tall", (link.bottom - link.top).value >= 47.9f)
        compose.tapAt((link.left + link.right) / 2, link.bottom - 1.dp)
        compose.tapAt((link.left + link.right) / 2, link.top + 1.dp)
        assertEquals(listOf("open(SubtitleDelay)", "open(SubtitleDelay)"), recorder.calls)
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
