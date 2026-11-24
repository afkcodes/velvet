package codes.afk.velvet.feature.player

import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.util.Rational
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.feature.player.preview.PhoneSamples
import codes.afk.velvet.feature.player.ui.phone.ACTION_PIP_CONTROL
import codes.afk.velvet.feature.player.ui.phone.EXTRA_CONTROL
import codes.afk.velvet.feature.player.ui.phone.PipControl
import codes.afk.velvet.feature.player.ui.phone.PipControlReceiver
import codes.afk.velvet.feature.player.ui.phone.PipIcons
import codes.afk.velvet.feature.player.ui.phone.PipSpec
import codes.afk.velvet.feature.player.ui.phone.onPipControl
import codes.afk.velvet.feature.player.ui.phone.onWindowMode
import codes.afk.velvet.feature.player.ui.phone.phoneLookOf
import codes.afk.velvet.feature.player.ui.phone.pipActionsOf
import codes.afk.velvet.feature.player.ui.phone.pipAspectOf
import codes.afk.velvet.feature.player.ui.phone.pipParamsOf
import codes.afk.velvet.feature.player.ui.phone.pipParamsOff
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/** The phone's picture-in-picture window: its shape, its three buttons, going in and out, and what it shows. */
@RunWith(RobolectricTestRunner::class)
class PictureInPictureTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val icons by lazy { PipIcons(context) }

    @Test
    fun `the window takes the picture's shape, within what the platform allows`() {
        assertEquals(Rational(17_778, 10_000), pipAspectOf(16f / 9f))
        assertEquals(Rational(23_900, 10_000), pipAspectOf(2.39f))
        assertEquals(Rational(23_900, 10_000), pipAspectOf(2.76f))
        assertEquals(Rational(4_184, 10_000), pipAspectOf(9f / 32f))
        assertNull(pipAspectOf(null))
        assertNull(pipAspectOf(0f))
    }

    @Test
    fun `while the film plays its buttons are back 10 seconds, pause and forward 10 seconds`() {
        val actions = pipActionsOf(context, playing = true, icons)

        assertEquals(listOf("Back 10 seconds", "Pause", "Forward 10 seconds"), actions.map { it.title.toString() })
        assertEquals(listOf("SeekBack", "PlayPause", "SeekForward"), actions.map { sent(it.actionIntent) })
    }

    @Test
    fun `while it is paused the middle button plays`() {
        assertEquals("Play", pipActionsOf(context, playing = false, icons)[1].title.toString())
    }

    @Test
    fun `the window goes in by itself only while the film plays, at its shape, growing from the picture`() {
        val source = Rect(0, 59, 2400, 1021)
        val playing = pipParamsOf(context, PipSpec(Rational(239, 100), playing = true, source), icons)
        val paused = pipParamsOf(context, PipSpec(Rational(239, 100), playing = false), icons)

        assertTrue(playing.isAutoEnterEnabled)
        assertFalse(paused.isAutoEnterEnabled)
        assertFalse(playing.isSeamlessResizeEnabled)
        assertEquals(Rational(239, 100), playing.aspectRatio)
        assertEquals(source, playing.sourceRectHint)
        assertEquals(3, playing.actions.size)
    }

    @Test
    fun `once the player leaves, the window has no buttons and nothing goes into it by itself`() {
        val off = pipParamsOff()

        assertFalse(off.isAutoEnterEnabled)
        assertTrue(off.actions.isEmpty())
    }

    @Test
    fun `the window's buttons are heard as the full screen's jumps and play, and nothing else is`() {
        val recorder = RecordingActions()
        val receiver = PipControlReceiver { recorder.actions.onPipControl(it) }

        PipControl.entries.forEach {
            receiver.onReceive(context, Intent(ACTION_PIP_CONTROL).putExtra(EXTRA_CONTROL, it.name))
        }
        receiver.onReceive(context, Intent(ACTION_PIP_CONTROL).putExtra(EXTRA_CONTROL, "Eject"))
        receiver.onReceive(context, Intent("another.ACTION").putExtra(EXTRA_CONTROL, PipControl.PlayPause.name))

        assertEquals(listOf("seekBy(-10000)", "togglePlayPause", "seekBy(10000)"), recorder.calls)
    }

    @Test
    fun `going in and back to the full screen tells the controls, and the window closed leaves the player`() {
        val recorder = RecordingActions()

        onWindowMode(inWindow = true, Lifecycle.State.STARTED, recorder.actions)
        onWindowMode(inWindow = false, Lifecycle.State.RESUMED, recorder.actions)
        onWindowMode(inWindow = false, Lifecycle.State.CREATED, recorder.actions)

        assertEquals(
            listOf("pictureInPicture(true)", "pictureInPicture(false)", "pictureInPicture(false)", "back"),
            recorder.calls,
        )
    }

    @Test
    fun `in the window nothing is over the film and no copy of it is wanted for glass`() {
        val look = phoneLookOf(PhoneSamples.pictureInPicture.copy(controlsVisible = true))

        assertFalse(look.controls)
        assertNull(look.moment)
        assertFalse(look.glass)
    }

    private fun sent(pending: android.app.PendingIntent): String? =
        shadowOf(pending).savedIntent.getStringExtra(EXTRA_CONTROL)
}
