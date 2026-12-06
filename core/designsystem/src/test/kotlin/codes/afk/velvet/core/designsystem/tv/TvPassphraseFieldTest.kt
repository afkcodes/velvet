package codes.afk.velvet.core.designsystem.tv

import android.view.KeyEvent
import android.view.View
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.text.TextRange
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.TvScreenshotTest
import org.junit.Assert.assertEquals
import org.junit.Test

private const val PASSPHRASE = "correct horse battery"

/**
 * A passphrase's field on TV with the remote, as the Backup dialogs stack them: the passphrase, the same again, then
 * the action. Typing never holds focus: Back closes the keyboard onto the field, and an arrow while typing leaves the
 * field in one press.
 */
@OptIn(ExperimentalTestApi::class)
class TvPassphraseFieldTest : TvScreenshotTest() {
    private val first = TextFieldState()
    private val second = TextFieldState()
    private var done = 0
    private var view: View? = null

    private fun show() {
        compose.setContent {
            view = LocalView.current
            VelvetTheme(FormFactor.Tv) {
                Column {
                    TvPassphraseField(first, "Passphrase", {}, Modifier.testTag("first"))
                    TvPassphraseField(second, "The same again", { done++ }, Modifier.testTag("second"))
                    TvButton("Save backup", {}, Modifier.testTag("save"))
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("first").requestFocus()
        compose.waitForIdle()
    }

    private fun press(key: Key) {
        compose.onRoot().performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }

    /** The text field inside the field [tag] (the field's merged node would take focus away from it). */
    private fun editor(tag: String) =
        compose.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag(tag)), useUnmergedTree = true)

    /** OK on the field [tag] starts typing; the keyboard types [text] and leaves the cursor at its start. */
    private fun type(tag: String, text: String) {
        compose.onNodeWithTag(tag).assertIsFocused()
        press(Key.DirectionCenter)
        editor(tag).assertIsFocused().performTextInput(text)
        editor(tag).performTextInputSelection(TextRange.Zero)
        compose.waitForIdle()
        editor(tag).assertIsFocused()
    }

    /** Back as the system delivers it while the keyboard is up: to the window before the keyboard. */
    private fun backWithTheKeyboardUp() {
        val window = checkNotNull(view)
        compose.runOnUiThread {
            window.dispatchKeyEventPreIme(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK))
            window.dispatchKeyEventPreIme(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK))
        }
        compose.waitForIdle()
    }

    @Test
    fun backClosesTheKeyboardOntoTheFieldAndOneDownReachesTheNext() {
        show()
        type("first", PASSPHRASE)

        backWithTheKeyboardUp()
        compose.onNodeWithTag("first").assertIsFocused()
        press(Key.DirectionDown)

        compose.onNodeWithTag("second").assertIsFocused()
        assertEquals(PASSPHRASE, first.text.toString())
    }

    @Test
    fun anArrowWhileTypingLeavesTheFieldInOnePressAndKeepsWhatWasTyped() {
        show()
        type("first", PASSPHRASE)
        press(Key.DirectionDown)
        compose.onNodeWithTag("second").assertIsFocused()

        type("second", PASSPHRASE)
        press(Key.DirectionDown)
        compose.onNodeWithTag("save").assertIsFocused()
        press(Key.DirectionUp)
        compose.onNodeWithTag("second").assertIsFocused()

        assertEquals(PASSPHRASE, first.text.toString())
        assertEquals(PASSPHRASE, second.text.toString())
    }

    @Test
    fun theKeyboardsDoneEndsTypingOnTheField() {
        show()
        press(Key.DirectionDown)
        type("second", PASSPHRASE)

        editor("second").performImeAction()
        compose.waitForIdle()

        assertEquals(1, done)
        compose.onNodeWithTag("second").assertIsFocused()
    }
}
