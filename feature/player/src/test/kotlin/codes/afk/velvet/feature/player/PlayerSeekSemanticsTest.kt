package codes.afk.velvet.feature.player

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.printToString
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.model.PictureFit
import codes.afk.velvet.core.playback.PlaybackProgress
import codes.afk.velvet.core.playback.SubtitleCues
import codes.afk.velvet.core.testing.ScreenshotTest
import codes.afk.velvet.feature.player.preview.PhoneSamples
import codes.afk.velvet.feature.player.preview.SampleLevels
import codes.afk.velvet.feature.player.preview.phoneLive
import codes.afk.velvet.feature.player.ui.phone.HEARD_STEP_MS
import codes.afk.velvet.feature.player.ui.phone.PlayerPhoneScreen
import codes.afk.velvet.feature.player.ui.phone.heardPositionMs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * The playhead for a screen reader (#88): the seek bar says where the film is of how long, and seeks when it is set or
 * stepped; the times over it are drawn and say nothing apart from it; and the position's ticks, four a second, change
 * nothing a screen reader reads, which would have Compose compare the whole screen's semantics each time.
 */
@Config(qualifiers = "w873dp-h393dp-land-440dpi")
class PlayerSeekSemanticsTest : ScreenshotTest() {
    private val recorder = RecordingActions()
    private val live = TickingLive()

    private fun show(state: PlayerUiState) {
        compose.setContent {
            VelvetTheme(FormFactor.Phone) { PlayerPhoneScreen(state, live, recorder.actions, SampleLevels) }
        }
        compose.waitForIdle()
    }

    private fun said(text: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, text)

    /** Every node of the screen as a screen reader is given it, in one text. */
    private fun everythingReadable(): String = compose.onRoot(useUnmergedTree = true).printToString(Int.MAX_VALUE)

    @Test
    fun `the seek bar says where the playing film is to the ten seconds, and how long it runs`() {
        show(PhoneSamples.playing)

        compose
            .onNodeWithTag("player:scrub")
            .assert(said("18:10 of 49:16"))
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription))
            .assert(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.ProgressBarRangeInfo,
                    ProgressBarRangeInfo(1_090f, 0f..2_956f, steps = 294),
                )
            )
    }

    @Test
    fun `a film standing still is said to the second`() {
        show(PhoneSamples.paused)

        compose.onNodeWithTag("player:scrub").assert(said("18:12 of 49:16"))
    }

    @Test
    fun `set by a screen reader, the bar seeks there`() {
        show(PhoneSamples.playing)

        compose.onNodeWithTag("player:scrub").performSemanticsAction(SemanticsActions.SetProgress) { it(1_200f) }

        assertEquals(listOf("scrubEnd(1200000)"), recorder.calls)
    }

    @Test
    fun `the times are drawn and say nothing apart from the bar`() {
        show(PhoneSamples.playing)

        compose.onAllNodesWithTag("player:elapsed", useUnmergedTree = true).assertCountEquals(0)
        compose.onAllNodesWithTag("player:remaining", useUnmergedTree = true).assertCountEquals(0)
        assertEquals(-1, everythingReadable().indexOf("18:12"))
    }

    @Test
    fun `the position's ticks change nothing a screen reader reads, until the ten seconds turn`() {
        show(PhoneSamples.playing)
        val before = everythingReadable()

        // A second of ticks inside the same ten seconds (18:12 to 18:13).
        repeat(TICKS) { tick(TICK_MS) }
        assertEquals(before, everythingReadable())

        // The counter counts: past 18:20 the bar says so, once.
        tick(8 * SECOND)
        val after = everythingReadable()
        assertNotEquals(before, after)
        compose.onNodeWithTag("player:scrub").assert(said("18:20 of 49:16"))
    }

    @Test
    fun `what is heard is the position to the second when exact, and to the ten seconds under it while it plays`() {
        assertEquals(1_092_000L, heardPositionMs(1_092_750L, exact = true))
        assertEquals(1_090_000L, heardPositionMs(1_092_750L, exact = false))
        assertEquals(1_090_000L, heardPositionMs(1_099_999L, exact = false))
        assertEquals(0L, heardPositionMs(-5L, exact = false))
        assertEquals(10_000L, HEARD_STEP_MS)
    }

    /** The position moves on [ms], as the engine reports it, and the screen catches up. */
    private fun tick(ms: Long) {
        compose.runOnIdle { live.advance(ms) }
        compose.waitForIdle()
    }

    /** The phone's made-up film, whose position the test moves on ([advance]) as the engine would. */
    private class TickingLive(private val film: PlayerLive = phoneLive()) : PlayerLive {
        private val position = MutableStateFlow(film.progress.value)
        override val progress: StateFlow<PlaybackProgress> = position
        override val cues: StateFlow<SubtitleCues> = film.cues
        override val stillReady: Boolean = film.stillReady
        override val zoom = film.zoom

        fun advance(ms: Long) {
            position.value = position.value.copy(positionMs = position.value.positionMs + ms)
        }

        @Composable override fun Video(fit: PictureFit, modifier: Modifier) = film.Video(fit, modifier)

        @Composable override fun Still(wanted: Boolean, modifier: Modifier) = film.Still(wanted, modifier)

        override fun prepareStill() = film.prepareStill()
    }

    private companion object {
        const val SECOND = 1_000L
        const val TICK_MS = 250L
        const val TICKS = 4
    }
}
