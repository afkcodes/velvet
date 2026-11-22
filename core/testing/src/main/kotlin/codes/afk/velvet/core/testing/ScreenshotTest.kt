package codes.afk.velvet.core.testing

import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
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

/** Where baselines live; the `velvet.screenshot` convention plugin sets the property, the default is its value. */
private val OUTPUT_DIR: String = System.getProperty("roborazzi.output.dir") ?: "src/test/screenshots"
