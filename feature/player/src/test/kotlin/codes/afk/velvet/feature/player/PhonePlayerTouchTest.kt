package codes.afk.velvet.feature.player

import androidx.activity.OnBackPressedDispatcherOwner
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.ScreenshotTest
import codes.afk.velvet.feature.player.preview.phoneLive
import codes.afk.velvet.feature.player.ui.phone.Level
import codes.afk.velvet.feature.player.ui.phone.LevelControls
import codes.afk.velvet.feature.player.ui.phone.PlayerPhoneScreen
import org.robolectric.annotation.Config

/**
 * The player on the phone, by touch, at the POCO's size in landscape: what the viewer does is recorded in order, and
 * the brightness and volume are levels the test can read.
 */
@Config(qualifiers = "w873dp-h393dp-land-440dpi")
abstract class PhonePlayerTouchTest : ScreenshotTest() {
    internal val recorder = RecordingActions()
    protected var brightness: Float = HALF
    protected var volume: Float = HALF
    private val levels = LevelControls(Level({ brightness }, { brightness = it }), Level({ volume }, { volume = it }))
    private var backOwner: OnBackPressedDispatcherOwner? = null

    internal fun show(state: PlayerUiState) {
        compose.setContent {
            backOwner = LocalContext.current as OnBackPressedDispatcherOwner
            VelvetTheme(FormFactor.Phone) { PlayerPhoneScreen(state, phoneLive(), recorder.actions, levels) }
        }
        compose.waitForIdle()
    }

    protected fun tap(tag: String) {
        compose.onNodeWithTag(tag).performClick()
    }

    /** The system Back, as the gesture reaches the app: through the activity's dispatcher. */
    protected fun back() {
        compose.runOnUiThread { checkNotNull(backOwner).onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    private companion object {
        const val HALF = 0.5f
    }
}
