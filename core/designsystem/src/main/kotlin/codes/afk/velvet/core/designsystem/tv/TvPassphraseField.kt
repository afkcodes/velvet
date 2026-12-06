package codes.afk.velvet.core.designsystem.tv

import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

/**
 * A passphrase's field on TV, held in [state]: a [TvLinkField]'s look and D-pad (focus shows no keyboard, OK starts
 * typing, the keyboard's action and Back end it and give focus back to the field), with the passphrase as dots, or as
 * words while [revealed]. The keyboard is a password keyboard with no suggestions; its Done key calls [onDone].
 * [placeholder] shows while it is empty. A passphrase is asked for on a dialog's card, so at rest the field is set into
 * it as the phone's passphrase field is into its sheet (the chrome at 6 %), not the card colour it would vanish in.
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
    TvFieldFrame(modifier, restFill = InlayOnCard) { editor, stopEditing ->
        val typography = VelvetTheme.typography
        BasicSecureTextField(
            state = state,
            modifier = editor,
            textStyle = if (revealed) typography.input else typography.hiddenSecret,
            keyboardOptions = PassphraseKeyboard,
            onKeyboardAction =
                KeyboardActionHandler {
                    stopEditing()
                    onDone()
                },
            cursorBrush = TvFieldCursor,
            decorator = tvFieldDecorator(state, placeholder, typography.input),
            textObfuscationMode = if (revealed) TextObfuscationMode.Visible else TextObfuscationMode.RevealLastTyped,
        )
    }
}

private val InlayOnCard = VelvetColors.chromeInlay.compositeOver(VelvetColors.card)

private val PassphraseKeyboard =
    KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password, imeAction = ImeAction.Done)
