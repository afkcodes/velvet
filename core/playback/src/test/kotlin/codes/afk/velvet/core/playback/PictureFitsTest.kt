package codes.afk.velvet.core.playback

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.ContentScale
import codes.afk.velvet.core.model.PictureFit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class PictureFitsTest {
    /** The POCO in landscape, in pixels. */
    private val screen = Size(2400f, 1080f)

    /** A 16:9 frame, as a scope film is often mastered: the picture inside it is 2.39:1, with bars in the file. */
    private val frame = Size(1920f, 1080f)

    @Test
    fun fitFillAndOriginalAreComposesOwn() {
        assertSame(ContentScale.Fit, PictureFit.Fit.contentScale())
        assertSame(ContentScale.Crop, PictureFit.Fill.contentScale())
        assertSame(ContentScale.None, PictureFit.Original.contentScale())
    }

    @Test
    fun cropToScopeFitsTheFramesScopePartWhole() {
        val scale = PictureFit.Crop239.contentScale().computeScaleFactor(frame, screen)
        // The scope part is 1920 x 803: fitted to 2400 wide it is 1004 tall, inside the screen's 1080.
        assertEquals(1.25f, scale.scaleX, .001f)
        assertEquals(scale.scaleX, scale.scaleY, 0f)
        // So the 1080 frame is 1350 tall: its own bars go past the screen.
        assertEquals(1350f, frame.height * scale.scaleY, .5f)
    }

    @Test
    fun cropToScopeOfAFrameAlreadyThatWideIsAPlainFit() {
        val scope = Size(1920f, 803f)
        val crop = PictureFit.Crop239.contentScale().computeScaleFactor(scope, screen)
        val fit = ContentScale.Fit.computeScaleFactor(scope, screen)
        assertEquals(fit.scaleX, crop.scaleX, .001f)
        assertEquals(fit.scaleY, crop.scaleY, .001f)
    }

    @Test
    fun stretchDrawsAnyPictureIntoTheLargest16By9Box() {
        val square = Size(1000f, 1000f)
        val scale = PictureFit.Stretch169.contentScale().computeScaleFactor(square, screen)
        assertEquals(1920f, square.width * scale.scaleX, .5f)
        assertEquals(1080f, square.height * scale.scaleY, .5f)
    }

    @Test
    fun aPictureWithNoSizeYetIsLeftAlone() {
        val none = PictureFit.Crop239.contentScale().computeScaleFactor(Size.Zero, screen)
        assertEquals(1f, none.scaleX, 0f)
        assertEquals(1f, PictureFit.Stretch169.contentScale().computeScaleFactor(Size.Zero, screen).scaleY, 0f)
    }
}
