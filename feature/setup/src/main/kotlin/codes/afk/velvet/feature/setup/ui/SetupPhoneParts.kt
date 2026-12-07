package codes.afk.velvet.feature.setup.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.frost.frostGlass
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.phone.GroupCard
import codes.afk.velvet.core.designsystem.phone.GroupRow
import codes.afk.velvet.core.designsystem.phone.GroupSwitch
import codes.afk.velvet.core.designsystem.phone.LinkKeyboard
import codes.afk.velvet.core.designsystem.phone.PressSource
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.phone.rememberPressed
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.setup.AddedAddon
import codes.afk.velvet.feature.setup.AddedOffer
import codes.afk.velvet.feature.setup.R
import codes.afk.velvet.feature.setup.SetupUiState

// `.field`: a capsule of frost 48 tall, 16 dp before a 20 dp glyph, 10 between its parts, 8 after Paste.
private val FieldHeight = 48.dp
private val FieldStart = 16.dp
private val FieldEnd = 8.dp
private val FieldGap = 10.dp
private val FieldGlyph = 20.dp

// `.pastebtn`: a pill of the chrome's 10 %, 36 tall, 14 dp each side of its word.
private val PasteHeight = 36.dp
private val PastePadding = 14.dp

// `.okrow` and `.note`: 12 dp under what is above, 12 by 14 dp inside, radius 16, a 22 dp glyph 10 dp from its words;
// the note 14 dp under it, its 14 dp glyph 6 dp from its words.
private val RowTop = 12.dp
private val OkShape = RoundedCornerShape(16.dp)
private val OkVertical = 12.dp
private val OkHorizontal = 14.dp
private val OkGap = 10.dp
private val OkGlyph = 22.dp
private val NoteTop = 14.dp
private val NoteGap = 6.dp
private val NoteGlyph = 14.dp
private val Side = 20.dp
private val RimWidth = 1.dp

/**
 * The link's field of frost with Paste, what went wrong, whether the link is the viewer's AIOStreams (while one is
 * typed), the add-ons added so far and the note that the link stays on this phone.
 */
@Composable
internal fun LinkForm(
    state: SetupUiState,
    link: TextFieldState,
    submit: () -> Unit,
    onToggleAiostreams: () -> Unit,
    stage: Backdrop,
    modifier: Modifier = Modifier,
) {
    Column(modifier.padding(start = Side, end = Side), horizontalAlignment = Alignment.CenterHorizontally) {
        LinkField(link, submit, stage)
        state.problem?.let { ProblemText(it, Modifier.fillMaxWidth().padding(top = RowTop)) }
        if (link.text.isNotEmpty()) AiostreamsChoice(state.markAiostreams, onToggleAiostreams)
        state.added.forEach { AddedRow(it) }
        Note()
    }
}

@Composable
private fun LinkField(link: TextFieldState, submit: () -> Unit, stage: Backdrop) {
    val typography = VelvetTheme.typography
    val paste = rememberPaste(link)
    Row(
        Modifier.padding(top = FieldTop)
            .fillMaxWidth()
            .height(FieldHeight)
            .frostGlass(stage)
            .padding(start = FieldStart, end = FieldEnd),
        horizontalArrangement = Arrangement.spacedBy(FieldGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VelvetIcon(VelvetGlyph.Link, null, Modifier.size(FieldGlyph), tint = VelvetColors.fg3)
        // The field takes the capsule's whole height, so all of it answers a touch.
        val placeholder = stringResource(R.string.setup_link_placeholder)
        BasicTextField(
            state = link,
            modifier = Modifier.weight(1f).fillMaxHeight().testTag("setup:link"),
            textStyle = typography.field,
            lineLimits = TextFieldLineLimits.SingleLine,
            cursorBrush = SolidColor(VelvetColors.fg),
            keyboardOptions = LinkKeyboard,
            onKeyboardAction = KeyboardActionHandler { submit() },
            decorator =
                TextFieldDecorator { field ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (link.text.isEmpty()) {
                            BasicText(placeholder, style = typography.field.copy(color = VelvetColors.fg3))
                        }
                        field()
                    }
                },
        )
        // The pill is 36 tall; it takes touches over the field's whole height.
        Box(
            Modifier.fillMaxHeight().pressable(paste).testTag("setup:paste"),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.height(PasteHeight)
                    .background(VelvetColors.chromeOn, VelvetShapes.pill)
                    .padding(horizontal = PastePadding),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(stringResource(R.string.setup_paste), style = typography.inlineAction)
            }
        }
    }
}

