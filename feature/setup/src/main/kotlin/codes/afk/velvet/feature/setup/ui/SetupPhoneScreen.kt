package codes.afk.velvet.feature.setup.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import codes.afk.velvet.core.designsystem.component.ButtonStyle
import codes.afk.velvet.core.designsystem.icon.RemixIcon
import codes.afk.velvet.core.designsystem.motion.pagePart
import codes.afk.velvet.core.designsystem.phone.PhoneButton
import codes.afk.velvet.core.designsystem.phone.PhoneLinkField
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.setup.R
import codes.afk.velvet.feature.setup.SetupUiState

/**
 * First run on the phone. The page keeps clear of the system bars and of the keyboard (edge to edge: a scrolling column
 * inside the safe-drawing insets), so the field, Add and the problem text stay visible while typing. The keyboard's Go
 * key adds the add-on, and Paste takes the link from the clipboard. Continue is pinned at the bottom once an add-on is
 * installed.
 */
@Composable
internal fun SetupPhoneScreen(
    state: SetupUiState,
    onAdd: (String) -> Unit,
    onToggleAiostreams: () -> Unit,
    onLinkChange: () -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val link = rememberLinkField(state.added.size, onLinkChange)
    val paste = rememberPaste(link)
    val focus = LocalFocusManager.current
    val submit = {
        focus.clearFocus()
        if (!state.isAdding) onAdd(link.text.toString())
    }
    Column(modifier.fillMaxSize().background(VelvetColors.page).windowInsetsPadding(WindowInsets.safeDrawing)) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = VelvetSpacing.xl),
            verticalArrangement = Arrangement.spacedBy(VelvetSpacing.lg),
        ) {
            Header(Modifier.pagePart(0))
            PhoneLinkField(
                link,
                stringResource(R.string.setup_link_placeholder),
                submit,
                Modifier.pagePart(1).testTag("setup:link"),
            )
            state.problem?.let { ProblemText(it) }
            Actions(state, paste, submit, onToggleAiostreams, Modifier.pagePart(2))
            if (state.added.isNotEmpty()) AddedList(state.added)
        }
        if (state.canContinue) {
            PhoneButton(
                text = stringResource(R.string.setup_continue),
                onClick = onContinue,
                modifier =
                    Modifier.fillMaxWidth()
                        .padding(horizontal = VelvetSpacing.xl, vertical = VelvetSpacing.lg)
                        .testTag("setup:continue"),
                style = ButtonStyle.Primary,
            )
        }
    }
}

@Composable
private fun Header(modifier: Modifier = Modifier) {
    val typography = VelvetTheme.typography
    Column(modifier.padding(top = VelvetSpacing.xxl), verticalArrangement = Arrangement.spacedBy(VelvetSpacing.md)) {
        BasicText(stringResource(R.string.setup_title), style = typography.pageTitle)
        BasicText(stringResource(R.string.setup_intro), style = typography.body)
    }
}

@Composable
private fun Actions(
    state: SetupUiState,
    paste: () -> Unit,
    submit: () -> Unit,
    onToggleAiostreams: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(VelvetSpacing.md)) {
        Row(horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.md)) {
            PhoneButton(
                text = stringResource(R.string.setup_paste),
                onClick = paste,
                modifier = Modifier.testTag("setup:paste"),
            )
            PhoneButton(
                text = stringResource(if (state.isAdding) R.string.setup_adding else R.string.setup_add),
                onClick = submit,
                modifier = Modifier.weight(1f).testTag("setup:add"),
                style = ButtonStyle.Primary,
            )
        }
        PhoneButton(
            text = stringResource(R.string.setup_is_aiostreams),
            onClick = onToggleAiostreams,
            modifier =
                Modifier.fillMaxWidth().testTag("setup:aiostreams").semantics {
                    toggleableState = ToggleableState(state.markAiostreams)
                },
            style = if (state.markAiostreams) ButtonStyle.Primary else ButtonStyle.Secondary,
            icon = if (state.markAiostreams) RemixIcon.Check else null,
            active = state.markAiostreams,
        )
    }
}
