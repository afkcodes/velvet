package codes.afk.velvet.core.designsystem.phone

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

// `.hj-tf-reveal`: a 36 dp button at the field's end, its glyph 18 dp.
private val FieldGlyph = 18.dp
private val EndBox = 36.dp

/**
 * A passphrase's field (Hanji's password field): [PhoneTextField]'s frame, a lock, and the passphrase as dots, or as
 * words while [revealed] (the last one typed shows for a moment, as Android's password fields do). [placeholder] stands
 * in it while it is empty. The keyboard is a password keyboard with no suggestions, and its action key is [imeAction],
 * which calls [onImeAction], or does what it does by itself (Next moves to the next field) when there is none. At its
 * end stands [end]: [PassphraseReveal], [PassphraseMatched] or nothing.
 *
 * The passphrase lives in [state] only; nothing here keeps or logs it.
 */
@Composable
public fun PassphraseField(
    state: TextFieldState,
    placeholder: String,
    modifier: Modifier = Modifier,
    revealed: Boolean = false,
    imeAction: ImeAction = ImeAction.Next,
    onImeAction: (() -> Unit)? = null,
    end: @Composable RowScope.() -> Unit = {},
) {
    val colors = VelvetTheme.colors
    val type = VelvetTheme.type
    val interactions = remember { MutableInteractionSource() }
    val focused = interactions.collectIsFocusedAsState().value
    val words = remember(type, colors) { type.field.copy(color = colors.fg) }
    val dots = remember(type, colors) { type.secret.copy(color = colors.fg) }
    FieldFrame(focused, search = false, modifier) {
        VelvetIcon(VelvetGlyph.Lock, null, Modifier.size(FieldGlyph), tint = colors.fgDim)
        // The field takes the frame's whole height, so all of it answers a touch.
        BasicSecureTextField(
            state = state,
            modifier = Modifier.weight(1f).fillMaxHeight(),
            textStyle = if (revealed) words else dots,
            keyboardOptions =
                KeyboardOptions(
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Password,
                    imeAction = imeAction,
                ),
            onKeyboardAction = onImeAction?.let { act -> KeyboardActionHandler { act() } },
            cursorBrush = SolidColor(colors.accent),
            decorator = fieldDecorator(state, placeholder),
            textObfuscationMode = if (revealed) TextObfuscationMode.Visible else TextObfuscationMode.RevealLastTyped,
            interactionSource = interactions,
        )
        end()
    }
}

/**
 * The end of a [PassphraseField] that shows or hides it (`.hj-tf-reveal`): the eye, its outline while the passphrase is
 * hidden and solid while it is [revealed], in a 36 dp button that takes touches over the field's whole height. [label]
 * says what it does.
 */
@Composable
public fun PassphraseReveal(revealed: Boolean, label: String, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.fillMaxHeight().width(EndBox).pressable(onToggle, role = Role.Switch, contentDescription = label),
        contentAlignment = Alignment.Center,
    ) {
        VelvetIcon(VelvetGlyph.Eye, null, Modifier.size(FieldGlyph), active = revealed, tint = VelvetTheme.colors.fgDim)
    }
}

/** The end of a [PassphraseField] once it matches the first: the tick, in the status's green. [label] says so. */
@Composable
public fun PassphraseMatched(label: String, modifier: Modifier = Modifier) {
    Box(modifier.size(EndBox), contentAlignment = Alignment.Center) {
        VelvetIcon(VelvetGlyph.Check, label, Modifier.size(FieldGlyph), tint = VelvetTheme.colors.successText)
    }
}
