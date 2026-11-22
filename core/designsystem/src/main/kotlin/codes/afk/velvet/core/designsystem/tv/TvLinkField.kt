package codes.afk.velvet.core.designsystem.tv

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import codes.afk.velvet.core.designsystem.phone.LinkKeyboard
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetMotion
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

private val FieldHeight = 44.dp
private val FieldPadding = 18.dp

/** A focused field is lighter, never outlined: the card colour with white at 10 % over it. */
private val FocusedFill = Color.White.copy(alpha = 0.10f).compositeOver(VelvetColors.card)

/**
 * A one-line field for a link on TV, held in [state]. The D-pad moves through it like any control: focus alone shows no
 * keyboard, and OK starts editing (the system keyboard opens with the URL layout). The keyboard's Go key ends editing
 * and calls [onGo]; Back ends it too, and focus returns to the field so the D-pad is never stranded inside the
 * keyboard. [placeholder] shows while the field is empty. Focus is shown by a lighter fill, never a border.
 */
@Composable
public fun TvLinkField(state: TextFieldState, placeholder: String, onGo: () -> Unit, modifier: Modifier = Modifier) {
    val interactions = remember { MutableInteractionSource() }
    val focused = interactions.collectIsFocusedAsState().value
    val editor = remember { FocusRequester() }
    val field = remember { FocusRequester() }
    var editing by remember { mutableStateOf(false) }
    EditingFocus(editing, editor, field)
    val fill =
        animateColorAsState(
            if (focused || editing) FocusedFill else VelvetColors.card,
            tween(VelvetMotion.FastMillis, easing = VelvetMotion.standardEasing),
        )
    Surface(
        onClick = { editing = true },
        modifier = modifier.fillMaxWidth().focusRequester(field),
        shape = ClickableSurfaceDefaults.shape(VelvetShapes.group),
        colors = fieldColors(fill.value),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1f, pressedScale = 1f),
        border = noBorder(),
        glow = noGlow(),
        interactionSource = interactions,
    ) {
        val typography = VelvetTheme.typography
        BasicTextField(
            state = state,
            modifier =
                Modifier.focusRequester(editor)
                    .focusProperties { canFocus = editing }
                    .onFocusChanged { if (!it.isFocused && editing) editing = false },
            textStyle = typography.input,
            lineLimits = TextFieldLineLimits.SingleLine,
            cursorBrush = SolidColor(VelvetColors.fg),
            keyboardOptions = LinkKeyboard,
            onKeyboardAction =
                KeyboardActionHandler {
                    editing = false
                    onGo()
                },
            decorator =
                TextFieldDecorator { text ->
                    Box(
                        Modifier.defaultMinSize(minHeight = FieldHeight).padding(horizontal = FieldPadding),
                        Alignment.CenterStart,
                    ) {
                        if (state.text.isEmpty()) {
                            BasicText(placeholder, style = typography.input.copy(color = VelvetColors.fg3))
                        }
                        text()
                    }
                },
        )
    }
}

/** Moves focus into the editor when editing starts and back to the field when it ends. */
@Composable
private fun EditingFocus(editing: Boolean, editor: FocusRequester, field: FocusRequester) {
    var wasEditing by remember { mutableStateOf(false) }
    LaunchedEffect(editing) {
        if (editing) editor.requestFocus() else if (wasEditing) field.requestFocus()
        wasEditing = editing
    }
}

@Composable
private fun fieldColors(fill: Color) =
    ClickableSurfaceDefaults.colors(
        containerColor = fill,
        contentColor = VelvetColors.fg,
        focusedContainerColor = fill,
        focusedContentColor = VelvetColors.fg,
        pressedContainerColor = fill,
        pressedContentColor = VelvetColors.fg,
        disabledContainerColor = fill,
        disabledContentColor = VelvetColors.fg3,
    )
