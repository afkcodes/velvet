package codes.afk.velvet.core.designsystem.phone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.frost.glassInlay
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

// `.pfield`: 52 tall, radius 26, 18 dp in at the start and 8 at the end, 10 dp between its parts; a 20 dp glyph in
// tertiary Bone; at its end a 36 dp button with its glyph in secondary Bone, or the tick in the "ok" green.
private val FieldHeight = 52.dp
private val FieldRadius = 26.dp
private val FieldStart = 18.dp
private val FieldEnd = 8.dp
private val FieldGap = 10.dp
private val FieldGlyph = 20.dp
private val EndBox = 36.dp

/**
 * A passphrase's field on a sheet (the backup mock's `.pfield`): a capsule set into the sheet's glass (a quiet fill
 * under the glass's rim, never a blur of its own), a lock, and the passphrase as dots, or as words while [revealed]
 * (the last one typed shows for a moment, as Android's password fields do). [placeholder] stands in it while it is
 * empty. The keyboard is a password keyboard with no suggestions, and its action key is [imeAction], which calls
 * [onImeAction], or does what it does by itself (Next moves to the next field) when there is none. At its end stands
 * [end]: [PassphraseReveal], [PassphraseMatched] or nothing.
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
    val typography = VelvetTheme.typography
    Row(
        modifier
            .fillMaxWidth()
            .height(FieldHeight)
            .glassInlay(VelvetColors.chromeInlay, FieldRadius)
            .padding(start = FieldStart, end = FieldEnd),
        horizontalArrangement = Arrangement.spacedBy(FieldGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VelvetIcon(VelvetGlyph.Lock, null, Modifier.size(FieldGlyph), tint = VelvetColors.fg3)
        // The field takes the capsule's whole height, so all of it answers a touch.
        BasicSecureTextField(
            state = state,
            modifier = Modifier.weight(1f).fillMaxHeight(),
            textStyle = if (revealed) typography.field else typography.hiddenSecret,
            keyboardOptions =
                KeyboardOptions(
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Password,
                    imeAction = imeAction,
                ),
            onKeyboardAction = onImeAction?.let { act -> KeyboardActionHandler { act() } },
            cursorBrush = SolidColor(VelvetColors.fg),
            decorator =
                TextFieldDecorator { field ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (state.text.isEmpty()) {
                            BasicText(placeholder, style = typography.field.copy(color = VelvetColors.fg3))
                        }
                        field()
                    }
                },
            textObfuscationMode = if (revealed) TextObfuscationMode.Visible else TextObfuscationMode.RevealLastTyped,
        )
        end()
    }
}

/**
 * The end of a [PassphraseField] that shows or hides it: the eye, line while the passphrase is hidden and whole while
 * it is [revealed], in a 36 dp button that takes touches over the field's whole height. [label] says what it does.
 */
@Composable
public fun PassphraseReveal(revealed: Boolean, label: String, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.fillMaxHeight().width(EndBox).pressable(onToggle, role = Role.Switch, contentDescription = label),
        contentAlignment = Alignment.Center,
    ) {
        VelvetIcon(VelvetGlyph.Eye, null, Modifier.size(FieldGlyph), active = revealed, tint = VelvetColors.fg2)
    }
}

/** The end of a [PassphraseField] once it matches the first: the tick, in the "ok" green. [label] says so. */
@Composable
public fun PassphraseMatched(label: String, modifier: Modifier = Modifier) {
    Box(modifier.size(EndBox), contentAlignment = Alignment.Center) {
        VelvetIcon(VelvetGlyph.Check, label, Modifier.size(FieldGlyph), tint = VelvetColors.ok)
    }
}
