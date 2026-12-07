package codes.afk.velvet.feature.setup.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import codes.afk.velvet.core.designsystem.component.ButtonStyle
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.TvButton
import codes.afk.velvet.core.designsystem.tv.TvLinkField
import codes.afk.velvet.core.designsystem.tv.TvRoundButton
import codes.afk.velvet.feature.setup.R
import codes.afk.velvet.feature.setup.SetupUiState

private val FormWidth = VelvetSpacing.tvReadableWidth
private val ListWidth = VelvetSpacing.tvReadableWidth / 2

/**
 * First run on TV, D-pad first: the link field has focus when the screen opens (OK starts typing with the system
 * keyboard), Down reaches the AIOStreams switch and Add, and Right from there reaches Continue once an add-on is
 * installed. Add-ons are listed at the right as they are installed. Up from the field reaches Settings (a round button
 * at the top right, on the first screen only); Down from Add reaches "Restore from a backup" (the first screen, while
 * nothing is added); Back leaves, as it does from any first screen.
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
    Box(modifier.fillMaxSize().background(VelvetColors.page).padding(VelvetSpacing.tvOverscan)) {
        SetupTvContent(
            state,
            link,
            fieldFocus,
            settingsFocus.takeIf { onOpenSettings != null },
            onAdd,
            onToggleAiostreams,
            onContinue,
            onRestore.takeIf { state.added.isEmpty() },
        )
        if (onOpenSettings != null) {
            // Up from the link field reaches it, and Down or Left comes back to the field.
            TvRoundButton(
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
            )
        }
    }
}

@Composable
private fun SetupTvContent(
    state: SetupUiState,
    link: TextFieldState,
    fieldFocus: FocusRequester,
    settingsFocus: FocusRequester?,
    onAdd: (String) -> Unit,
    onToggleAiostreams: () -> Unit,
    onContinue: () -> Unit,
    onRestore: (() -> Unit)?,
) {
    Row(
        Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.xxl),
    ) {
        Column(Modifier.width(FormWidth).fillMaxHeight(), verticalArrangement = Arrangement.Center) {
            Intro()
            Spacer(Modifier.height(VelvetSpacing.xl))
            TvLinkField(
                link,
                stringResource(R.string.setup_link_placeholder),
                { onAdd(link.text.toString()) },
                Modifier.focusRequester(fieldFocus)
                    .focusProperties { if (settingsFocus != null) up = settingsFocus }
                    .testTag("setup:link"),
            )
            state.problem?.let { ProblemText(it, Modifier.padding(top = VelvetSpacing.md)) }
            Row(
                Modifier.padding(top = VelvetSpacing.lg),
                horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.md),
            ) {
                AiostreamsSwitch(state.markAiostreams, onToggleAiostreams)
                TvButton(
                    text = stringResource(if (state.isAdding) R.string.setup_adding else R.string.setup_add),
                    onClick = { if (!state.isAdding) onAdd(link.text.toString()) },
                    modifier = Modifier.testTag("setup:add"),
                    style = ButtonStyle.Primary,
                )
            }
            if (onRestore != null) {
                TvButton(
                    text = stringResource(R.string.setup_restore),
                    onClick = onRestore,
                    modifier = Modifier.padding(top = VelvetSpacing.lg).testTag("setup:restore"),
                    icon = VelvetGlyph.Refresh,
                )
            }
        }
        if (state.added.isNotEmpty()) {
            Column(
                Modifier.width(ListWidth).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(VelvetSpacing.xl, Alignment.CenterVertically),
            ) {
                AddedList(state.added)
                TvButton(
                    text = stringResource(R.string.setup_continue),
                    onClick = onContinue,
                    modifier = Modifier.testTag("setup:continue"),
                    style = ButtonStyle.Primary,
                )
            }
        }
    }
}

@Composable
private fun Intro() {
    val typography = VelvetTheme.typography
    Column {
        BasicText(stringResource(R.string.setup_title), style = typography.pageTitle)
        BasicText(
            stringResource(R.string.setup_intro),
            modifier = Modifier.padding(top = VelvetSpacing.md),
            style = typography.body,
        )
    }
}

/** A pill that is on (the tint, with a check) or off (plain): the add-on being added is, or is not, AIOStreams. */
@Composable
private fun AiostreamsSwitch(on: Boolean, onToggle: () -> Unit) {
    TvButton(
        text = stringResource(R.string.setup_is_aiostreams),
        onClick = onToggle,
        modifier = Modifier.testTag("setup:aiostreams").semantics { toggleableState = ToggleableState(on) },
        style = if (on) ButtonStyle.Primary else ButtonStyle.Secondary,
        icon = if (on) VelvetGlyph.Check else null,
        active = on,
    )
}
