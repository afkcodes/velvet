package codes.afk.velvet.feature.player

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.DpRect
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.playback.StyledRun
import codes.afk.velvet.core.playback.SubtitleCue
import codes.afk.velvet.core.testing.ScreenshotTest
import codes.afk.velvet.core.testing.allowWindowBlurs
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.feature.player.preview.NoActions
import codes.afk.velvet.feature.player.preview.PhoneSamples
import codes.afk.velvet.feature.player.preview.SampleLevels
import codes.afk.velvet.feature.player.preview.phoneLive
import codes.afk.velvet.feature.player.ui.phone.PlayerPhoneScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * The subtitles in landscape while a menu's panel stands over the film's end: they keep to the film beside it, centred
 * there, and as the panel slides in or out their lines are only ever broken as they are with the panel away or at rest,
 * the one layout crossfading into the other, so no word jumps from line to line. On the POCO turned on its side.
 */
@Config(qualifiers = "w873dp-h393dp-land-440dpi")
class PlayerSubtitlesBesideThePanelTest : ScreenshotTest() {
    private val film = PhoneSamples.playing.copy(controlsVisible = false)
    private var state by mutableStateOf(film)

    @Before
    fun glassAndArt() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
        allowWindowBlurs()
    }

    private fun show(shown: PlayerUiState, cue: SubtitleCue.Text) {
        state = shown
        compose.setContent {
            VelvetTheme(FormFactor.Phone) { PlayerPhoneScreen(state, phoneLive(cue), NoActions, SampleLevels) }
        }
        compose.waitForIdle()
    }

    private fun DpRect.centre(): Float = (left.value + right.value) / 2f

    @Test
    fun aLongTwoLineSubtitleStandsInTheFilmBesideThePanel() {
        show(PhoneSamples.tracksPanel, TwoLines)

        val panel = compose.onNodeWithTag("sheet").getBoundsInRoot()
        val words = compose.onNode(wordsBeside(TWO_LINES_FIRST), useUnmergedTree = true).getBoundsInRoot()
        assertTrue("${words.right} over the panel at ${panel.left}", words.right <= panel.left)
        assertEquals(panel.left.value / 2f, words.centre(), 1f)
        capture("phone-player-subtitles-panel")
    }

    @Test
    fun throughTheSlideEveryLayoutBreaksItsLinesAsOneOfTheTwoSettledLayoutsDoes() {
        show(film, OneLongLine)
        val whole = breaks().single()
        state = PhoneSamples.tracksPanel
        compose.waitForIdle()
        val settled = breaks().toSet()
        assertEquals("the whole layout and the one beside the panel: $settled", 2, settled.size)
        assertTrue(whole in settled)
        assertNotEquals("the line breaks otherwise beside the panel", whole, (settled - setOf(whole)).single())

        state = film
        compose.waitForIdle()
        assertSlideKeeps(settled) { state = PhoneSamples.tracksPanel }
        assertSlideKeeps(settled) { state = film }
        assertEquals(listOf(whole), breaks())
    }

    /** Frame by frame through the slide [move] starts, every layout drawn breaks its lines as one of [settled] does. */
    private fun assertSlideKeeps(settled: Set<List<Int>>, move: () -> Unit) {
        compose.mainClock.autoAdvance = false
        move()
        repeat(FRAMES) { frame ->
            compose.mainClock.advanceTimeByFrame()
            breaks().forEach { assertTrue("frame $frame broke its lines at $it, not as $settled", it in settled) }
        }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
    }

    /** Where each laid-out subtitle's lines end, one list for each layout of it there is. */
    private fun breaks(): List<List<Int>> =
        compose.onAllNodes(hasText(LONG_LINE), useUnmergedTree = true).fetchSemanticsNodes().map { node ->
            val layouts = mutableListOf<TextLayoutResult>()
            node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
            val layout = layouts.single()
            List(layout.lineCount) { layout.getLineEnd(it) }
        }

    /** The subtitle's words in the layout beside the panel. */
    private fun wordsBeside(first: String): SemanticsMatcher =
        hasText(first, substring = true) and hasAnyAncestor(hasTestTag("subtitles:beside"))

    private companion object {
        const val TWO_LINES_FIRST = "You were told to wait here, Lamb."

        /** Two long lines, each as much as the film beside the panel holds on one line. */
        val TwoLines = SubtitleCue.Text(listOf(StyledRun("$TWO_LINES_FIRST\nCoe is in the perpetuity wing.")))

        /** One long line: two lines across the whole film, three beside the panel. */
        const val LONG_LINE =
            "You were told to wait here, Lamb, until Coe comes back from the far end of the perpetuity wing."
        val OneLongLine = SubtitleCue.Text(listOf(StyledRun(LONG_LINE)))

        /** Longer than the panel's slide on the sheet's spring. */
        const val FRAMES = 60
    }
}
