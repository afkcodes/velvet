package codes.afk.velvet.core.designsystem.focus

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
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
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.TvCard
import codes.afk.velvet.core.designsystem.tv.TvCardRow
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.core.testing.pixels
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * A card whose art is in graphics memory (a hardware bitmap: the GPU draws it, software cannot read it) still gets
 * Projector's light: from the small, readable copy its [HaloArt] loads, asked for once, the first time the card is lit.
 * The art itself is never drawn into the light's bitmap, which on a device would crash.
 */
@OptIn(ExperimentalTestApi::class)
@Config(sdk = [28])
class ProjectorHaloArtTest : TvScreenshotTest() {
    private val art = List(CARDS) { UnreadableArt() }
    private val copies = List(CARDS) { RedCopy() }

    private fun show() {
        compose.setContent {
            VelvetTheme(FormFactor.Tv, focusStyle = ProjectorFocusStyle) {
                Column(Modifier.fillMaxSize().background(VelvetColors.page).padding(top = 60.dp)) {
                    TvCardRow(CARDS, key = { it }, modifier = Modifier.testTag("row")) { index ->
                        TvCard(art[index], "Card $index", onClick = {}, halo = copies[index])
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    private fun light(card: Int) {
        compose.onNodeWithContentDescription("Card $card").requestFocus()
        compose.waitForIdle()
        compose.onRoot().captureToImage()
    }

    private fun press(key: Key) {
        compose.onRoot().performKeyInput { pressKey(key) }
        compose.waitForIdle()
        compose.onRoot().captureToImage()
    }

    @Test
    fun aRowThatHasJustArrivedAsksForNoCopy() {
        show()
        compose.onRoot().captureToImage()
        assertEquals(List(CARDS) { 0 }, copies.map { it.asked })
    }

    @Test
    fun aLitCardIsLitFromItsCopyAndItsArtIsNeverReadInSoftware() {
        show()
        light(0)
        assertEquals(listOf(1) + List(CARDS - 1) { 0 }, copies.map { it.asked })
        assertEquals(List(CARDS) { 0 }, art.map { it.readInSoftware })
        // Above the grown card, inside the light: the copy's red, spilled onto the black.
        val card = compose.onNodeWithContentDescription("Card 0").fetchSemanticsNode().boundsInRoot
        val glow = pixels().color(card.center.x.roundToInt(), (card.top - LIGHT_PROBE_PX).roundToInt())
        assertTrue("the light is the copy's red: $glow", glow.red > glow.green + RED_MARGIN)
    }

    @Test
    fun focusComingBackToACardDoesNotAskForItsCopyAgain() {
        show()
        light(0)
        repeat(2) {
            press(Key.DirectionRight)
            press(Key.DirectionLeft)
        }
        assertEquals(listOf(1, 1) + List(CARDS - 2) { 0 }, copies.map { it.asked })
        assertEquals(List(CARDS) { 0 }, art.map { it.readInSoftware })
    }

    /**
     * Art as a hardware bitmap is to software: drawn on screen, flat grey; drawn into a bitmap of its own (the light's
     * copy), counted, as a device would crash there.
     */
    private class UnreadableArt : Painter() {
        var readInSoftware = 0
            private set

        override val intrinsicSize: Size = Size(POSTER_WIDTH_PX, POSTER_HEIGHT_PX)

        override fun DrawScope.onDraw() {
            if (size.maxDimension <= LIGHT_LONG_EDGE_PX) readInSoftware++
            drawRect(Grey)
        }
    }

    /** A small copy all of red, counting how often it is asked for. */
    private class RedCopy : HaloArt {
        var asked = 0
            private set

        override suspend fun small(widthPx: Int, heightPx: Int): ImageBitmap {
            asked++
            val copy = ImageBitmap(widthPx, heightPx)
            val canvas = Canvas(copy)
            CanvasDrawScope().draw(
                DensityOne,
                LayoutDirection.Ltr,
                canvas,
                Size(widthPx.toFloat(), heightPx.toFloat()),
            ) {
                drawRect(Red)
            }
            return copy
        }
    }

    private companion object {
        const val CARDS = 6
        const val POSTER_WIDTH_PX = 300f
        const val POSTER_HEIGHT_PX = 450f

        /** The light's copy is 10 pixels on its long edge; a card is drawn at 200 or more. */
        const val LIGHT_LONG_EDGE_PX = 10f

        /** The grown poster reaches 19 px above where it stood, and its light 40 more. */
        const val LIGHT_PROBE_PX = 30f
        const val RED_MARGIN = 0.1f
        val Grey = Color(0xFF909090)
        val Red = Color(0xFFE02020)
        val DensityOne = Density(1f)
    }
}
