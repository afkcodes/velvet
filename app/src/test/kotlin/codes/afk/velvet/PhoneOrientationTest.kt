package codes.afk.velvet

import android.app.Application
import android.content.pm.ActivityInfo
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.navigation3.runtime.NavKey
import codes.afk.velvet.core.navigation.Detail
import codes.afk.velvet.core.navigation.Home
import codes.afk.velvet.core.navigation.Player
import codes.afk.velvet.core.navigation.Search
import codes.afk.velvet.core.navigation.Settings
import codes.afk.velvet.core.navigation.Setup
import codes.afk.velvet.core.navigation.Streams
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The phone's window is portrait on every page you browse and turns with the sensor on the player alone. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class PhoneOrientationTest {
    private val top = mutableStateOf<NavKey>(Home)

    private fun show(key: NavKey) {
        top.value = key
        Snapshot.sendApplyNotifications()
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun `the window's orientation follows the page on top`() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent { PhoneOrientation(top.value) }
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, activity.requestedOrientation)

        show(Player("movie", "tt1", "Dune"))
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, activity.requestedOrientation)

        show(Streams("movie", "tt1", "Dune"))
        assertEquals(
            "back from the player, portrait",
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
            activity.requestedOrientation,
        )
    }

    @Test
    fun `only the player turns`() {
        listOf(Home, Search, Settings, Setup, Streams("movie", "tt1", "Dune"), Detail("movie", "tt1")).forEach {
            assertEquals("$it", ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, orientationFor(it))
        }
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, orientationFor(Player("movie", "tt1", "Dune")))
    }
}
