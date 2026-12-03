package codes.afk.velvet.core.playback

import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize
import codes.afk.velvet.core.model.PictureFit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Where a pinch holds the picture on the POCO's 20:9 screen: at its ends exactly the Fit and the Fill the picture has
 * without one, between them the surface laid out at each size in between, and never past either.
 */
class HeldPictureTest {
    private val zoom = PictureZoom()

    /** How the frame is drawn: laid out [size] large, [scale] times that by its layer, moved ([x], [y]). */
    private data class Drawn(val size: IntSize, val scale: Float, val x: Float, val y: Float)

    private fun placement(
        fit: PictureFit = PictureFit.Fit,
        area: PictureArea = PictureArea.Whole,
        zoom: PictureZoom? = this.zoom,
        frame: Size = SIXTEEN_NINE,
    ) =
        FramePlacement(
            frame,
            fit,
            mutableFloatStateOf(area.left),
            mutableFloatStateOf(area.top),
            mutableFloatStateOf(area.right),
            mutableFloatStateOf(area.bottom),
            zoom,
        )

    private fun FramePlacement.drawn(): Drawn {
        val size = laidOut(PHONE.width, PHONE.height)
        val layer = GraphicsLayerScope()
        draw(layer, size.toSize(), PHONE.toSize())
        return Drawn(size, layer.scaleX, layer.translationX, layer.translationY)
    }

    /** Without a pinch, as the picture has always been drawn. */
    private fun plain(fit: PictureFit, area: PictureArea = PictureArea.Whole) =
        placement(fit, area, zoom = null).drawn()

    @Test
    fun `at its ends it is Fit and Fill exactly, whatever the fit is, with bars in the film or without`() {
        for (area in listOf(PictureArea.Whole, SCOPE, OFF_CENTRE, PILLARBOX)) {
            for (fit in listOf(PictureFit.Fit, PictureFit.Fill)) {
                zoom.hold(0f)
                assertEquals("Fit from $fit, $area", plain(PictureFit.Fit, area), placement(fit, area).drawn())
                zoom.hold(1f)
                assertEquals("Fill from $fit, $area", plain(PictureFit.Fill, area), placement(fit, area).drawn())
            }
        }
    }

    @Test
    fun `between them the surface itself is laid out at the size between, and a film with no bars is not scaled`() {
        for (tenth in 0..10) {
            zoom.hold(tenth / 10f)
            val drawn = placement().drawn()

            assertEquals(1920f + 480f * tenth / 10f, drawn.size.width.toFloat(), 1f)
            assertEquals(1080f + 270f * tenth / 10f, drawn.size.height.toFloat(), 1f)
            assertEquals("the layer does nothing", Drawn(drawn.size, 1f, 0f, 0f), drawn)
        }
    }

    @Test
    fun `a film with bars grows evenly from its fitted picture to Fill, and its picture's middle goes with it`() {
        // A picture in the top 80 % of the frame: Fit draws it larger by 1.25 and lower by what centres it.
        val fitted = plain(PictureFit.Fit, OFF_CENTRE)
        val filled = plain(PictureFit.Fill, OFF_CENTRE)
        zoom.hold(.5f)
        val half = placement(area = OFF_CENTRE).drawn()

        val wide = { drawn: Drawn -> drawn.size.width * drawn.scale }
        assertEquals((wide(fitted) + wide(filled)) / 2f, wide(half), 1f)
        assertEquals(fitted.y / 2f, half.y, DELTA)
    }

    @Test
    fun `it is never held past Fit or Fill`() {
        zoom.hold(1.7f)
        assertEquals(plain(PictureFit.Fill), placement().drawn())
        zoom.hold(-.4f)
        assertEquals(plain(PictureFit.Fit), placement().drawn())
    }

    @Test
    fun `let go of, the picture stands as its fit says`() {
        zoom.hold(.5f)
        zoom.release()

        assertEquals(plain(PictureFit.Fit), placement(PictureFit.Fit).drawn())
        assertEquals(plain(PictureFit.Fill), placement(PictureFit.Fill).drawn())
    }

    @Test
    fun `how much larger Fill is than Fit counts the bars Fit has taken off the screen`() {
        fun reach(area: PictureArea = PictureArea.Whole, frame: Size = SIXTEEN_NINE) =
            placement(area = area, frame = frame).also { it.laidOut(PHONE.width, PHONE.height) }.reach()

        assertEquals(1.25f, reach(), DELTA)
        // A scope film at 16:9 fills the width in Fit already, so Fill is no larger.
        assertEquals(1f, reach(SCOPE), DELTA)
        assertTrue("bars on every side: Fill is smaller", reach(WINDOWBOX) < 1f)
        assertEquals(1.076f, reach(frame = Size(2390f, 1000f)), .001f)
    }

    @Test
    fun `until the picture is laid out or its size known there is nowhere to go`() {
        assertEquals(1f, zoom.reach, 0f)
        zoom.placement = placement()
        assertEquals(1f, zoom.reach, 0f)
        zoom.placement = placement(frame = Size.Zero).also { it.laidOut(PHONE.width, PHONE.height) }
        assertEquals(1f, zoom.reach, 0f)
    }

    private companion object {
        const val DELTA = .001f
        val PHONE = IntSize(2400, 1080)
        val SIXTEEN_NINE = Size(1920f, 1080f)

        /** A 2.39:1 picture in a 16:9 frame. */
        val SCOPE = PictureArea(0f, .128f, 1f, .872f)

        /** A picture with a bar only below it. */
        val OFF_CENTRE = PictureArea(0f, 0f, 1f, .8f)

        /** A 4:3 picture in a 16:9 frame. */
        val PILLARBOX = PictureArea(.125f, 0f, .875f, 1f)

        /** Bars on every side: 4:3 in letterboxed 16:9. */
        val WINDOWBOX = PictureArea(.2f, .15f, .8f, .85f)
    }
}
