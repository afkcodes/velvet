package codes.afk.velvet.feature.player

import androidx.compose.ui.input.key.Key
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TvKeyActionTest {
    private fun hidden(key: Key) = tvKeyAction(key, controlsVisible = false, panelOpen = false)

    private fun shown(key: Key) = tvKeyAction(key, controlsVisible = true, panelOpen = false)

    @Test
    fun `with the controls hidden left and right seek`() {
        assertEquals(TvKeyAction.SeekBack, hidden(Key.DirectionLeft))
        assertEquals(TvKeyAction.SeekForward, hidden(Key.DirectionRight))
    }

    @Test
    fun `with the controls hidden OK plays and pauses`() {
        assertEquals(TvKeyAction.TogglePlay, hidden(Key.DirectionCenter))
        assertEquals(TvKeyAction.TogglePlay, hidden(Key.Enter))
        assertEquals(TvKeyAction.TogglePlay, hidden(Key.NumPadEnter))
    }

    @Test
    fun `with the controls hidden any other key shows them, up and down alike`() {
        // Up once opened them on the track buttons; they now open on Play whatever the key (focus goes there).
        assertEquals(TvKeyAction.ShowControls, hidden(Key.DirectionUp))
        assertEquals(TvKeyAction.ShowControls, hidden(Key.DirectionDown))
        assertEquals(TvKeyAction.ShowControls, hidden(Key.Menu))
        assertEquals(TvKeyAction.ShowControls, hidden(Key.A))
    }

    @Test
    fun `back is never a player key, it belongs to the navigation`() {
        assertNull(hidden(Key.Back))
        assertNull(shown(Key.Back))
    }

    @Test
    fun `with the controls shown the arrows and OK belong to the focused button`() {
        assertNull(shown(Key.DirectionLeft))
        assertNull(shown(Key.DirectionRight))
        assertNull(shown(Key.DirectionUp))
        assertNull(shown(Key.DirectionDown))
        assertNull(shown(Key.DirectionCenter))
    }

    @Test
    fun `an open panel takes every key`() {
        assertNull(tvKeyAction(Key.DirectionLeft, controlsVisible = true, panelOpen = true))
        assertNull(tvKeyAction(Key.DirectionCenter, controlsVisible = false, panelOpen = true))
    }

    @Test
    fun `the remote's media keys work in every state`() {
        assertEquals(TvKeyAction.TogglePlay, shown(Key.MediaPlayPause))
        assertEquals(TvKeyAction.TogglePlay, hidden(Key.MediaPlayPause))
        assertEquals(TvKeyAction.SeekForward, shown(Key.MediaFastForward))
        assertEquals(TvKeyAction.SeekBack, hidden(Key.MediaRewind))
    }
}
