package codes.afk.velvet.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.model.PictureFit
import codes.afk.velvet.core.testing.Pixels
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.core.testing.pixels
import codes.afk.velvet.feature.player.preview.NoActions
import codes.afk.velvet.feature.player.preview.PlayerSamples
import codes.afk.velvet.feature.player.preview.PreviewLive
import codes.afk.velvet.feature.player.ui.tv.PlayerTvScreen
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * The TV player's controls over the brightest film there is, a frame of pure white, on Android 9 (the Sony Bravia and
 * Fire OS): every word on them reads at WCAG AA (4.5:1) and every glyph at 3:1, against what is actually drawn under
 * it. The buttons' own fill carries their words and glyphs; the shades carry the times, the chapter line and the title.
 */
@Config(sdk = [28])
class PlayerTvOverWhiteTest : TvScreenshotTest() {
    private fun show(state: PlayerUiState) {
        compose.setContent { VelvetTheme(FormFactor.Tv) { PlayerTvScreen(state, WhiteFilm(), NoActions) } }
        compose.waitForIdle()
    }

    private fun Dp.px(): Int = (value * DENSITY).toInt()

    private fun bounds(tag: String): DpRect = compose.onNodeWithTag(tag).getBoundsInRoot()

    private fun Pixels.at(x: Dp, y: Dp): Color = color(x.px(), y.px())

    /** A button's fill: inside its shape, left of its glyph, at its middle. */
    private fun Pixels.fillOf(tag: String): Color = bounds(tag).let { at(it.left + FILL_INSET, it.middle) }

    @Test
    fun theButtonsWordsAndGlyphsReadOnTheirOwnFill() {
        show(PlayerSamples.withChapters)
        val screen = pixels()
        for (tag in Labelled) assertContrast(BODY, VelvetColors.fg, screen.fillOf(tag), "$tag's words")
        for (tag in Glyphs) assertContrast(LARGE, VelvetColors.fg, screen.fillOf(tag), "$tag's glyph")
        val play = bounds("player:play-pause")
        // Play is the one white button: its glyph is dark on it, and the button itself stands out of the shade.
        assertContrast(LARGE, VelvetColors.onAction, screen.fillOf("player:play-pause"), "Play's glyph")
        assertContrast(
            LARGE,
            screen.fillOf("player:play-pause"),
            screen.at(play.right + EDGE_GAP, play.middle),
            "Play against the shade",
        )
    }

    @Test
    fun theTimesAndTheChapterLineReadOnTheShade() {
        show(PlayerSamples.withChapters)
        val screen = pixels()
        // The times are left-aligned in their boxes, which are wider than they are: their last column is bare shade.
        for (tag in listOf("player:elapsed", "player:remaining")) {
            val time = bounds(tag)
            assertContrast(BODY, VelvetColors.fg2, screen.at(time.right - EDGE_GAP, time.middle), "$tag's ground")
        }
        val line = bounds("player:chapter-line")
        assertContrast(
            BODY,
            VelvetColors.fg2,
            screen.at(line.right - EDGE_GAP, line.middle),
            "the chapter line's ground",
        )
    }

    @Test
    fun theTitleAndTheEpisodeReadOnTheTopShade() {
        show(PlayerSamples.withChapters)
        val screen = pixels()
        val title = compose.onNodeWithText(PlayerSamples.withChapters.title).getBoundsInRoot()
        assertContrast(BODY, VelvetColors.fg, screen.at(title.right + EDGE_GAP, title.middle), "the title's ground")
        val episode = compose.onNodeWithText(checkNotNull(PlayerSamples.withChapters.episode)).getBoundsInRoot()
        assertContrast(
            BODY,
            VelvetColors.fg2,
            screen.at(episode.right + EDGE_GAP, episode.middle),
            "the episode's ground",
        )
    }

    @Test
    fun theStepDownsOfferReadsOnItsOwnFill() {
        show(PlayerSamples.stepDownOffer)
        assertContrast(BODY, VelvetColors.fg, pixels().fillOf("player:step-down"), "the offer's words")
    }

    @Test
    fun controlsOverWhiteScreenshot() {
        show(PlayerSamples.withChapters)
        capture("tv-player-controls-white-api28")
    }

    private val DpRect.middle: Dp
        get() = (top + bottom) / 2

    private fun assertContrast(minimum: Float, ink: Color, surface: Color, what: String) {
        val ratio = contrast(ink, surface)
        assertTrue("$what: $ink over $surface is $ratio:1, needs $minimum:1", ratio >= minimum)
    }

    /** WCAG 2 contrast of [ink] (which may be translucent) over [surface]. */
    private fun contrast(ink: Color, surface: Color): Float {
        val a = ink.compositeOver(surface).luminance()
        val b = surface.luminance()
        return (maxOf(a, b) + LUMINANCE_FLARE) / (minOf(a, b) + LUMINANCE_FLARE)
    }

    /** The sample player with its film a frame of pure white. */
    private class WhiteFilm(private val base: PreviewLive = PreviewLive()) : PlayerLive by base {
        @Composable
        override fun Video(fit: PictureFit, modifier: Modifier) {
            Box(modifier.background(Color.White))
        }
    }

    private companion object {
        const val DENSITY = 2f
        val FILL_INSET = 6.dp
        val EDGE_GAP = 4.dp
        const val BODY = 4.5f
        const val LARGE = 3f
        const val LUMINANCE_FLARE = .05f

        /** The bottom row's buttons with words on them. */
        val Labelled = listOf("player:open-subtitles", "player:open-audio", "player:info", "player:open-sources")

        /** The transport's round buttons with only a glyph, Play apart. */
        val Glyphs = listOf("player:seek-back", "player:seek-forward", "player:open-chapters")
    }
}
