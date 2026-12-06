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
import androidx.compose.ui.text.TextStyle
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

/** A TV field's cursor, in Bone. */
internal val TvFieldCursor = SolidColor(VelvetColors.fg)

/**
 * A one-line field for a link on TV, held in [state]. The D-pad moves through it like any control: focus alone shows no
 * keyboard, and OK starts editing (the system keyboard opens with the URL layout). The keyboard's Go key ends editing
 * and calls [onGo]; Back ends it too, and focus returns to the field so the D-pad is never stranded inside the
 * keyboard. [placeholder] shows while the field is empty. Focus is shown by a lighter fill, never a border.
 */
@Composable
public fun TvLinkField(state: TextFieldState, placeholder: String, onGo: () -> Unit, modifier: Modifier = Modifier) {
    TvFieldFrame(modifier) { editor, stopEditing ->
        val typography = VelvetTheme.typography
        BasicTextField(
            state = state,
            modifier = editor,
            textStyle = typography.input,
            lineLimits = TextFieldLineLimits.SingleLine,
            cursorBrush = TvFieldCursor,
            keyboardOptions = LinkKeyboard,
            onKeyboardAction =
                KeyboardActionHandler {
                    stopEditing()
                    onGo()
                },
            decorator = tvFieldDecorator(state, placeholder, typography.input),
        )
    }
}

/**
 * What every TV field stands in: a surface the D-pad focuses like any control, which OK turns into editing. [field] is
 * the text field, given the modifier its editor takes (focusable only while editing) and the way to stop editing (its
 * keyboard's action). Focus moves into the editor when editing starts and back to the surface when it ends, Back
 * included. Focus is shown by a lighter fill, never a border; at rest the field is [restFill], the card colour on a
 * page.
 */
@Composable
internal fun TvFieldFrame(
    modifier: Modifier = Modifier,
    restFill: Color = VelvetColors.card,
    field: @Composable (editor: Modifier, stopEditing: () -> Unit) -> Unit,
) {
    val interactions = remember { MutableInteractionSource() }
    val focused = interactions.collectIsFocusedAsState().value
    val editor = remember { FocusRequester() }
    val frame = remember { FocusRequester() }
    var editing by remember { mutableStateOf(false) }
    EditingFocus(editing, editor, frame)
    val fill =
        animateColorAsState(
            if (focused || editing) FocusedFill else restFill,
            tween(VelvetMotion.FastMillis, easing = VelvetMotion.standardEasing),
        )
    Surface(
        onClick = { editing = true },
        modifier = modifier.fillMaxWidth().focusRequester(frame),
        shape = ClickableSurfaceDefaults.shape(VelvetShapes.group),
        colors = fieldColors(fill.value),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1f, pressedScale = 1f),
        border = noBorder(),
        glow = noGlow(),
        interactionSource = interactions,
    ) {
        field(
            Modifier.focusRequester(editor)
                .focusProperties { canFocus = editing }
                .onFocusChanged { if (!it.isFocused && editing) editing = false }
        ) {
            editing = false
        }
    }
}

/** The field's words in the frame's padding, and [placeholder] in tertiary Bone while there are none. */
internal fun tvFieldDecorator(state: TextFieldState, placeholder: String, style: TextStyle): TextFieldDecorator =
    TextFieldDecorator { text ->
        Box(
            Modifier.defaultMinSize(minHeight = FieldHeight).padding(horizontal = FieldPadding),
            Alignment.CenterStart,
        ) {
            if (state.text.isEmpty()) BasicText(placeholder, style = style.copy(color = VelvetColors.fg3))
            text()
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
