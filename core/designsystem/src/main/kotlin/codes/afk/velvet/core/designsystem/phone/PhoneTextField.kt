package codes.afk.velvet.core.designsystem.phone

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.motion.PressScale
import codes.afk.velvet.core.designsystem.theme.VelvetColorScheme
import codes.afk.velvet.core.designsystem.theme.VelvetRadius
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

/**
 * The keyboard for an add-on's link, on the phone's and the TV's fields: the URL layout, no auto-capitalisation or
 * correction, and a Go key that submits.
 */
public val LinkKeyboard: KeyboardOptions =
    KeyboardOptions(
        capitalization = KeyboardCapitalization.None,
        autoCorrectEnabled = false,
        keyboardType = KeyboardType.Uri,
        imeAction = ImeAction.Go,
    )

// Hanji's field (`.hj-field`): 48 tall, 14 dp in at the start (a search field 16) and 8 at the end, 10 dp between its
// parts, an 18 dp glyph; the first surface under a hairline, and the accent's 1.5 dp ring inside its edge while
// focused.
private val FieldHeight = 48.dp
private val FieldStart = 14.dp
private val SearchStart = 16.dp
private val FieldEnd = 8.dp
private val FieldGap = 10.dp
private val FieldGlyph = 18.dp
private val Hairline = 1.dp
private val FocusRing = 1.5.dp

// `.hj-tf-clear`: a 28 dp button, its 14 dp cross on a 20 dp disc of the ink at 9 %.
private val ClearBox = 28.dp
private val ClearDisc = 20.dp
private val ClearGlyph = 14.dp
private const val CLEAR_DISC_ALPHA = .09f

/**
 * A one-line field on the phone (Hanji's TextField), holding [state]: an optional [leading] glyph, the words (or
 * [placeholder] in the dim ink while there are none), and what [end] puts at its end (a [FieldClear]). [search] makes
 * it the search field: a pill, its glyph turning to the accent while it is focused. The keyboard is [keyboardOptions],
 * its action key [onKeyboardAction]. [fieldModifier] is the text field's own (a test's tag for typing into it).
 */
@Composable
public fun PhoneTextField(
    state: TextFieldState,
    placeholder: String,
    modifier: Modifier = Modifier,
    fieldModifier: Modifier = Modifier,
    leading: VelvetGlyph? = null,
    search: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onKeyboardAction: KeyboardActionHandler? = null,
    end: @Composable RowScope.() -> Unit = {},
) {
    val colors = VelvetTheme.colors
    val type = VelvetTheme.type
    val interactions = remember { MutableInteractionSource() }
    val focused = interactions.collectIsFocusedAsState().value
    FieldFrame(focused, search, modifier) {
        if (leading != null) {
            val ink = if (focused && search) colors.accent else colors.fgDim
            VelvetIcon(leading, null, Modifier.size(FieldGlyph), active = focused && search, tint = ink)
        }
        BasicTextField(
            state = state,
            modifier = Modifier.weight(1f).fillMaxHeight().then(fieldModifier),
            textStyle = remember(type, colors) { type.field.copy(color = colors.fg) },
            lineLimits = TextFieldLineLimits.SingleLine,
            cursorBrush = SolidColor(colors.accent),
            keyboardOptions = keyboardOptions,
            onKeyboardAction = onKeyboardAction,
            interactionSource = interactions,
            decorator = fieldDecorator(state, placeholder),
        )
        end()
    }
}

/**
 * What a phone field stands in (`.hj-field`): a row 48 tall on the first surface under a hairline, at Hanji's small
 * radius or, for [search], a pill; while [focused], the accent's ring inside its edge in place of the hairline.
 */
@Composable
internal fun FieldFrame(
    focused: Boolean,
    search: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = VelvetTheme.colors
    Row(
        modifier
            .fillMaxWidth()
            .height(FieldHeight)
            .fieldFill(colors, focused, if (search) null else VelvetRadius.sm)
            .padding(start = if (search) SearchStart else FieldStart, end = FieldEnd),
        horizontalArrangement = Arrangement.spacedBy(FieldGap),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** The words of a field and its [placeholder] while it is empty, centred in its height. */
internal fun fieldDecorator(state: TextFieldState, placeholder: String): TextFieldDecorator =
    TextFieldDecorator { text ->
        Box(contentAlignment = Alignment.CenterStart) {
            if (state.text.isEmpty()) {
                val colors = VelvetTheme.colors
                BasicText(placeholder, style = VelvetTheme.type.placeholder, color = { colors.fgDim }, maxLines = 1)
            }
            text()
        }
    }

/**
 * The end of a field that empties it (`.hj-tf-clear`): a cross on a small disc. [label] says what it does; it takes
 * touches over the field's height.
 */
@Composable
public fun FieldClear(label: String, onClear: () -> Unit, modifier: Modifier = Modifier) {
    val colors = VelvetTheme.colors
    Box(
        modifier
            .fillMaxHeight()
            .pressable(onClear, scale = PressScale.CONTROL, contentDescription = label)
            .size(ClearBox)
            .drawWithCache {
                val disc = colors.fg.copy(alpha = CLEAR_DISC_ALPHA)
                onDrawBehind { drawCircle(disc, radius = ClearDisc.toPx() / 2f) }
            },
        contentAlignment = Alignment.Center,
    ) {
        VelvetIcon(VelvetGlyph.Close, null, Modifier.size(ClearGlyph), tint = colors.fgDim)
    }
}

/**
 * The field's fill and its edge: a hairline at rest, the accent's ring while [focused]; a pill when [corner] is null.
 */
private fun Modifier.fieldFill(colors: VelvetColorScheme, focused: Boolean, corner: Dp?): Modifier = drawWithCache {
    val radius = corner?.toPx() ?: (size.height / 2f)
    val edge = (if (focused) FocusRing else Hairline).toPx()
    val half = edge / 2f
    val stroke = Stroke(edge)
    val ink: Color = if (focused) colors.accent else colors.line
    onDrawBehind {
        drawRoundRect(colors.surface, cornerRadius = CornerRadius(radius))
        drawRoundRect(
            ink,
            topLeft = Offset(half, half),
            size = Size(size.width - edge, size.height - edge),
            cornerRadius = CornerRadius(radius - half),
            style = stroke,
        )
    }
}
