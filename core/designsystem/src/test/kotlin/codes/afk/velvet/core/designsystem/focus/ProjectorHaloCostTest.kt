package codes.afk.velvet.core.designsystem.focus

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.TvCard
import codes.afk.velvet.core.designsystem.tv.TvCardRow
import codes.afk.velvet.core.testing.TvScreenshotTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * What Projector's light costs the main thread on a TV below Android 12 (no `RenderEffect`): its only picture work is a
 * tiny blurred copy of a card's art (13 by 16 pixels for a poster, 16 by 12 for a wide card), made while drawing. It is
 * made once for a card the first time the card is lit, kept across every frame of the light's fade and across focus
 * coming back, and never made for a card that has not had focus: a Home that has just arrived makes none, and moving
 * along a row makes one per card reached (a card that scrolls out of the row and back is a new card, and makes one
 * again).
 */
@OptIn(ExperimentalTestApi::class)
@Config(sdk = [28])
class ProjectorHaloCostTest : TvScreenshotTest() {
    private val art = List(CARDS) { CountingArt() }

    private fun show() {
        compose.setContent {
            VelvetTheme(FormFactor.Tv, focusStyle = ProjectorFocusStyle) {
                Column(Modifier.fillMaxSize().background(VelvetColors.page).padding(top = 40.dp)) {
                    TvCardRow(CARDS, key = { it }, modifier = Modifier.testTag("row")) { index ->
                        TvCard(art[index], "Card $index", onClick = {})
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    /**
     * Lets the light's whole fade play and draws the screen every few frames of it, as a device draws each one (the
     * test's window draws only when a picture of it is taken).
     */
    private fun playTheLight() {
        compose.mainClock.autoAdvance = false
        repeat(LIGHT_FRAMES / FRAMES_PER_DRAW) {
            repeat(FRAMES_PER_DRAW) { compose.mainClock.advanceTimeByFrame() }
            compose.onRoot().captureToImage()
        }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.onRoot().captureToImage()
    }

    private fun press(key: Key) {
        compose.onRoot().performKeyInput { pressKey(key) }
        playTheLight()
    }

    @Test
    fun aRowThatHasJustArrivedMakesNoLight() {
        show()
        playTheLight()
        assertEquals(List(CARDS) { 0 }, art.map { it.copies })
    }

    @Test
    fun aLitCardMakesItsLightOnceForEveryFrameOfItsFade() {
        show()
        compose.onNodeWithContentDescription("Card 0").requestFocus()
        playTheLight()
        assertEquals(listOf(1) + List(CARDS - 1) { 0 }, art.map { it.copies })
    }

    @Test
    fun focusComingBackToACardUsesTheLightItAlreadyMade() {
        show()
        compose.onNodeWithContentDescription("Card 0").requestFocus()
        playTheLight()
        repeat(2) {
            press(Key.DirectionRight)
            press(Key.DirectionLeft)
        }
        assertEquals(listOf(1, 1) + List(CARDS - 2) { 0 }, art.map { it.copies })
    }

    @Test
    fun movingAlongTheRowMakesOneLightForEachCardFocusReaches() {
        show()
        compose.onNodeWithContentDescription("Card 0").requestFocus()
        playTheLight()
        repeat(REACHED - 1) { press(Key.DirectionRight) }
        assertEquals(List(REACHED) { 1 } + List(CARDS - REACHED) { 0 }, art.map { it.copies })
    }

    /**
     * A poster's art as a decoded picture reports it, flat grey, that counts how often it is drawn as small as the
     * light's copy: each time is one copy made.
     */
    private class CountingArt : Painter() {
        var copies = 0
            private set

        override val intrinsicSize: Size = Size(POSTER_WIDTH_PX, POSTER_HEIGHT_PX)

        override fun DrawScope.onDraw() {
            if (size.maxDimension <= LIGHT_LONG_EDGE_PX) copies++
            drawRect(Grey)
        }
    }

    private companion object {
        const val CARDS = 12

        /** The light fades in over 700 ms after 50: 60 frames of 16 ms see it whole. */
        const val LIGHT_FRAMES = 60
        const val FRAMES_PER_DRAW = 4

        /** How many cards along the row focus is moved to, the first included. */
        const val REACHED = 5
        const val POSTER_WIDTH_PX = 300f
        const val POSTER_HEIGHT_PX = 450f

        /** The light's copy is 10 pixels on its long edge (inside a clear frame); a card is drawn at 200 or more. */
        const val LIGHT_LONG_EDGE_PX = 10f
        val Grey = Color(0xFF909090)
    }
}
