package codes.afk.velvet.feature.setup.ui

import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import codes.afk.velvet.core.designsystem.hanji.Status
import codes.afk.velvet.core.designsystem.hanji.StatusPill
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.phone.GroupRow
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.setup.AddedAddon
import codes.afk.velvet.feature.setup.AddedOffer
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

/** What went wrong and what to do next, in the words of [problem], in Hanji's danger ink (it failed). */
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
    val colors = VelvetTheme.colors
    BasicText(
        text,
        modifier = modifier.testTag("setup:problem"),
        style = VelvetTheme.type.message,
        color = { colors.dangerText },
    )
}

/** While a link is being checked: a status pill that says so, in the waiting blue. */
@Composable
internal fun CheckingPill(modifier: Modifier = Modifier) {
    StatusPill(
        stringResource(R.string.setup_checking),
        Status.Waiting,
        modifier.testTag("setup:checking"),
        icon = VelvetGlyph.Hourglass,
    )
}

/**
 * The add-ons installed so far, one row each under the group's head (a [GroupHead] the caller puts over them): its
 * name, what it offers (the AIOStreams one says it is), and "Added" in the ready green.
 */
@Composable
internal fun AddedRows(added: ImmutableList<AddedAddon>, modifier: Modifier = Modifier) {
    Column(modifier) { added.forEach { AddedRow(it) } }
}

@Composable
private fun AddedRow(addon: AddedAddon) {
    val badge = stringResource(R.string.setup_aiostreams_badge)
    val offers = addon.offers.line()?.let { stringResource(it) }
    val detail =
        when {
            !addon.isAiostreams -> offers
            offers == null -> badge
            else -> stringResource(R.string.setup_added_aiostreams, offers)
        }
    GroupRow(
        addon.name,
        Modifier.testTag("setup:added:${addon.key}").semantics(mergeDescendants = true) {
            contentDescription = if (addon.isAiostreams) "${addon.name}, $badge" else addon.name
        },
        detail = detail,
    ) {
        StatusPill(stringResource(R.string.setup_added_status), Status.Ready, icon = VelvetGlyph.Check)
    }
}

/** What an add-on offers, for the line under its name; nothing to say for one that offers none of these. */
private fun AddedOffer.line(): Int? =
    when (this) {
        AddedOffer.FilmsAndShows -> R.string.setup_added_films_shows
        AddedOffer.Shows -> R.string.setup_added_shows
        AddedOffer.Films -> R.string.setup_added_films
        AddedOffer.CatalogsAndDetails -> R.string.setup_added_catalogs
        AddedOffer.Nothing -> null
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
