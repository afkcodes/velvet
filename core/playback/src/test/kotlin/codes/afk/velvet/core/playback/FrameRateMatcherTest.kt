package codes.afk.velvet.core.playback

import android.app.Activity
import android.view.Window
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FrameRateMatcherTest {
    private val window: Window = Robolectric.buildActivity(Activity::class.java).create().get().window
    private val mode60 = DisplayModeInfo(1, 3840, 2160, 60f)
    private val mode24 = DisplayModeInfo(2, 3840, 2160, 24f)
    private var display: DisplayModes? = DisplayModes(listOf(mode60, mode24), mode60)
    private val matcher = FrameRateMatcher(window) { display }

    private val preferredModeId
        get() = window.attributes.preferredDisplayModeId

    @Test
    fun `matching asks the window for the chosen mode and returns it`() {
        assertEquals(mode24, matcher.match(24f, 3840, 2160))
        assertEquals(2, preferredModeId)
    }

    @Test
    fun `restoring puts the window's own preference back`() {
        matcher.match(24f, 3840, 2160)
        matcher.restore()
        assertEquals(0, preferredModeId)
    }

    @Test
    fun `a window that already preferred a mode gets it back`() {
        window.attributes = window.attributes.also { it.preferredDisplayModeId = 7 }
        matcher.match(24f, 3840, 2160)
        matcher.restore()
        assertEquals(7, preferredModeId)
    }

    @Test
    fun `matching twice remembers the first original, not the first request`() {
        matcher.match(24f, 3840, 2160)
        matcher.match(60f, 3840, 2160)
        assertEquals(1, preferredModeId)
        matcher.restore()
        assertEquals(0, preferredModeId)
    }

    @Test
    fun `no suitable mode changes nothing`() {
        assertNull(matcher.match(25f, 3840, 2160))
        assertEquals(0, preferredModeId)
        matcher.restore()
        assertEquals(0, preferredModeId)
    }

    @Test
    fun `an unknown frame rate changes nothing`() {
        assertNull(matcher.match(0f, 3840, 2160))
        assertEquals(0, preferredModeId)
    }

    @Test
    fun `a display that reports nothing changes nothing`() {
        display = null
        assertNull(matcher.match(24f, 3840, 2160))
        assertEquals(0, preferredModeId)
    }

    @Test
    fun `restoring without having matched does nothing`() {
        window.attributes = window.attributes.also { it.preferredDisplayModeId = 7 }
        matcher.restore()
        assertEquals(7, preferredModeId)
    }

    @Test
    fun `restoring twice is harmless`() {
        matcher.match(24f, 3840, 2160)
        matcher.restore()
        window.attributes = window.attributes.also { it.preferredDisplayModeId = 9 }
        matcher.restore()
        assertEquals(9, preferredModeId)
    }
}
