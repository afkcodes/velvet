package codes.afk.velvet.feature.setup.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.hanji.ButtonKind
import codes.afk.velvet.core.designsystem.hanji.TvCircleButton
import codes.afk.velvet.core.designsystem.hanji.TvPillButton
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.phone.hairlineAt
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.theme.cssLineBox
import codes.afk.velvet.core.designsystem.tv.TvChoicePill
import codes.afk.velvet.core.designsystem.tv.TvLinkField
import codes.afk.velvet.feature.setup.R
import codes.afk.velvet.feature.setup.SetupUiState

private val FormWidth = VelvetSpacing.tvReadableWidth
private val ListWidth = VelvetSpacing.tvReadableWidth / 2

// The top bar's tools (`.ta-nav .tools`): a 40 dp circle at the top right, its glyph 20 dp.
private val SettingsCircle = 40.dp
private val SettingsGlyph = 20.dp

// The form: the title, the words 12 dp under it, the field 24 under them; what went wrong 12 dp under the field, the
// buttons 16 dp under that, Restore 16 dp under them.
private val IntroGap = VelvetSpacing.s3
private val FieldGap = VelvetSpacing.s6
private val UnderField = VelvetSpacing.s3
private val ButtonsTop = VelvetSpacing.s4
private val ButtonGap = VelvetSpacing.s3
private val ColumnGap = VelvetSpacing.s8
private val ContinueTop = VelvetSpacing.s6

/** The added list's label stands 12 dp over the hairline its first row stands under. */
private val LabelBottom = VelvetSpacing.s3

/**
 * First run on TV, D-pad first, on the paper: the link field has focus when the screen opens (OK starts typing with the
 * system keyboard), Down reaches the AIOStreams pill and Add, and Right from there reaches Continue once an add-on is
 * installed. Add-ons are listed at the right as they are installed, each "Added" in the ready green; while a link is
 * checked a pill says so. Up from the field reaches Settings (a circle at the top right, on the first screen only);
 * Down from Add reaches "Restore from a backup" (the first screen, while nothing is added); Back leaves, as it does
 * from any first screen.
 */
@Composable
internal fun SetupTvScreen(
    state: SetupUiState,
    onAdd: (String) -> Unit,
    onToggleAiostreams: () -> Unit,
    onLinkChange: () -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenSettings: (() -> Unit)? = null,
    onRestore: (() -> Unit)? = null,
) {
    val link = rememberLinkField(state.added.size, onLinkChange)
    val fieldFocus = remember { FocusRequester() }
    val settingsFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { fieldFocus.requestFocus() }
    val colors = VelvetTheme.colors
    Box(modifier.fillMaxSize().background(colors.bg).padding(VelvetSpacing.tvOverscan).testTag("screen:setup")) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(ColumnGap)) {
            SetupTvForm(
                state,
                link,
                fieldFocus,
                settingsFocus.takeIf { onOpenSettings != null },
                onAdd,
                onToggleAiostreams,
                onRestore.takeIf { state.added.isEmpty() },
            )
            if (state.added.isNotEmpty()) AddedColumn(state, onContinue)
        }
        if (onOpenSettings != null) {
            // Up from the link field reaches it, and Down or Left comes back to the field.
            TvCircleButton(
                VelvetGlyph.Settings,
                stringResource(R.string.setup_settings),
                onOpenSettings,
                Modifier.align(Alignment.TopEnd)
                    .focusRequester(settingsFocus)
                    .focusProperties {
                        down = fieldFocus
                        left = fieldFocus
                    }
                    .testTag("setup:settings"),
                kind = ButtonKind.Secondary,
                diameter = SettingsCircle,
                glyph = SettingsGlyph,
            )
        }
    }
}

@Composable
private fun SetupTvForm(
    state: SetupUiState,
    link: TextFieldState,
    fieldFocus: FocusRequester,
    settingsFocus: FocusRequester?,
    onAdd: (String) -> Unit,
    onToggleAiostreams: () -> Unit,
    onRestore: (() -> Unit)?,
) {
    Column(Modifier.width(FormWidth).fillMaxHeight(), verticalArrangement = Arrangement.Center) {
        Intro()
        TvLinkField(
            link,
            stringResource(R.string.setup_link_placeholder),
            { onAdd(link.text.toString()) },
            Modifier.padding(top = FieldGap)
                .focusRequester(fieldFocus)
                .focusProperties { if (settingsFocus != null) up = settingsFocus }
                .testTag("setup:link"),
        )
        when {
            state.isAdding -> CheckingPill(Modifier.padding(top = UnderField))
            state.problem != null -> ProblemText(state.problem, Modifier.padding(top = UnderField))
        }
        Row(Modifier.padding(top = ButtonsTop), horizontalArrangement = Arrangement.spacedBy(ButtonGap)) {
            TvChoicePill(
                stringResource(R.string.setup_is_aiostreams),
                state.markAiostreams,
                onToggleAiostreams,
                Modifier.testTag("setup:aiostreams"),
            )
            TvPillButton(
                text = stringResource(if (state.isAdding) R.string.setup_adding else R.string.setup_add),
                onClick = { if (!state.isAdding) onAdd(link.text.toString()) },
                modifier = Modifier.testTag("setup:add"),
                kind = ButtonKind.Primary,
            )
        }
        if (onRestore != null) {
            TvPillButton(
                text = stringResource(R.string.setup_restore),
                onClick = onRestore,
                modifier = Modifier.padding(top = ButtonsTop).testTag("setup:restore"),
                icon = VelvetGlyph.Refresh,
            )
        }
    }
}

/**
 * What is installed so far, at the right, and the way on. The TV's list is ruled, not carded as the phone's: its label
 * where the column starts, a hairline under it and under each row.
 */
@Composable
private fun AddedColumn(state: SetupUiState, onContinue: () -> Unit) {
    val line = VelvetTheme.colors.line
    Column(Modifier.width(ListWidth).fillMaxHeight(), verticalArrangement = Arrangement.Center) {
        AddedLabel(stringResource(R.string.setup_added_heading).uppercase(), Modifier.hairlineAt(line, top = false))
        state.added.forEach { AddedRow(it, place = null, Modifier.hairlineAt(line, top = false)) }
        TvPillButton(
            text = stringResource(R.string.setup_continue),
            onClick = onContinue,
            modifier = Modifier.padding(top = ContinueTop).testTag("setup:continue"),
            kind = ButtonKind.Primary,
        )
    }
}

/** The list's label (`.ap-eyebrow`, already uppercase) in the dim ink, 12 dp over what stands under it. */
@Composable
private fun AddedLabel(text: String, modifier: Modifier = Modifier) {
    val colors = VelvetTheme.colors
    BasicText(
        text,
        modifier.fillMaxWidth().padding(bottom = LabelBottom),
        style = VelvetTheme.type.groupLabel,
        color = { colors.fgDim },
        maxLines = 1,
    )
}

@Composable
private fun Intro() {
    val colors = VelvetTheme.colors
    val type = VelvetTheme.type
    Column {
        BasicText(
            stringResource(R.string.setup_title),
            Modifier.cssLineBox(type.display),
            style = type.display,
            color = { colors.fg },
        )
        BasicText(
            stringResource(R.string.setup_intro),
            modifier = Modifier.padding(top = IntroGap),
            style = type.story,
            color = { colors.fgDim },
        )
    }
}
