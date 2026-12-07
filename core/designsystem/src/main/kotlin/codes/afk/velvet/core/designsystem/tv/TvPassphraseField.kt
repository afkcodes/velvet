package codes.afk.velvet.core.designsystem.tv

import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

/**
 * A passphrase's field on TV, held in [state]: a [TvLinkField]'s look and D-pad (focus shows no keyboard and OK starts
 * typing; the keyboard's Done key and Back end it before the keyboard takes Back, with the keyboard down and focus back
 * on the field; an arrow while typing leaves the field the way it points in one press, so a dialog of fields never
 * holds focus), with the passphrase as dots, or as words while [revealed]. The keyboard is a password keyboard with no
 * suggestions; its Done key calls [onDone]. [placeholder] shows while it is empty.
 *
 * The passphrase lives in [state] only; nothing here keeps or logs it.
 */
@Composable
public fun TvPassphraseField(
    state: TextFieldState,
    placeholder: String,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    revealed: Boolean = false,
) {
    TvFieldFrame(modifier) { editor, stopEditing ->
        val colors = VelvetTheme.colors
        val type = VelvetTheme.type
        val words = remember(type, colors) { type.field.copy(color = colors.fg) }
        val dots = remember(type, colors) { type.secret.copy(color = colors.fg) }
        BasicSecureTextField(
            state = state,
            modifier = editor,
            textStyle = if (revealed) words else dots,
            keyboardOptions = PassphraseKeyboard,
            onKeyboardAction =
                KeyboardActionHandler {
                    stopEditing()
                    onDone()
                },
            cursorBrush = SolidColor(colors.accent),
            decorator = tvFieldDecorator(state, placeholder, colors),
            textObfuscationMode = if (revealed) TextObfuscationMode.Visible else TextObfuscationMode.RevealLastTyped,
        )
    }
}

private val PassphraseKeyboard =
    KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password, imeAction = ImeAction.Done)
