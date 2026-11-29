package codes.afk.velvet.feature.player

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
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
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * The subtitles in landscape while a menu's panel stands over the film's end: they keep to the film beside it, centred
 * there, following the panel's slide frame by frame and back when it goes, on the POCO turned on its side.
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

    private fun show(shown: PlayerUiState) {
        state = shown
        compose.setContent {
            VelvetTheme(FormFactor.Phone) { PlayerPhoneScreen(state, phoneLive(LongCue), NoActions, SampleLevels) }
        }
        compose.waitForIdle()
    }

    /** The subtitle's words, where they are drawn. */
    private fun words(): DpRect =
        compose.onNodeWithText(FIRST, substring = true, useUnmergedTree = true).getBoundsInRoot()

    private fun DpRect.centre(): Float = (left.value + right.value) / 2f

    @Test
    fun aLongTwoLineSubtitleStandsInTheFilmBesideThePanel() {
        show(PhoneSamples.tracksPanel)

        val panel = compose.onNodeWithTag("sheet").getBoundsInRoot()
        val words = words()
        assertTrue("${words.right} over the panel at ${panel.left}", words.right <= panel.left)
        assertEquals(panel.left.value / 2f, words.centre(), 1f)
        capture("phone-player-subtitles-panel")
    }

    @Test
    fun theyFollowThePanelAsItSlidesInNeverJumpingAndGoBackAsItGoes() {
        show(film)
        val screen = compose.onRoot().getBoundsInRoot()
        val alone = words().centre()
        assertEquals(screen.centre(), alone, 1f)

        compose.mainClock.autoAdvance = false
        state = PhoneSamples.tracksPanel
        val opening = centresOverFrames()
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        val beside = words().centre()
        assertEquals(compose.onNodeWithTag("sheet").getBoundsInRoot().left.value / 2f, beside, 1f)
        assertSlides(opening, from = alone, to = beside)

        compose.mainClock.autoAdvance = false
        state = film
        val closing = centresOverFrames()
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertEquals(alone, words().centre(), 1f)
        assertSlides(closing, from = beside, to = alone)
    }

    /** Where the words' centre stands at each frame of the panel's slide. */
    private fun centresOverFrames(): List<Float> =
        List(FRAMES) {
            compose.mainClock.advanceTimeByFrame()
            words().centre()
        }

    /** The words went [from] one place [to] the other in one direction, a little each frame, never in one step. */
    private fun assertSlides(centres: List<Float>, from: Float, to: Float) {
        val way = to - from
        val steps = (listOf(from) + centres).zipWithNext { a, b -> b - a }
        assertTrue("they moved: $centres", steps.count { abs(it) > 1f } >= MOVING_FRAMES)
        steps.forEach { step ->
            assertTrue("a step back in $steps", step * way >= -1f)
            assertTrue("a jump of $step of $way in $steps", abs(step) <= abs(way) * MOST_OF_THE_WAY_A_FRAME)
        }
    }

    private companion object {
        const val FIRST = "You were told to wait here, Lamb."

        /** Two long lines, each as much as the film beside the panel holds on one line. */
        val LongCue = SubtitleCue.Text(listOf(StyledRun("$FIRST\nCoe is in the perpetuity wing.")))

        /** Longer than the panel's slide on the sheet's spring. */
        const val FRAMES = 60

        /** A slide takes several frames... */
        const val MOVING_FRAMES = 4

        /** ...and none of them takes the words more than this share of the way. */
        const val MOST_OF_THE_WAY_A_FRAME = .25f
    }
}
