package codes.afk.velvet.core.designsystem.focus

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.toArgb
import codes.afk.velvet.core.designsystem.theme.ColorMath
import codes.afk.velvet.core.testing.TvScreenshotTest
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A title's colour is taken once per picture, off the main thread, from the small readable copy its [HaloArt] loads,
 * and kept by the picture's link: a title seen again has it at once, without loading anything.
 */
class TitleTintTest : TvScreenshotTest() {
    private var key by mutableStateOf<String?>(null)
    private lateinit var tint: TitleTint

    /** A small copy of one flat colour, counting how often it is asked for. */
    private class FlatArt(private val rgb: Int) : HaloArt {
        val asked = AtomicInteger()

        override suspend fun small(widthPx: Int, heightPx: Int): ImageBitmap {
            asked.incrementAndGet()
            val bitmap = ImageBitmap(widthPx, heightPx)
            val paint = Paint().apply { color = Color(rgb or (0xFF shl 24)) }
            Canvas(bitmap).drawRect(0f, 0f, widthPx.toFloat(), heightPx.toFloat(), paint)
            return bitmap
        }
    }

    private fun show(art: HaloArt?) {
        compose.setContent { tint = rememberTitleTint(key, art) }
        compose.waitForIdle()
    }

    @Test
    fun aTitlesColourIsTakenFromItsPictureAndReadsUnderWhite() {
        val art = FlatArt(AMBER)
        key = "https://example.test/amber-1.jpg"
        show(art)
        compose.waitUntil { tint.color.isSpecified }
        val rgb = tint.color.toArgb() and 0xFFFFFF
        assertTrue("white on it", ColorMath.contrast(0xFFFFFF, rgb) >= 4.5)
        assertEquals(1, art.asked.get())
    }

    @Test
    fun aTitleSeenAgainHasItsColourAtOnceAndLoadsNothing() {
        val first = FlatArt(BLUE)
        key = "https://example.test/blue-2.jpg"
        show(first)
        compose.waitUntil { tint.color.isSpecified }
        val taken = tint.color
        val second = FlatArt(BLUE)
        key = null
        compose.waitForIdle()
        assertFalse("no title, no colour", tint.color.isSpecified)
        assertEquals(TitleTints.known("https://example.test/blue-2.jpg"), taken)
        assertEquals(0, second.asked.get())
    }

    @Test
    fun aPictureWithNothingVividHasNoColourAndIsNotAskedForAgain() {
        val art = FlatArt(GREY)
        key = "https://example.test/grey-3.jpg"
        show(art)
        compose.waitUntil { TitleTints.known("https://example.test/grey-3.jpg") != null }
        assertFalse(tint.color.isSpecified)
        assertEquals(Color.Unspecified, TitleTints.known("https://example.test/grey-3.jpg"))
    }

    @Test
    fun aTitleWithNoPictureHasNoColour() {
        key = "https://example.test/none-4.jpg"
        show(art = null)
        assertFalse(tint.color.isSpecified)
        assertEquals(null, TitleTints.known("https://example.test/none-4.jpg"))
    }

    @Test
    fun aChangeOfTitleChangesTheColourOfTheSameTint() {
        val art = FlatArt(AMBER)
        key = "https://example.test/amber-5.jpg"
        show(art)
        compose.waitUntil { tint.color.isSpecified }
        val held = tint
        val amber = tint.color
        key = "https://example.test/amber-6.jpg"
        compose.waitForIdle()
        assertTrue("one tint for the screen", held === tint)
        compose.waitUntil { tint.color.isSpecified }
        assertEquals(amber, tint.color)
        assertNotEquals(0, art.asked.get())
    }

    private companion object {
        const val AMBER = 0xF5C044
        const val BLUE = 0x2D5FA8
        const val GREY = 0x808080
    }
}
