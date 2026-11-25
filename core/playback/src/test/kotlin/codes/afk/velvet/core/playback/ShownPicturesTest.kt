package codes.afk.velvet.core.playback

import androidx.compose.ui.unit.IntSize
import codes.afk.velvet.core.model.PictureFit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** How large the picture is drawn: the surface's fit in its frame, in the screen's own pixels. */
class ShownPicturesTest {
    private fun layout(width: Int, height: Int, fit: PictureFit, window: IntSize = IntSize(width, height)) =
        PictureLayout().apply {
            frame = IntSize(width, height)
            this.window = window
            this.fit = fit
        }

    private val phone = DisplayModeInfo(1, 1080, 2400, 120f)

    @Test
    fun `on the phone a 4K film fits whole, or fills the width`() {
        val fit = shownPicture(3840, 2160, 1f, layout(2400, 1080, PictureFit.Fit), phone)
        val fill = shownPicture(3840, 2160, 1f, layout(2400, 1080, PictureFit.Fill), phone)

        assertEquals(ShownPicture(1920, 1080, PictureFit.Fit), fit)
        assertEquals(ShownPicture(2400, 1350, PictureFit.Fill), fill)
    }

    @Test
    fun `anamorphic pixels are drawn at their own shape`() {
        // DVD: 720 × 480 of pixels 8:9 wide is 640 × 480 shown, a 4:3 picture fitted to a 1920 × 1080 screen.
        val shown = shownPicture(720, 480, 8f / 9f, layout(1920, 1080, PictureFit.Fit), null)

        assertEquals(ShownPicture(1440, 1080, PictureFit.Fit), shown)
    }

    @Test
    fun `a television with a 1080p window on a 2160p mode draws the picture at the mode's size`() {
        val tv = DisplayModeInfo(2, 3840, 2160, 23.976f)

        val shown = shownPicture(3840, 2160, 1f, layout(1920, 1080, PictureFit.Fit), tv)

        assertEquals(ShownPicture(3840, 2160, PictureFit.Fit), shown)
    }

    @Test
    fun `original size is one pixel of the film to one of the window`() {
        assertEquals(
            ShownPicture(1280, 720, PictureFit.Original),
            shownPicture(1280, 720, 1f, layout(2400, 1080, PictureFit.Original), phone),
        )
    }

    @Test
    fun `nothing is known before the frame is laid out or the film's size is`() {
        assertNull(shownPicture(3840, 2160, 1f, PictureLayout(), phone))
        assertNull(shownPicture(0, 0, 1f, layout(2400, 1080, PictureFit.Fit), phone))
    }
}
