package codes.afk.velvet.core.designsystem.hanji

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.requestFocus
import codes.afk.velvet.core.designsystem.preview.HanjiPhoneAppearanceSample
import codes.afk.velvet.core.designsystem.preview.HanjiPhoneSample
import codes.afk.velvet.core.designsystem.preview.HanjiTvAppearanceSample
import codes.afk.velvet.core.designsystem.preview.HanjiTvSample
import codes.afk.velvet.core.designsystem.preview.PaperSurface
import codes.afk.velvet.core.designsystem.theme.Accent
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.Paper
import codes.afk.velvet.core.testing.PhoneScreenshotTest
import codes.afk.velvet.core.testing.TvScreenshotTest
import org.junit.Test

/**
 * Hanji's parts on TV (960 x 540 dp) on Ink, Charcoal and Paper with three accents, at rest and in the one focus: a
 * button on a title's colour, the ink button, a button with no picture, a segment, a paper and an accent.
 */
@OptIn(ExperimentalTestApi::class)
class HanjiTvScreenshotTest : TvScreenshotTest() {
    private fun show(paper: Paper, accent: Accent, sample: @Composable () -> Unit) {
        compose.setContent { PaperSurface(FormFactor.Tv, paper, accent) { sample() } }
        compose.waitForIdle()
    }

    private fun focus(node: SemanticsNodeInteraction) {
        node.requestFocus()
        compose.waitForIdle()
    }

    @Test
    fun inkAtRest() {
        show(Paper.Ink, Accent.Scarlet) { HanjiTvSample() }
        capture("tv-hanji-ink-rest")
    }

    @Test
    fun aButtonOnTheTitlesColour() {
        show(Paper.Ink, Accent.Scarlet) { HanjiTvSample() }
        focus(compose.onNodeWithTag("button:play"))
        capture("tv-hanji-ink-play-focused")
    }

    @Test
    fun theInkButtonOnTheTitlesColour() {
        show(Paper.Ink, Accent.Scarlet) { HanjiTvSample() }
        focus(compose.onNodeWithTag("button:resume"))
        capture("tv-hanji-ink-resume-focused")
    }

    @Test
    fun charcoalAndAmberAtRest() {
        show(Paper.Charcoal, Accent.Amber) { HanjiTvSample() }
        capture("tv-hanji-charcoal-amber-rest")
    }

    @Test
    fun aButtonWithNoPictureOnPaper() {
        show(Paper.Paper, Accent.Azure) { HanjiTvSample() }
        focus(compose.onNodeWithTag("button:plain"))
        capture("tv-hanji-paper-azure-plain-focused")
    }

    @Test
    fun aSegmentOnPaper() {
        show(Paper.Paper, Accent.Azure) { HanjiTvSample() }
        focus(compose.onAllNodesWithTag("segment:1")[1])
        capture("tv-hanji-paper-azure-segment-focused")
    }

    @Test
    fun appearanceWithCharcoalInFocus() {
        show(Paper.Ink, Accent.Scarlet) { HanjiTvAppearanceSample() }
        focus(compose.onNodeWithTag("paper:Charcoal"))
        capture("tv-hanji-appearance-ink-charcoal-focused")
    }

    @Test
    fun appearanceOnPaperWithAnAccentInFocus() {
        show(Paper.Paper, Accent.Azure) { HanjiTvAppearanceSample() }
        focus(compose.onNodeWithTag("accent:Teal"))
        capture("tv-hanji-appearance-paper-teal-focused")
    }
}

/** Hanji's parts on the phone (412 x 915 dp) on Ink, Charcoal and Paper with three accents, and Appearance's. */
class HanjiPhoneScreenshotTest : PhoneScreenshotTest() {
    private fun show(paper: Paper, accent: Accent, sample: @Composable () -> Unit) {
        compose.setContent { PaperSurface(FormFactor.Phone, paper, accent) { sample() } }
        compose.waitForIdle()
    }

    @Test
    fun inkAndScarlet() {
        show(Paper.Ink, Accent.Scarlet) { HanjiPhoneSample() }
        capture("phone-hanji-ink-scarlet")
    }

    @Test
    fun charcoalAndAmber() {
        show(Paper.Charcoal, Accent.Amber) { HanjiPhoneSample() }
        capture("phone-hanji-charcoal-amber")
    }

    @Test
    fun paperAndAzure() {
        show(Paper.Paper, Accent.Azure) { HanjiPhoneSample() }
        capture("phone-hanji-paper-azure")
    }

    @Test
    fun appearanceOnInk() {
        show(Paper.Ink, Accent.Scarlet) { HanjiPhoneAppearanceSample() }
        capture("phone-hanji-appearance-ink-scarlet")
    }

    @Test
    fun appearanceOnPaper() {
        show(Paper.Paper, Accent.Moss) { HanjiPhoneAppearanceSample() }
        capture("phone-hanji-appearance-paper-moss")
    }
}
