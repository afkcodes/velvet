package codes.afk.velvet.core.designsystem.motion

import android.provider.Settings
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.v2.createComposeRule
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

/** Animations off is the animator duration scale at 0, whichever setting put it there, followed while the app runs. */
@RunWith(RobolectricTestRunner::class)
class ReducedMotionTest {
    @get:Rule val rule = createComposeRule()

    private val resolver
        get() = RuntimeEnvironment.getApplication().contentResolver

    @After
    fun tearDown() {
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }

    @Test
    fun `a scale of zero is reduced motion and any other is not`() {
        val reduced = mutableStateOf<Boolean?>(null)
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        rule.setContent { reduced.value = rememberReducedMotion() }
        rule.runOnIdle { assertEquals(true, reduced.value) }

        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0.5f)
        rule.waitForIdle()
        rule.runOnIdle { assertEquals("a faster scale is still motion", false, reduced.value) }
    }

    @Test
    fun `everyone who asks shares one observer`() {
        val first = mutableStateOf<Boolean?>(null)
        val second = mutableStateOf<Boolean?>(null)
        rule.setContent {
            first.value = rememberReducedMotion()
            second.value = rememberReducedMotion()
        }
        val scale = Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
        rule.runOnIdle { assertEquals(1, shadowOf(resolver).getContentObservers(scale).size) }

        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        rule.waitForIdle()
        rule.runOnIdle {
            assertEquals(true, first.value)
            assertEquals(true, second.value)
        }
    }

    @Test
    fun `the default is motion`() {
        val reduced = mutableStateOf<Boolean?>(null)
        rule.setContent { reduced.value = rememberReducedMotion() }
        rule.runOnIdle { assertEquals(false, reduced.value) }
    }
}
