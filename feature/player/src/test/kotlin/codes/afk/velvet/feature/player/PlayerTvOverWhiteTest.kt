package codes.afk.velvet.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetColorScheme
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.model.PictureFit
import codes.afk.velvet.core.testing.Pixels
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.core.testing.pixels
import codes.afk.velvet.feature.player.preview.NoActions
import codes.afk.velvet.feature.player.preview.PlayerSamples
import codes.afk.velvet.feature.player.preview.PreviewLive
import codes.afk.velvet.feature.player.ui.tv.PlayerTvScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * The TV player's controls over the brightest film there is, a frame of pure white, on Android 9 (the Sony Bravia and
 * Fire OS): every word on a control reads at WCAG AA (4.5:1) and every glyph at 3:1, against what is actually drawn
 * under it. Each control carries its own dark (ADR 0020): the buttons' fill, the times' and the chapter's pills. The
 * focused one (Play, as the controls come up) is the exact accent with its words and glyph in the scheme's
 * `onAccentFocus` (ADR 0020, amended 2026-12-07); it still stands out of the white. The title has no box, only the soft
 * shadow under its letters, which darkens the white beside them.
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

    /** A button's words and glyph: over the film at rest, the label's ink on the accent while it has focus. */
    private fun inkOf(tag: String): Color {
        val focused =
            compose.onNodeWithTag(tag).fetchSemanticsNode().config.getOrElse(SemanticsProperties.Focused) {
                false
            }
        return if (focused) VelvetColorScheme.Default.onAccentFocus else Ink
    }

    @Test
    fun theButtonsWordsAndGlyphsReadOnTheirOwnFill() {
        show(PlayerSamples.withChapters)
        val screen = pixels()
        for (tag in Labelled) assertContrast(BODY, inkOf(tag), screen.fillOf(tag), "$tag's words")
        for (tag in Glyphs) assertContrast(LARGE, inkOf(tag), screen.fillOf(tag), "$tag's glyph")
        // A button at rest carries its own dark and stands out of the white beside it; the focused one is the accent.
        val back = bounds("player:seek-back")
        assertContrast(LARGE, screen.fillOf("player:seek-back"), Color.White, "a button at rest against the white")
        assertContrast(
            LARGE,
            screen.fillOf("player:seek-back"),
            screen.at(back.left - EDGE_GAP, back.middle),
            "a button at rest against what is beside it",
        )
        assertEquals(
            "Play, focused",
            VelvetColorScheme.Default.accent.toArgb(),
            screen.fillOf("player:play-pause").toArgb(),
        )
    }

    @Test
    fun theTimesAndTheChapterReadOnTheirOwnPills() {
        show(PlayerSamples.withChapters)
        val screen = pixels()
        // The pills hug what they say: their last column is pill, past the figures.
        for (tag in listOf("player:elapsed", "player:remaining")) {
            val time = bounds(tag)
            assertContrast(BODY, Ink, screen.at(time.right - EDGE_GAP, time.middle), "$tag's pill")
        }
        val chapter = bounds("player:chapter-line")
        assertContrast(BODY, Ink, screen.at(chapter.left - EDGE_GAP, chapter.middle), "the chapter's pill")
    }

    @Test
    fun theTitleAndTheEpisodeStandOnTheShadowUnderTheirLetters() {
        show(PlayerSamples.withChapters)
        val screen = pixels()
        val title = compose.onNodeWithText(PlayerSamples.withChapters.title).getBoundsInRoot()
        val episode = compose.onNodeWithText(checkNotNull(PlayerSamples.withChapters.episode)).getBoundsInRoot()
        for ((what, words) in listOf("the title" to title, "the episode" to episode)) {
            // Beside the words their shadow darkens the white more than the top scrim alone does there.
            val beside = screen.at(words.right + EDGE_GAP, words.middle).luminance()
            val scrimAlone = screen.at(FAR_RIGHT, words.middle).luminance()
            assertTrue("$what: $beside beside it, $scrimAlone with the scrim alone", beside < scrimAlone * SHADOWED)
        }
    }

    @Test
    fun theStepDownsOfferReadsOnItsOwnFill() {
        show(PlayerSamples.stepDownOffer)
        assertContrast(BODY, Ink, pixels().fillOf("player:step-down"), "the offer's words")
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

        /** The words' ink over the film, on every paper. */
        val Ink = VelvetColorScheme.Default.onScrim

        /** Far right, at the title's height: the top scrim over white, with no words near. */
        val FAR_RIGHT = 900.dp

        /** Beside the words their shadow takes at least a twentieth more of the light than the scrim alone. */
        const val SHADOWED = .95f

        /** The bottom row's buttons with words on them. */
        val Labelled = listOf("player:open-subtitles", "player:open-audio", "player:info", "player:open-sources")

        /** The transport's round buttons with only a glyph. */
        val Glyphs = listOf("player:seek-back", "player:play-pause", "player:seek-forward", "player:open-chapters")
    }
}
