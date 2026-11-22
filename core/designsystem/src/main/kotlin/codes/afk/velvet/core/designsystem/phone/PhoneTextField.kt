package codes.afk.velvet.core.designsystem.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

/** At least 52 dp tall, above the 48 dp minimum touch target. */
private val FieldHeight = 52.dp
private val FieldPadding = 16.dp

/** The keyboard for a link: the URL layout, no auto-capitalisation or correction, and a Go key that submits. */
internal val LinkKeyboard =
    KeyboardOptions(
        capitalization = KeyboardCapitalization.None,
        autoCorrectEnabled = false,
        keyboardType = KeyboardType.Uri,
        imeAction = ImeAction.Go,
    )

/**
 * A one-line text field for the phone, for a link held in [state]: [placeholder] shows while it is empty, the keyboard
 * is the URL layout, and the keyboard's Go key calls [onGo]. Long-press pastes, as in any text field. The text lives in
 * [state], which the screen owns, so a link never has to travel through a screen's UI state.
 */
@Composable
public fun PhoneLinkField(
    state: TextFieldState,
    placeholder: String,
    onGo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val typography = VelvetTheme.typography
    BasicTextField(
        state = state,
        modifier = modifier.fillMaxWidth().clip(VelvetShapes.card).background(VelvetColors.s2),
        textStyle = typography.input,
        lineLimits = TextFieldLineLimits.SingleLine,
        cursorBrush = SolidColor(VelvetTheme.tint.tint),
        keyboardOptions = LinkKeyboard,
        onKeyboardAction = KeyboardActionHandler { onGo() },
        decorator =
            TextFieldDecorator { field ->
                Box(
                    Modifier.defaultMinSize(minHeight = FieldHeight).padding(horizontal = FieldPadding),
                    Alignment.CenterStart,
                ) {
                    if (state.text.isEmpty()) {
                        BasicText(placeholder, style = typography.input.copy(color = VelvetColors.fg3))
                    }
                    field()
                }
            },
    )
}
