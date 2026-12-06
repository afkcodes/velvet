package codes.afk.velvet.feature.setup

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.feature.setup.preview.SetupSamples
import codes.afk.velvet.feature.setup.ui.SetupTvScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** First run on TV (960 x 540 dp): every state as a screenshot, and the D-pad flow. */
class SetupTvTest : TvScreenshotTest() {
    private val added = mutableListOf<String>()
    private var toggles = 0
    private var continued = false
    private var settingsOpened = 0
    private var restores = 0
    private val link = "stremio://addons.example.net/fake-config/manifest.json"

    private fun show(state: SetupUiState, firstRun: Boolean = false) {
        compose.setContent {
            VelvetTheme(FormFactor.Tv) {
                SetupTvScreen(
                    state,
                    { added += it },
                    { toggles++ },
                    {},
                    { continued = true },
                    onOpenSettings = if (firstRun) ({ settingsOpened++ }) else null,
                    onRestore = if (firstRun) ({ restores++ }) else null,
                )
            }
        }
        compose.waitForIdle()
    }

    private fun press(key: Key) {
        compose.onRoot().performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }

    private fun typeLink() {
        compose.onNodeWithTag("setup:link").performClick()
        compose.waitForIdle()
        compose.onNode(hasSetTextAction()).performTextInput(link)
        compose.waitForIdle()
    }

    @Test
    fun empty() {
        show(SetupSamples.empty)
        capture("tv-setup-empty")
    }

    @Test
    fun adding() {
        show(SetupSamples.adding)
        capture("tv-setup-adding")
    }

    @Test
    fun notAnAddon() {
        show(SetupSamples.failed(SetupProblem.NotAnAddon))
        capture("tv-setup-error-not-an-addon")
    }

    @Test
    fun unreachable() {
        show(SetupSamples.failed(SetupProblem.Unreachable))
        capture("tv-setup-error-unreachable")
    }

    @Test
    fun addedTwo() {
        show(SetupSamples.addedTwo)
        capture("tv-setup-added")
    }

    @Test
    fun focusStartsOnTheLinkField() {
        show(SetupSamples.empty)
        compose.onNodeWithTag("setup:link").assertIsFocused()
    }

    @Test
    fun theDpadReachesAddAndTheSwitch() {
        show(SetupSamples.empty)
        press(Key.DirectionDown)
        compose.onNodeWithTag("setup:add").assertIsFocused()
        press(Key.DirectionCenter)
        assertEquals("an empty field is submitted as typed", listOf(""), added)
        press(Key.DirectionLeft)
        compose.onNodeWithTag("setup:aiostreams").assertIsFocused()
        press(Key.DirectionCenter)
        assertEquals(1, toggles)
        press(Key.DirectionUp)
        compose.onNodeWithTag("setup:link").assertIsFocused()
    }

    @Test
    fun okStartsTypingAndTheKeyboardsGoKeySubmits() {
        show(SetupSamples.empty)
        typeLink()
        compose.onNode(hasSetTextAction()).performImeAction()
        assertEquals(listOf(link), added)
        compose.onNodeWithTag("setup:link").assertIsFocused()
    }

    @Test
    fun continueIsReachableWithTheDpadOnceAnAddonIsInstalled() {
        show(SetupSamples.addedTwo)
        press(Key.DirectionDown)
        press(Key.DirectionRight)
        press(Key.DirectionRight)
        compose.onNodeWithTag("setup:continue").assertIsFocused()
        press(Key.DirectionCenter)
        assertTrue(continued)
    }

    @Test
    fun theFirstRunShowsSettings() {
        show(SetupSamples.empty, firstRun = true)
        capture("tv-setup-first-run")
    }

    @Test
    fun upFromTheFieldReachesSettingsAndOkOpensIt() {
        show(SetupSamples.empty, firstRun = true)
        press(Key.DirectionUp)
        compose.onNodeWithTag("setup:settings").assertIsFocused()
        press(Key.DirectionCenter)
        assertEquals(1, settingsOpened)
    }

    @Test
    fun downOrLeftFromSettingsReturnsToTheField() {
        show(SetupSamples.empty, firstRun = true)
        press(Key.DirectionUp)
        press(Key.DirectionDown)
        compose.onNodeWithTag("setup:link").assertIsFocused()
        press(Key.DirectionUp)
        press(Key.DirectionLeft)
        compose.onNodeWithTag("setup:link").assertIsFocused()
    }

    @Test
    fun downFromAddReachesRestoreFromABackupAndOkOpensIt() {
        show(SetupSamples.empty, firstRun = true)
        press(Key.DirectionDown)
        press(Key.DirectionDown)
        compose.onNodeWithTag("setup:restore").assertIsFocused()

        press(Key.DirectionCenter)
        assertEquals(1, restores)

        press(Key.DirectionUp)
        compose.onNodeWithTag("setup:aiostreams").assertIsFocused()
    }

    @Test
    fun restoreIsOfferedOnlyWhileNothingIsAdded() {
        show(SetupSamples.addedTwo, firstRun = true)
        compose.onNodeWithTag("setup:restore").assertDoesNotExist()
    }

    @Test
    fun withoutTheFirstRunThereIsNoRestore() {
        show(SetupSamples.empty)
        compose.onNodeWithTag("setup:restore").assertDoesNotExist()
    }

    @Test
    fun withoutTheFirstRunThereIsNoSettingsAndUpStaysOnTheField() {
        show(SetupSamples.empty)
        compose.onNodeWithTag("setup:settings").assertDoesNotExist()
        press(Key.DirectionUp)
        compose.onNodeWithTag("setup:link").assertIsFocused()
    }
}
