package codes.afk.velvet.core.playback

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.IntSize
import codes.afk.velvet.core.model.PictureFit
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * How Fit sizes a film with bars in its frame: the picture, not the frame, fitted whole to the screen. On the POCO's
 * 20:9 screen a scope film fills the width; on a 16:9 screen, and for a frame with no bars, nothing changes.
 */
class PictureZoomTest {
    private val phone = Size(2400f, 1080f)
    private val television = Size(1920f, 1080f)

    /** A 16:9 frame as Fit lays it on the phone (by its height) and on a 16:9 screen (all of it). */
    private val frameOnPhone = Size(1920f, 1080f)
    private val frameOnTelevision = Size(1920f, 1080f)

    @Test
    fun `on a 20 by 9 phone a scope film's picture fills the width, the bars past the screen's edges`() {
        val zoom = pictureZoom(frameOnPhone, phone, SCOPE.width, SCOPE.height)

        assertEquals(1.25f, zoom, DELTA)
        // The picture is drawn 2400 × 1004: the whole width, and the whole picture, inside 1080 lines.
        assertEquals(2400f, frameOnPhone.width * SCOPE.width * zoom, 1f)
        assertEquals(1004f, frameOnPhone.height * SCOPE.height * zoom, 1f)
    }

    @Test
    fun `on a 16 by 9 screen a scope film in a 16 by 9 frame stays as it is`() {
        assertEquals(1f, pictureZoom(frameOnTelevision, television, SCOPE.width, SCOPE.height), DELTA)
    }

    @Test
    fun `a frame with no bars stays as it is, on either screen`() {
        assertEquals(1f, pictureZoom(frameOnPhone, phone, 1f, 1f), DELTA)
        assertEquals(1f, pictureZoom(frameOnTelevision, television, 1f, 1f), DELTA)
    }

    @Test
    fun `a 4 by 3 film pillarboxed at 16 by 9 stays as it is on a wider screen`() {
        // Its picture is already as tall as the phone's screen.
        assertEquals(1f, pictureZoom(frameOnPhone, phone, PILLARBOX.width, PILLARBOX.height), DELTA)
    }

    @Test
    fun `a picture with bars on every side is zoomed only until one side meets the screen`() {
        // A 4:3 show letterboxed and pillarboxed into 16:9 (90 % of the height, 67.5 % of the width) on a 16:9 screen.
        val zoom = pictureZoom(frameOnTelevision, television, .675f, .9f)

        assertEquals(1f / .9f, zoom, DELTA)
    }

    @Test
    fun `a picture in the middle of the frame is not moved, one off its middle is moved to the screen's`() {
        assertEquals(0f, pictureShift(1.25f, 1080f, SCOPE.top, SCOPE.bottom), DELTA)
        // Bars only below the picture: its middle is 40 % of the way down, so the frame moves down 10 % of its height.
        assertEquals(1.25f * .1f * 1080f, pictureShift(1.25f, 1080f, 0f, .8f), DELTA)
    }

    @Test
    fun `the stats say the picture's drawn size, with the bars removed, on the phone`() {
        val shown = shownPicture(1920, 1080, 1f, layout(2400, 1080, PictureFit.Fit), PHONE_MODE, SCOPE)

        assertEquals(ShownPicture(2400, 1004, PictureFit.Fit, barsRemoved = true), shown)
    }

    @Test
    fun `the stats say the picture's size and no bars removed on a 16 by 9 screen`() {
        val shown = shownPicture(1920, 1080, 1f, layout(1920, 1080, PictureFit.Fit), null, SCOPE)

        assertEquals(ShownPicture(1920, 804, PictureFit.Fit), shown)
    }

    @Test
    fun `fits other than Fit lay out the whole frame as before, the stats saying the picture inside it`() {
        val shown = shownPicture(1920, 1080, 1f, layout(2400, 1080, PictureFit.Fill), PHONE_MODE, SCOPE)

        // Fill draws the frame 2400 × 1350, so its picture 2400 × 1004, with nothing zoomed for the bars.
        assertEquals(ShownPicture(2400, 1004, PictureFit.Fill), shown)
    }

    private fun layout(width: Int, height: Int, fit: PictureFit) =
        PictureLayout().apply {
            frame = IntSize(width, height)
            window = IntSize(width, height)
            this.fit = fit
        }

    private companion object {
        const val DELTA = .001f
        val PHONE_MODE = DisplayModeInfo(1, 1080, 2400, 120f)

        /** A 2.39:1 picture in a 16:9 frame: 74.4 % of its height, centred. */
        val SCOPE = PictureArea(0f, .128f, 1f, .872f)

        /** A 4:3 picture in a 16:9 frame: 75 % of its width, centred. */
        val PILLARBOX = PictureArea(.125f, 0f, .875f, 1f)
    }
}
