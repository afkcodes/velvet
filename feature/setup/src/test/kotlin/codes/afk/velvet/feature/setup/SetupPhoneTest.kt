package codes.afk.velvet.feature.setup

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.PhoneScreenshotTest
import codes.afk.velvet.feature.setup.preview.SetupSamples
import codes.afk.velvet.feature.setup.ui.SetupPhoneScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** First run on the phone (412 x 915 dp): every state as a screenshot, and the keyboard flow by touch. */
class SetupPhoneTest : PhoneScreenshotTest() {
    private val added = mutableListOf<String>()
    private var toggles = 0
    private var edits = 0
    private var continued = false
    private val link = "stremio://addons.example.net/fake-config/manifest.json"

    private fun show(state: SetupUiState) {
        compose.setContent {
            VelvetTheme(FormFactor.Phone) {
                SetupPhoneScreen(state, { added += it }, { toggles++ }, { edits++ }, { continued = true })
            }
        }
        compose.waitForIdle()
    }

    private fun typeLink() = compose.onNodeWithTag("setup:link").performTextInput(link)

    @Test
    fun empty() {
        show(SetupSamples.empty)
        capture("phone-setup-empty")
    }

    @Test
    fun adding() {
        show(SetupSamples.adding)
        typeLink()
        compose.waitForIdle()
        capture("phone-setup-adding")
    }

    @Test
    fun notAnAddon() {
        show(SetupSamples.failed(SetupProblem.NotAnAddon))
        typeLink()
        compose.waitForIdle()
        capture("phone-setup-error-not-an-addon")
    }

    @Test
    fun unreachable() {
        show(SetupSamples.failed(SetupProblem.Unreachable))
        capture("phone-setup-error-unreachable")
    }

    @Test
    fun oneAddonAdded() {
        show(SetupSamples.added)
        capture("phone-setup-added")
    }

    @Test
    fun theKeyboardsGoKeySubmitsTheLink() {
        show(SetupSamples.empty)
        typeLink()
        compose.onNodeWithTag("setup:link").performImeAction()
        assertEquals(listOf(link), added)
        assertTrue("typing was reported", edits > 0)
    }

    @Test
    fun theAddButtonSubmitsAndTheSwitchToggles() {
        show(SetupSamples.empty)
        typeLink()
        compose.onNodeWithTag("setup:add").performClick()
        compose.onNodeWithTag("setup:aiostreams").performClick()
        assertEquals(listOf(link), added)
        assertEquals(1, toggles)
    }

    @Test
    fun continueAppearsOnlyOnceAnAddonIsInstalled() {
        show(SetupSamples.empty)
        compose.onNodeWithTag("setup:continue").assertDoesNotExist()
    }

    @Test
    fun continueOpensHomeWhenAnAddonIsInstalled() {
        show(SetupSamples.added)
        compose.onNodeWithTag("setup:continue").assertIsEnabled().performClick()
        assertTrue(continued)
    }

    @Test
    fun everyControlIsAtLeast48DpTall() {
        show(SetupSamples.added)
        listOf("setup:link", "setup:paste", "setup:add", "setup:aiostreams", "setup:continue").forEach {
            compose.onNodeWithTag(it).assertHeightIsAtLeast(48.dp)
        }
    }
}
