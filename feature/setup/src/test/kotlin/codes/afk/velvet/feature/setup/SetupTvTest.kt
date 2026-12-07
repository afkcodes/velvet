package codes.afk.velvet.feature.setup

import android.view.KeyEvent
import android.view.View
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.text.TextRange
import codes.afk.velvet.core.designsystem.theme.Accent
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.Paper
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

    private var view: View? = null

    private fun show(
        state: SetupUiState,
        firstRun: Boolean = false,
        paper: Paper = Paper.Ink,
        accent: Accent = Accent.Scarlet,
    ) {
        compose.setContent {
            view = LocalView.current
            VelvetTheme(FormFactor.Tv, paper, accent) {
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

    /** The text field itself, inside the link box (the box's merged node would take focus away from it). */
    private fun editor() = compose.onNode(hasSetTextAction(), useUnmergedTree = true)

    /** OK on the link box starts editing; the keyboard then types into the field, which keeps focus. */
    private fun typeLink() {
        compose.onNodeWithTag("setup:link").assertIsFocused()
        press(Key.DirectionCenter)
        editor().assertIsFocused().performTextInput(link)
        compose.waitForIdle()
    }

    /** The keyboard may leave the cursor anywhere in the link: here at its start, where Down could still move it. */
    private fun cursorToStart() {
        editor().performTextInputSelection(TextRange.Zero)
        compose.waitForIdle()
        editor().assertIsFocused()
    }

    /**
     * Back as the system delivers it while the keyboard is up: to the window before the keyboard. Whatever the app
     * leaves goes on to the keyboard, which closes, so the app never sees it again.
     */
    private fun backWithTheKeyboardUp() {
        val window = checkNotNull(view)
        compose.runOnUiThread {
            window.dispatchKeyEventPreIme(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK))
            window.dispatchKeyEventPreIme(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK))
        }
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
    fun backClosesTheKeyboardAndOneDownThenReachesTheButtonsAndUpReturns() {
        show(SetupSamples.empty)
        typeLink()
        cursorToStart()
        backWithTheKeyboardUp()
        compose.onNodeWithTag("setup:link").assertIsFocused()
        press(Key.DirectionDown)
        compose.onNodeWithTag("setup:add").assertIsFocused()
        press(Key.DirectionUp)
        compose.onNodeWithTag("setup:link").assertIsFocused()
        compose.onNode(hasSetTextAction()).assertTextContains(link)
    }

    @Test
    fun theDpadLeavesTheFieldWhileTypingInOnePressAndNeverMovesTheCursor() {
        show(SetupSamples.empty, firstRun = true)
        typeLink()
        cursorToStart()
        press(Key.DirectionDown)
        compose.onNodeWithTag("setup:add").assertIsFocused()
        press(Key.DirectionCenter)
        assertEquals("the link is kept as typed", listOf(link), added)
        // Back on the field, OK edits again, and Up from inside it reaches Settings above.
        press(Key.DirectionUp)
        press(Key.DirectionCenter)
        press(Key.DirectionUp)
        compose.onNodeWithTag("setup:settings").assertIsFocused()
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
    fun theFirstRunOnPaper() {
        show(SetupSamples.empty, firstRun = true, paper = Paper.Paper, accent = Accent.Azure)
        capture("tv-setup-paper-first-run")
    }

    @Test
    fun addedOnPaperWithContinueInFocus() {
        show(SetupSamples.addedTwo, paper = Paper.Paper, accent = Accent.Azure)
        press(Key.DirectionDown)
        press(Key.DirectionRight)
        press(Key.DirectionRight)
        compose.onNodeWithTag("setup:continue").assertIsFocused()
        capture("tv-setup-paper-continue-focused")
    }

    @Test
    fun theAiostreamsPillOnAndInFocus() {
        show(SetupSamples.marked)
        press(Key.DirectionDown)
        press(Key.DirectionLeft)
        compose.onNodeWithTag("setup:aiostreams").assertIsFocused()
        capture("tv-setup-aiostreams-focused")
    }

    @Test
    fun whileALinkIsCheckedOnPaperAPillSaysSo() {
        show(SetupSamples.adding, paper = Paper.Paper, accent = Accent.Azure)
        compose.onNodeWithTag("setup:checking").assertExists()
        capture("tv-setup-paper-checking")
    }

    @Test
    fun whatWentWrongOnPaper() {
        show(SetupSamples.failed(SetupProblem.Unreachable), paper = Paper.Paper, accent = Accent.Azure)
        capture("tv-setup-paper-error")
    }

    @Test
    fun withoutTheFirstRunThereIsNoSettingsAndUpStaysOnTheField() {
        show(SetupSamples.empty)
        compose.onNodeWithTag("setup:settings").assertDoesNotExist()
        press(Key.DirectionUp)
        compose.onNodeWithTag("setup:link").assertIsFocused()
    }
}
