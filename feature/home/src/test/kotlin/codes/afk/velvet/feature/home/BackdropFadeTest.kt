package codes.afk.velvet.feature.home

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import codes.afk.velvet.core.designsystem.theme.VelvetMotion
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.feature.home.ui.tv.BackdropArt
import codes.afk.velvet.feature.home.ui.tv.BackdropFade
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The TV Home's backdrop as the title changes: the first picture is simply there; a new one comes in over the shown one
 * once it has loaded; one asked for while another comes in waits and has it finish quickly, so no more than two are
 * ever drawn; a title with no picture fades to the page.
 */
class BackdropFadeTest : TvScreenshotTest() {
    private var wanted by mutableStateOf<String?>(A)
    private lateinit var fade: BackdropFade

    private fun start() {
        fade = BackdropFade(wanted)
        compose.mainClock.autoAdvance = false
        compose.setContent { LaunchedEffect(Unit) { fade.follow { wanted } } }
        compose.mainClock.advanceTimeByFrame()
    }

    // Written from the test, outside any composition: the fade hears of it once the change is announced.
    private fun loaded(vararg urls: String) = compose.runOnUiThread {
        fade.settled += urls
        Snapshot.sendApplyNotifications()
    }

    private fun ask(url: String?) {
        compose.runOnUiThread {
            wanted = url
            Snapshot.sendApplyNotifications()
        }
        frames(1)
    }

    private fun frames(count: Int) = repeat(count) { compose.mainClock.advanceTimeByFrame() }

    private fun wait(millis: Int) = compose.mainClock.advanceTimeBy(millis.toLong())

    @Test
    fun theFirstPictureIsThereWithNoFade() {
        start()
        assertEquals(BackdropArt(A), fade.shown)
        assertNull(fade.coming)
        assertEquals(1f, fade.alphaOf(BackdropArt(A)))
    }

    @Test
    fun aNewPictureComesInOverTheShownOneOnceItHasLoaded() {
        start()
        loaded(A)
        ask(B)
        frames(LOADING_FRAMES)
        assertNull("not before it has loaded", fade.coming)

        loaded(B)
        frames(2)
        assertEquals(BackdropArt(B), fade.coming)
        wait(VelvetMotion.ArtMillis / 2)
        assertEquals("the shown one stays whole under it", 1f, fade.alphaOf(BackdropArt(A)))
        val halfway = fade.alphaOf(BackdropArt(B))
        assertTrue("$halfway", halfway > 0f && halfway < 1f)

        wait(VelvetMotion.ArtMillis / 2)
        frames(2)
        assertEquals(BackdropArt(B), fade.shown)
        assertNull(fade.coming)
    }

    @Test
    fun oneAskedForWhileAnotherComesInWaitsForItAndHurriesIt() {
        start()
        loaded(A, B, C)
        ask(B)
        wait(EARLY_MILLIS)
        assertEquals(BackdropArt(B), fade.coming)

        ask(C)
        assertEquals("the one coming in finishes first", BackdropArt(B), fade.coming)
        assertEquals(BackdropArt(A), fade.shown)
        wait(VelvetMotion.FastMillis)
        frames(2)
        assertEquals("quickly", BackdropArt(B), fade.shown)
        assertEquals(BackdropArt(C), fade.coming)

        wait(VelvetMotion.ArtMillis)
        frames(2)
        assertEquals(BackdropArt(C), fade.shown)
        assertNull(fade.coming)
    }

    @Test
    fun aTitleWithNoPictureFadesToThePage() {
        start()
        loaded(A)
        ask(null)
        frames(1)
        assertEquals(BackdropArt(null), fade.coming)
        wait(VelvetMotion.ArtMillis)
        frames(2)
        assertEquals(BackdropArt(null), fade.shown)
    }

    private companion object {
        const val A = "https://img.example.net/hero-a.jpg"
        const val B = "https://img.example.net/hero-b.jpg"
        const val C = "https://img.example.net/hero-c.jpg"

        /** Long enough that a fade would have begun, had it not waited. */
        const val LOADING_FRAMES = 10

        /** Early in a fade: the picture coming in is far from whole. */
        const val EARLY_MILLIS = 64
    }
}
