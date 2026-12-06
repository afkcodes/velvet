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
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onInterceptKeyBeforeSoftKeyboard
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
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
 * and calls [onGo]; Back ends it too, before the keyboard can take it, so focus is back on the field with the keyboard
 * down and the next arrow moves on from there. An arrow that reaches the field while editing (the keyboard is down)
 * leaves it the way it points in one press, never moving the cursor. [placeholder] shows while the field is empty.
 * Focus is shown by a lighter fill, never a border.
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
 * the text field, given the modifier its editor takes (focusable only while editing; Back and the arrows handled as
 * [leavesOnBackOrArrow] says) and the way to stop editing (its keyboard's action), which closes the keyboard and puts
 * focus back on the surface. Focus is shown by a lighter fill, never a border; at rest the field is [restFill], the
 * card colour on a page.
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
    LaunchedEffect(editing) { if (editing) editor.requestFocus() }
    val keyboard = LocalSoftwareKeyboardController.current
    // Editing ends when focus leaves the editor; this is how the field takes it back, with the keyboard down.
    val stopEditing: () -> Unit = {
        keyboard?.hide()
        frame.requestFocus()
    }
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
                .leavesOnBackOrArrow(stopEditing, LocalFocusManager.current),
            stopEditing,
        )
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

/**
 * Back and the arrows while editing. Back is seen before the keyboard takes it (it would close and leave focus in the
 * editor, where the arrows move the cursor and the next presses seem lost): [stopEditing] closes the keyboard and puts
 * focus back on the field. An arrow reaches the editor only while the keyboard is down: editing stops and focus moves
 * on from the field, as from any control.
 */
private fun Modifier.leavesOnBackOrArrow(stopEditing: () -> Unit, focusManager: FocusManager): Modifier =
    onInterceptKeyBeforeSoftKeyboard { event ->
        if (event.key != Key.Back) return@onInterceptKeyBeforeSoftKeyboard false
        if (event.type == KeyEventType.KeyUp) stopEditing()
        true
    }
    .onPreviewKeyEvent { event ->
        val direction = event.arrow() ?: return@onPreviewKeyEvent false
        if (event.type == KeyEventType.KeyDown) {
            stopEditing()
            focusManager.moveFocus(direction)
        }
        true
    }

private fun KeyEvent.arrow(): FocusDirection? =
    when (key) {
        Key.DirectionUp -> FocusDirection.Up
        Key.DirectionDown -> FocusDirection.Down
        Key.DirectionLeft -> FocusDirection.Left
        Key.DirectionRight -> FocusDirection.Right
        else -> null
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
