package codes.afk.velvet.core.testing

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.WindowInsets
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.core.graphics.Insets
import androidx.core.view.WindowInsetsCompat
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Before
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Screenshot tests render with the real graphics stack, so shadows, blur and colour filters are what a device draws.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public abstract class ScreenshotTest {
    @get:Rule public val compose: ComposeContentTestRule = createComposeRule()

    /** Records, compares or verifies (depending on the Gradle task) the whole screen as `<name>.png`. */
    protected fun capture(name: String) {
        capture(name, compose.onRoot())
    }

    /**
     * The same for [node]: the outermost root, for a screen under a `DeviceConfigurationOverride` (which composes a
     * second root inside the first).
     */
    protected fun capture(name: String, node: SemanticsNodeInteraction) {
        node.captureRoboImage("$OUTPUT_DIR/$name.png")
    }
}

/** 960 x 540 dp at 2x: a 1080p television. */
@Config(qualifiers = "w960dp-h540dp-television-xhdpi") public abstract class TvScreenshotTest : ScreenshotTest()

/** 412 x 915 dp at the density of a typical phone. */
@Config(qualifiers = "w412dp-h915dp-xxhdpi") public abstract class PhoneScreenshotTest : ScreenshotTest()

/** 915 x 412 dp at the density of a typical phone: the phone turned on its side, as the player is used. */
@Config(qualifiers = "w915dp-h412dp-xxhdpi") public abstract class PhoneLandscapeScreenshotTest : ScreenshotTest()

/**
 * The POCO F4, the phone the browsing pages' mocks are drawn for: 393 x 873 dp at 2.75x, with its own insets (a 77 px
 * status bar, 66 px of gesture navigation with nothing to tap in it) and window blurs on, so frost renders as the glass
 * the phone shows. Show a page with [showOnPoco] and capture it with [captureWindow].
 */
@Config(qualifiers = "w393dp-h873dp-440dpi")
public abstract class PocoScreenshotTest : ScreenshotTest() {
    @Before
    public fun allowGlass() {
        allowWindowBlurs()
    }

    /**
     * Shows [content] in a window with the POCO's insets. A positive [keyboardPx] is a keyboard that tall (a typical
     * one is about 800 px on this phone), open under the page.
     */
    protected fun showOnPoco(keyboardPx: Int = 0, content: @Composable () -> Unit) {
        val insets = if (keyboardPx > 0) pocoInsetsWithKeyboard(keyboardPx) else PocoInsets
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.WindowInsets(insets)) { content() }
        }
        compose.waitForIdle()
    }

    /** Captures the window: the override of the insets composes the page in a second root inside it. */
    protected fun captureWindow(name: String) {
        capture(name, compose.onAllNodes(isRoot()).onFirst())
    }

    private companion object {
        val PocoInsets: WindowInsetsCompat = pocoInsets().build()

        fun pocoInsetsWithKeyboard(keyboardPx: Int): WindowInsetsCompat =
            pocoInsets()
                .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, keyboardPx))
                .setVisible(WindowInsetsCompat.Type.ime(), true)
                .build()

        fun pocoInsets(): WindowInsetsCompat.Builder =
            WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, POCO_STATUS_BAR_PX, 0, 0))
                .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, POCO_NAVIGATION_PX))
    }
}

private const val POCO_STATUS_BAR_PX = 77
private const val POCO_NAVIGATION_PX = 66

/** Where baselines live; the `velvet.screenshot` convention plugin sets the property, the default is its value. */
private val OUTPUT_DIR: String = System.getProperty("roborazzi.output.dir") ?: "src/test/screenshots"
