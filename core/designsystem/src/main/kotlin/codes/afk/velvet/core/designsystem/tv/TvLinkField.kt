package codes.afk.velvet.core.designsystem.tv

import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onInterceptKeyBeforeSoftKeyboard
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.focus.FocusLook
import codes.afk.velvet.core.designsystem.focus.TvFocusProgress
import codes.afk.velvet.core.designsystem.hanji.TvFocusSurface
import codes.afk.velvet.core.designsystem.phone.LinkKeyboard
import codes.afk.velvet.core.designsystem.theme.VelvetColorScheme
import codes.afk.velvet.core.designsystem.theme.VelvetRadius
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import kotlinx.coroutines.awaitCancellation

// Hanji's field (`.hj-field`): 48 tall, 14 dp in, Hanji's small radius.
private val FieldHeight = 48.dp
private val FieldPadding = 14.dp

/** A field never grows with focus: it is as wide as its dialog or its column, and would clip at its edge. */
private const val FIELD_SCALE = 1f

/**
 * A one-line field for a link on TV, held in [state]. The D-pad moves through it like any control: focus alone shows no
 * keyboard, and OK starts editing (the system keyboard opens with the URL layout). The keyboard's Go key ends editing
 * and calls [onGo]; Back ends it too, before the keyboard can take it, so focus is back on the field with the keyboard
 * down and the next arrow moves on from there. An arrow that reaches the field while editing (the keyboard is down)
 * leaves it the way it points in one press, never moving the cursor. [placeholder] shows while the field is empty. It
 * looks like Hanji's field (the first surface under a hairline); focus, and editing, is the one TV focus with no
 * picture: the accent's ring on the lighter surface.
 */
@Composable
public fun TvLinkField(state: TextFieldState, placeholder: String, onGo: () -> Unit, modifier: Modifier = Modifier) {
    TvFieldFrame(modifier) { editor, stopEditing ->
        val colors = VelvetTheme.colors
        val type = VelvetTheme.type
        BasicTextField(
            state = state,
            modifier = editor,
            textStyle = remember(type, colors) { type.field.copy(color = colors.fg) },
            lineLimits = TextFieldLineLimits.SingleLine,
            cursorBrush = SolidColor(colors.accent),
            keyboardOptions = LinkKeyboard,
            onKeyboardAction =
                KeyboardActionHandler {
                    stopEditing()
                    onGo()
                },
            decorator = tvFieldDecorator(state, placeholder, colors),
        )
    }
}

/**
 * What every TV field stands in: a surface the D-pad focuses like any control, which OK turns into editing. [field] is
 * the text field, given the modifier its editor takes (focusable only while editing; Back and the arrows handled as
 * [leavesOnBackOrArrow] says) and the way to stop editing (its keyboard's action), which closes the keyboard and puts
 * focus back on the surface. While editing, focus is inside the field, and the field keeps its focused look.
 */
@Composable
internal fun TvFieldFrame(
    modifier: Modifier = Modifier,
    field: @Composable (editor: Modifier, stopEditing: () -> Unit) -> Unit,
) {
    val colors = VelvetTheme.colors
    val interactions = remember { MutableInteractionSource() }
    val progress = remember { TvFocusProgress() }
    val look = remember(colors) { fieldLook(colors) }
    val editor = remember { FocusRequester() }
    val frame = remember { FocusRequester() }
    var editing by remember { mutableStateOf(false) }
    LaunchedEffect(editing) {
        if (!editing) return@LaunchedEffect
        editor.requestFocus()
        // The editor's focus is the field's: it is reported as focus on the frame until editing ends.
        val within = FocusInteraction.Focus()
        interactions.emit(within)
        try {
            awaitCancellation()
        } finally {
            interactions.tryEmit(FocusInteraction.Unfocus(within))
        }
    }
    val keyboard = LocalSoftwareKeyboardController.current
    // Editing ends when focus leaves the editor; this is how the field takes it back, with the keyboard down.
    val stopEditing: () -> Unit = {
        keyboard?.hide()
        frame.requestFocus()
    }
    TvFocusSurface(
        onClick = { editing = true },
        look = look,
        progress = progress,
        modifier = modifier.fillMaxWidth().focusRequester(frame),
        interactions = interactions,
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

/** A field at rest is the first surface under a hairline; focused, the lighter surface under the accent's ring. */
private fun fieldLook(colors: VelvetColorScheme): FocusLook =
    FocusLook(
        rest = colors.surface,
        restLine = colors.line,
        plain = colors.focusSurface,
        ring = colors.accent,
        tint = null,
        corner = VelvetRadius.sm,
        scale = FIELD_SCALE,
    )

/** The field's words in its padding, and [placeholder] in the dim ink while there are none. */
internal fun tvFieldDecorator(
    state: TextFieldState,
    placeholder: String,
    colors: VelvetColorScheme,
): TextFieldDecorator = TextFieldDecorator { text ->
    Box(
        Modifier.defaultMinSize(minHeight = FieldHeight).padding(horizontal = FieldPadding),
        Alignment.CenterStart,
    ) {
        if (state.text.isEmpty()) {
            BasicText(placeholder, style = VelvetTheme.type.placeholder, color = { colors.fgDim }, maxLines = 1)
        }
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
