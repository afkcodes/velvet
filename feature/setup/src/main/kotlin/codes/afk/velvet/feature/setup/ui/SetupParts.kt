package codes.afk.velvet.feature.setup.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import codes.afk.velvet.core.designsystem.icon.PhosphorIcon
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.setup.AddedAddon
import codes.afk.velvet.feature.setup.R
import codes.afk.velvet.feature.setup.SetupProblem
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/**
 * The text of the link field. It is the screen's own state, not the ViewModel's: a link is a secret and belongs in the
 * field until it is submitted. [onChange] is called when the user types; the field is emptied when another add-on has
 * been installed ([installed] grew), so the next link starts clean.
 */
@Composable
internal fun rememberLinkField(installed: Int, onChange: () -> Unit): TextFieldState {
    val field = rememberTextFieldState()
    var seen by rememberSaveable { mutableIntStateOf(installed) }
    LaunchedEffect(installed) {
        if (installed != seen) {
            field.clearText()
            seen = installed
        }
    }
    val changed by rememberUpdatedState(onChange)
    LaunchedEffect(field) { snapshotFlow { field.text.toString() }.drop(1).collect { changed() } }
    return field
}

/** What went wrong and what to do next, in the words of [problem]. */
@Composable
internal fun ProblemText(problem: SetupProblem, modifier: Modifier = Modifier) {
    val text =
        when (problem) {
            SetupProblem.EmptyLink -> stringResource(R.string.setup_problem_empty)
            SetupProblem.NotAnAddon -> stringResource(R.string.setup_problem_not_an_addon)
            SetupProblem.Unreachable -> stringResource(R.string.setup_problem_unreachable)
            SetupProblem.Unauthorized -> stringResource(R.string.setup_problem_unauthorized)
            is SetupProblem.ServerError -> stringResource(R.string.setup_problem_server_error, problem.code)
            SetupProblem.Unreadable -> stringResource(R.string.setup_problem_unreadable)
            SetupProblem.Storage -> stringResource(R.string.setup_problem_storage)
        }
    BasicText(
        text,
        modifier = modifier.testTag("setup:problem"),
        style = VelvetTheme.typography.body.copy(color = VelvetColors.warn),
    )
}

/** The add-ons installed so far, one row each; AIOStreams is marked. */
@Composable
internal fun AddedList(added: ImmutableList<AddedAddon>, modifier: Modifier = Modifier) {
    val typography = VelvetTheme.typography
    Column(modifier, verticalArrangement = Arrangement.spacedBy(VelvetSpacing.sm)) {
        BasicText(stringResource(R.string.setup_added_heading).uppercase(), style = typography.eyebrow)
        added.forEach { addon -> AddedRow(addon) }
    }
}

@Composable
private fun AddedRow(addon: AddedAddon) {
    val typography = VelvetTheme.typography
    val badge = stringResource(R.string.setup_aiostreams_badge)
    Row(
        Modifier.fillMaxWidth()
            .background(VelvetColors.card, VelvetShapes.group)
            .padding(horizontal = VelvetSpacing.lg, vertical = VelvetSpacing.md)
            .semantics(mergeDescendants = true) {
                contentDescription = if (addon.isAiostreams) "${addon.name}, $badge" else addon.name
            },
        horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VelvetIcon(
            PhosphorIcon.Check,
            contentDescription = null,
            modifier = Modifier.size(VelvetSpacing.lg),
            tint = VelvetColors.ok,
        )
        BasicText(
            addon.name,
            modifier = Modifier.weight(1f),
            style = typography.cardTitle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (addon.isAiostreams) BasicText(badge.uppercase(), style = typography.eyebrow)
    }
}

/** What the Paste button does: puts the first text on the clipboard into the field, ready to submit. */
@Composable
internal fun rememberPaste(field: TextFieldState): () -> Unit {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    return remember(field, clipboard) {
        {
            scope.launch {
                val pasted = clipboard.getClipEntry()?.clipData?.getItemAt(0)?.text
                if (pasted != null) field.setTextAndPlaceCursorAtEnd(pasted.toString().trim())
            }
        }
    }
}