/** Whether the link typed is the viewer's AIOStreams (the first one is, by default): a row with a switch. */
@Composable
private fun AiostreamsChoice(on: Boolean, onToggle: () -> Unit) {
    val press = remember { PressSource() }
    GroupCard(Modifier.padding(top = RowTop)) {
        GroupRow(
            stringResource(R.string.setup_is_aiostreams),
            Modifier.testTag("setup:aiostreams").semantics { toggleableState = ToggleableState(on) },
            icon = VelvetGlyph.Addons,
            onClick = onToggle,
            press = press,
        ) {
            GroupSwitch(on, press = press)
        }
    }
}

/** An add-on that is in (`.okrow`): its name and what it is, beside a tick. */
@Composable
private fun AddedRow(addon: AddedAddon) {
    val typography = VelvetTheme.typography
    Row(
        Modifier.padding(top = RowTop)
            .fillMaxWidth()
            .background(VelvetColors.group, OkShape)
            .border(RimWidth, VelvetColors.groupRim, OkShape)
            .padding(horizontal = OkHorizontal, vertical = OkVertical)
            .testTag("setup:added:${addon.key}"),
        horizontalArrangement = Arrangement.spacedBy(OkGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VelvetIcon(VelvetGlyph.Watched, null, Modifier.size(OkGlyph), active = true, tint = VelvetColors.fg)
        Column {
            BasicText(addon.name, style = typography.strong, maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicText(
                stringResource(addon.offers.line()),
                style = typography.note,
            )
        }
    }
}

private fun AddedOffer.line(): Int =
    when (this) {
        AddedOffer.FilmsAndShows -> R.string.setup_added_films_shows
        AddedOffer.Shows -> R.string.setup_added_shows
        AddedOffer.Films -> R.string.setup_added_films
        AddedOffer.CatalogsAndDetails -> R.string.setup_added_catalogs
        AddedOffer.Nothing -> R.string.setup_added_line
    }

@Composable
private fun Note() {
    Row(
        Modifier.padding(top = NoteTop).testTag("setup:note"),
        horizontalArrangement = Arrangement.spacedBy(NoteGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VelvetIcon(VelvetGlyph.Shield, null, Modifier.size(NoteGlyph), tint = VelvetColors.fg3)
        BasicText(stringResource(R.string.setup_note), style = VelvetTheme.typography.note)
    }
}

// `.restorepill`: a pill of frost 44 tall (laid out 48 for the thumb), 18 dp each side, an 18 dp glyph 8 dp before
// 14.5 semibold words.
private val RestoreHeight = 44.dp
private val RestoreTarget = 48.dp
private val RestorePadding = 18.dp
private val RestoreGap = 8.dp
private val RestoreGlyph = 18.dp

/** "Restore from a backup": a pill of frost over the Add pill, for a phone that has nothing on it yet. */
@Composable
internal fun RestorePill(onClick: () -> Unit, stage: Backdrop, modifier: Modifier = Modifier) {
    val source = remember { PressSource() }
    val pressed = rememberPressed(source)
    Box(
        modifier.height(RestoreTarget).pressable(onClick, source = source),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.height(RestoreHeight).frostGlass(stage).padding(horizontal = RestorePadding),
            horizontalArrangement = Arrangement.spacedBy(RestoreGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VelvetIcon(
                VelvetGlyph.Refresh,
                null,
                Modifier.size(RestoreGlyph),
                tint = VelvetColors.chrome,
                active = pressed.value,
            )
            BasicText(
                stringResource(R.string.setup_restore),
                style = VelvetTheme.typography.strong.copy(color = VelvetColors.chrome),
            )
        }
    }
}
