package codes.afk.velvet.core.designsystem.support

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
@Config(sdk = [ROBOLECTRIC_SDK])
abstract class ScreenshotTest {
    @get:Rule val compose: ComposeContentTestRule = createComposeRule()

    /** Records, compares or verifies (depending on the Gradle task) the whole screen as `<name>.png`. */
    protected fun capture(name: String) {
        compose.onRoot().captureRoboImage("$OUTPUT_DIR/$name.png")
    }
}

/** 960 x 540 dp at 2x: a 1080p television. */
@Config(qualifiers = "w960dp-h540dp-television-xhdpi") abstract class TvScreenshotTest : ScreenshotTest()

/** 412 x 915 dp at the density of a typical phone. */
@Config(qualifiers = "w412dp-h915dp-xxhdpi") abstract class PhoneScreenshotTest : ScreenshotTest()

/** The newest Android Robolectric runs on JDK 17 (36 and up need JDK 21). */
internal const val ROBOLECTRIC_SDK = 35

/** Where baselines live; the `velvet.screenshot` convention plugin sets the property, the default is its value. */
private val OUTPUT_DIR: String = System.getProperty("roborazzi.output.dir") ?: "src/test/screenshots"
