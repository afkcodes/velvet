package codes.afk.velvet.feature.setup.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.motion.PressScale
import codes.afk.velvet.core.designsystem.phone.GroupHead
import codes.afk.velvet.core.designsystem.phone.GroupPlace
import codes.afk.velvet.core.designsystem.phone.GroupRow
import codes.afk.velvet.core.designsystem.phone.GroupSwitch
import codes.afk.velvet.core.designsystem.phone.LinkKeyboard
import codes.afk.velvet.core.designsystem.phone.PhoneTextField
import codes.afk.velvet.core.designsystem.phone.PressSource
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.setup.R
import codes.afk.velvet.feature.setup.SetupUiState

// Paste is Hanji's small secondary button (`.hj-btn.sm.secondary`): 34 tall, 14 dp each side of its word.
private val PasteHeight = 34.dp
private val PastePadding = 14.dp

// 12 dp under what is above for what went wrong and the switch's row, 20 dp over the added list; the note 16 dp under
// what is above it, its 14 dp glyph 6 dp from its words.
private val RowTop = VelvetSpacing.s3
private val ListTop = VelvetSpacing.s5
private val NoteTop = VelvetSpacing.s4
private val NoteGap = 6.dp
private val NoteGlyph = 14.dp
private val Side = VelvetSpacing.gutter

/**
 * The link's field with Paste, what went wrong (or that the link is being checked), whether the link is the viewer's
 * AIOStreams (while one is typed), the add-ons added so far and the note that the link stays on this phone.
 */
@Composable
internal fun LinkForm(
    state: SetupUiState,
    link: TextFieldState,
    submit: () -> Unit,
    onToggleAiostreams: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.padding(start = Side, end = Side), horizontalAlignment = Alignment.CenterHorizontally) {
        LinkField(link, submit)
        when {
            state.isAdding -> CheckingPill(Modifier.padding(top = RowTop))
            state.problem != null -> ProblemText(state.problem, Modifier.fillMaxWidth().padding(top = RowTop))
        }
        // The switch's row and the added add-ons are one card of rows.
        val typed = link.text.isNotEmpty()
        val switches = if (typed) 1 else 0
        val rows = switches + state.added.size
        if (rows > 0) GroupHead(null, top = if (typed) RowTop else ListTop)
        if (typed) AiostreamsChoice(state.markAiostreams, onToggleAiostreams, GroupPlace.of(0, rows))
        state.added.forEachIndexed { index, addon -> AddedRow(addon, GroupPlace.of(switches + index, rows)) }
        Note()
    }
}

@Composable
private fun LinkField(link: TextFieldState, submit: () -> Unit) {
    PhoneTextField(
        link,
        stringResource(R.string.setup_link_placeholder),
        Modifier.padding(top = FieldTop),
        fieldModifier = Modifier.testTag("setup:link"),
        leading = VelvetGlyph.Link,
        keyboardOptions = LinkKeyboard,
        onKeyboardAction = KeyboardActionHandler { submit() },
    ) {
        Paste(rememberPaste(link))
    }
}

/** Paste: a small secondary pill, which takes touches over the field's whole height. */
@Composable
private fun Paste(paste: () -> Unit) {
    val colors = VelvetTheme.colors
    Box(
        Modifier.fillMaxHeight().pressable(paste, scale = PressScale.CONTROL).testTag("setup:paste"),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.height(PasteHeight)
                .drawBehind { drawRoundRect(colors.secondary, cornerRadius = CornerRadius(size.height / 2f)) }
                .padding(horizontal = PastePadding),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(
                stringResource(R.string.setup_paste),
                style = VelvetTheme.type.buttonSmall,
                color = { colors.fg },
                maxLines = 1,
            )
        }
    }
}

/**
 * Whether the link typed is the viewer's AIOStreams (the first one is, by default): a row with a switch, its [place] in
 * the card.
 */
@Composable
private fun AiostreamsChoice(on: Boolean, onToggle: () -> Unit, place: GroupPlace) {
    val press = remember { PressSource() }
    GroupRow(
        stringResource(R.string.setup_is_aiostreams),
        place,
        Modifier.testTag("setup:aiostreams").semantics { toggleableState = ToggleableState(on) },
        onClick = onToggle,
        press = press,
    ) {
        GroupSwitch(on, press = press)
    }
}

@Composable
private fun Note() {
    val colors = VelvetTheme.colors
    Row(
        Modifier.padding(top = NoteTop).testTag("setup:note"),
        horizontalArrangement = Arrangement.spacedBy(NoteGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VelvetIcon(VelvetGlyph.Shield, null, Modifier.size(NoteGlyph), tint = colors.fgDim)
        BasicText(stringResource(R.string.setup_note), style = VelvetTheme.type.sub, color = { colors.fgDim })
    }
}
