package codes.afk.velvet.core.designsystem.tv

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import codes.afk.velvet.core.designsystem.focus.DepthFocusStyle
import codes.afk.velvet.core.designsystem.focus.FocusStyle
import codes.afk.velvet.core.designsystem.focus.LoupeFocusStyle
import codes.afk.velvet.core.designsystem.focus.ProjectorFocusStyle
import codes.afk.velvet.core.designsystem.preview.PreviewSurface
import codes.afk.velvet.core.designsystem.preview.SampleTints
import codes.afk.velvet.core.designsystem.preview.TvCardsSample
import codes.afk.velvet.core.designsystem.support.TvScreenshotTest
import codes.afk.velvet.core.designsystem.theme.FormFactor
import org.junit.Test

/** The two sample rows in one focus style, at rest, focused mid-row, after a press to the right, and on a wide card. */
@OptIn(ExperimentalTestApi::class)
abstract class TvRowScreenshotTest(private val style: FocusStyle, private val name: String) : TvScreenshotTest() {
    protected fun show() {
        compose.setContent {
            PreviewSurface(FormFactor.Tv, tint = SampleTints[0], focusStyle = style) { TvCardsSample() }
        }
        compose.waitForIdle()
    }

    protected fun focus(description: String) {
        compose.onNodeWithContentDescription(description).requestFocus()
        compose.waitForIdle()
    }

    protected fun pressRight() {
        compose.onRoot().performKeyInput { pressKey(Key.DirectionRight) }
    }

    @Test
    fun rest() {
        show()
        capture("tv-row-$name-rest")
    }

    @Test
    fun focusedMidRow() {
        show()
        focus("Poster 3")
        capture("tv-row-$name-focused")
    }

    @Test
    fun afterARightPress() {
        show()
        focus("Poster 2")
        pressRight()
        compose.waitForIdle()
        capture("tv-row-$name-moved-right")
    }

    @Test
    fun wideCardFocused() {
        show()
        focus("Episode 1")
        capture("tv-row-$name-wide-focused")
    }
}

class ProjectorRowScreenshotTest : TvRowScreenshotTest(ProjectorFocusStyle, "projector")

class LoupeRowScreenshotTest : TvRowScreenshotTest(LoupeFocusStyle, "loupe") {
    @Test
    fun midGlide() {
        show()
        focus("Poster 2")
        compose.mainClock.autoAdvance = false
        pressRight()
        compose.mainClock.advanceTimeBy(GLIDE_HALF_MILLIS)
        capture("tv-row-loupe-mid-glide")
    }

    private companion object {
        const val GLIDE_HALF_MILLIS = 100L
    }
}

class DepthRowScreenshotTest : TvRowScreenshotTest(DepthFocusStyle, "depth") {
    @Test
    fun midArrival() {
        show()
        focus("Poster 2")
        compose.mainClock.autoAdvance = false
        pressRight()
        compose.mainClock.advanceTimeBy(ARRIVAL_MILLIS)
        capture("tv-row-depth-arrival")
    }

    @Test
    fun midArrivalAfterAPressToTheLeft() {
        show()
        focus("Poster 3")
        pressRight()
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        compose.onRoot().performKeyInput { pressKey(Key.DirectionLeft) }
        compose.mainClock.advanceTimeBy(ARRIVAL_MILLIS)
        capture("tv-row-depth-arrival-moving-left")
    }

    private companion object {
        const val ARRIVAL_MILLIS = 32L
    }
}
