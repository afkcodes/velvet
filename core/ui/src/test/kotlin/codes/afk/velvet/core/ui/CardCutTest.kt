package codes.afk.velvet.core.ui

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.Alignment
import androidx.core.graphics.createBitmap
import coil3.size.Size
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/**
 * A TV card's picture as it is cut where it is decoded, since the card draws it with no clip: exactly the card's size,
 * clear outside its rounded corners, the shade at its foot and the hairline at its edge drawn into it.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CardCutTest {
    private val cut = CardCut(RADIUS, Alignment.Center, TileShade, CardRim(HAIRLINE, RIM))

    private fun picture(color: Int): Bitmap = createBitmap(SOURCE_WIDTH, SOURCE_HEIGHT).apply { eraseColor(color) }

    private suspend fun cutOf(color: Int): Bitmap =
        cut.transform(picture(color), Size(WIDTH, HEIGHT)).copy(Bitmap.Config.ARGB_8888, false)

    @Test
    fun aPictureIsCutToTheCardsSizeAndCorners() = runTest {
        val card = cutOf(Color.WHITE)
        assertEquals(WIDTH, card.width)
        assertEquals(HEIGHT, card.height)
        assertEquals("clear outside the corner", 0, Color.alpha(card.getPixel(0, 0)))
        assertEquals("clear outside the corner", 0, Color.alpha(card.getPixel(WIDTH - 1, HEIGHT - 1)))
        assertEquals("whole inside", 255, Color.alpha(card.getPixel(WIDTH / 2, HEIGHT / 2)))
    }

    @Test
    fun theShadeAtTheFootIsInThePicture() = runTest {
        val card = cutOf(Color.WHITE)
        val top = Color.red(card.getPixel(WIDTH / 2, HEIGHT / 4))
        val foot = Color.red(card.getPixel(WIDTH / 2, HEIGHT - RADIUS.toInt()))
        assertEquals("the top is untouched", 255, top)
        assertTrue("the foot is shaded: $foot", foot < top - SHADED)
    }

    @Test
    fun theHairlineIsInThePicture() = runTest {
        val card = cutOf(Color.BLACK)
        val edge = Color.red(card.getPixel(0, HEIGHT / 2))
        val inside = Color.red(card.getPixel(WIDTH / 2, HEIGHT / 2))
        assertEquals(0, inside)
        assertTrue("the edge carries the hairline: $edge", edge > 0)
    }

    private companion object {
        const val SOURCE_WIDTH = 120
        const val SOURCE_HEIGHT = 180
        const val WIDTH = 224
        const val HEIGHT = 336
        const val RADIUS = 24f
        const val RIM = 2f
        const val HAIRLINE = 0x14FFFFFF
        const val SHADED = 100
    }
}
