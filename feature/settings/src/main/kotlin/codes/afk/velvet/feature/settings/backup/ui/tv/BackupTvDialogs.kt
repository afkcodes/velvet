package codes.afk.velvet.feature.settings.backup.ui.tv

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import codes.afk.velvet.core.designsystem.hanji.ButtonKind
import codes.afk.velvet.core.designsystem.hanji.TvPillButton
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.TvListRow
import codes.afk.velvet.core.designsystem.tv.TvPassphraseField
import codes.afk.velvet.feature.settings.R
import codes.afk.velvet.feature.settings.backup.BackupActions
import codes.afk.velvet.feature.settings.backup.BackupTask
import codes.afk.velvet.feature.settings.backup.BackupUiState
import codes.afk.velvet.feature.settings.backup.FolderListing
import codes.afk.velvet.feature.settings.backup.PassphraseCheck
import codes.afk.velvet.feature.settings.backup.checkPassphrase
import codes.afk.velvet.feature.settings.backup.hint
import codes.afk.velvet.feature.settings.backup.sentence
import codes.afk.velvet.feature.settings.backup.toChars
import codes.afk.velvet.feature.settings.ui.RowContent
import codes.afk.velvet.feature.settings.ui.SettingsRow
import codes.afk.velvet.feature.settings.ui.TvRowInset
import codes.afk.velvet.feature.settings.ui.outset
import codes.afk.velvet.feature.settings.ui.rowLine
import codes.afk.velvet.feature.settings.ui.surfaceCard

// As Cast and crew's dialog on TV: Hanji's surface 520 wide, 24 dp in, its parts 12 apart; the folder's list at
// most this tall before it scrolls.
private val DialogWidth = 520.dp
private val ListMostHeight = 280.dp
private val HintGlyph = 14.dp
private val HintGap = 8.dp
private val DialogPadding = 24.dp
private val DialogGap = 12.dp

/** Room around the folder's rows for their focus ring, which the list would otherwise clip. */
private val RingRoom = 4.dp

/** Which dialog is over the TV's Backup page. */
@Immutable
internal sealed interface BackupTvDialog {
    /** "Lock your backup": the passphrase twice, then Save backup. */
    data object Lock : BackupTvDialog

    /** The backups in Velvet's folder, to choose one to restore (a TV with no picker). */
    data object Folder : BackupTvDialog

    /** The passphrase of the backup [source], then Restore. */
    data class Restore(val source: String) : BackupTvDialog
}

/**
 * The dialog [open] over the page. Each closes with Back; [onShow] shows another in its place (a backup chosen from the
 * folder asks for its passphrase) or none.
 */
@Composable
internal fun BackupTvDialogs(
    open: BackupTvDialog,
    state: BackupUiState,
    actions: BackupActions,
    onShow: (BackupTvDialog?) -> Unit,
) {
    when (open) {
        BackupTvDialog.Lock -> LockDialog(state, actions) { onShow(null) }
        BackupTvDialog.Folder ->
            FolderDialog(state, actions::onListFolder, { onShow(BackupTvDialog.Restore(it)) }) { onShow(null) }
        is BackupTvDialog.Restore ->
            RestoreDialog(open.source, state, actions) {
                // A restore's problem belongs to its dialog: it goes with it.
                actions.onProblemShown()
                onShow(null)
            }
    }
}

/**
 * The passphrase and the same again, shown or hidden together, what is still needed, and Save backup, which asks the
 * picker where the file goes (or, with no picker, saves it into Velvet's folder) and closes. The fields live here only.
 */
@Composable
private fun LockDialog(state: BackupUiState, actions: BackupActions, onDismiss: () -> Unit) {
    val first = remember { TextFieldState() }
    val second = remember { TextFieldState() }
    var revealed by remember { mutableStateOf(false) }
    var insisted by remember { mutableStateOf(false) }
    val check by remember { derivedStateOf { checkPassphrase(first.text, second.text) } }
    val saved = {
        first.clearText()
        second.clearText()
        onDismiss()
    }
    val save: () -> Unit = {
        when {
            check != PassphraseCheck.Ready -> {
                insisted = true
            }
            state.folder != null -> {
                actions.onSaveInFolder(first.text.toChars())
                saved()
            }
            else ->
                actions.onChooseTarget(state.fileName) { target ->
                    actions.onSave(target, first.text.toChars())
                    saved()
                }
        }
    }
    val action = remember { FocusRequester() }
    BackupDialog(R.string.backup_lock_title, R.string.backup_lock_line, "backup:lock-dialog", onDismiss) { start ->
        val passphrase = stringResource(R.string.backup_passphrase)
        TvPassphraseField(first, passphrase, {}, Modifier.focusRequester(start).testTag("backup:passphrase"), revealed)
        val again = stringResource(R.string.backup_passphrase_again)
        TvPassphraseField(second, again, save, Modifier.downTo(action).testTag("backup:passphrase-again"), revealed)
        Hint(stringResource(check.hint), warns = insisted && check != PassphraseCheck.Ready)
        ButtonRow {
            ActionButton(R.string.backup_save, VelvetGlyph.Download, busy = false, save, "backup:save", action)
            RevealButton(revealed) { revealed = !revealed }
        }
    }
}

/**
 * Down from the last field goes to the dialog's action: the eye beside it stands nearer the field's middle, and the
 * search would pick it, so OK would show the passphrase instead of acting on it.
 */
private fun Modifier.downTo(action: FocusRequester): Modifier = focusProperties { down = action }

/** The chosen backup's passphrase, once; why it did not open, when it did not; and Restore. */
@Composable
private fun RestoreDialog(source: String, state: BackupUiState, actions: BackupActions, onDismiss: () -> Unit) {
    val passphrase = remember { TextFieldState() }
    var revealed by remember { mutableStateOf(false) }
    val restoring = state.task == BackupTask.Restoring
    val restore = { if (!restoring) actions.onRestore(source, passphrase.text.toChars()) }
    val action = remember { FocusRequester() }
    BackupDialog(R.string.backup_open_title, R.string.backup_open_line, "backup:restore-dialog", onDismiss) { start ->
        TvPassphraseField(
            passphrase,
            stringResource(R.string.backup_passphrase),
            restore,
            Modifier.focusRequester(start).downTo(action).testTag("backup:open-passphrase"),
            revealed,
        )
        state.problem?.takeIf { it.duringRestore }?.let { Hint(stringResource(it.sentence), warns = true) }
        ButtonRow {
            ActionButton(R.string.backup_open_action, VelvetGlyph.LockOpen, restoring, restore, "backup:open", action)
            RevealButton(revealed) { revealed = !revealed }
        }
    }
}

/**
 * What Velvet's folder holds: its backups as rows (the name, when it was written), focus on the newest; or, while it is
 * read, when it is empty or when it cannot be read, a sentence and Look again, which has focus.
 */
@Composable
private fun FolderDialog(
    state: BackupUiState,
    onLookAgain: () -> Unit,
    onChoose: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val listing = state.listing
    val backups = (listing as? FolderListing.Found)?.backups.orEmpty()
    BackupDialog(
        R.string.backup_folder_title,
        R.string.backup_folder_line,
        "backup:folder-dialog",
        onDismiss,
        listing,
    ) { start ->
        if (backups.isEmpty()) {
            val sentence =
                when (listing) {
                    FolderListing.Unreadable -> R.string.backup_folder_unreadable
                    is FolderListing.Found -> R.string.backup_folder_empty
                    else -> R.string.backup_folder_looking
                }
            val ink = VelvetTheme.colors.fg
            BasicText(
                stringResource(sentence),
                Modifier.testTag("backup:folder-line"),
                style = VelvetTheme.type.story,
                color = { ink },
            )
            // Where a backup is to be copied, on a line of its own so it reads (and is typed) whole.
            if (listing != null && listing != FolderListing.Looking) FolderPath(state.folder.orEmpty())
            TvPillButton(
                stringResource(R.string.backup_folder_again),
                onLookAgain,
                Modifier.focusRequester(start).testTag("backup:look-again"),
                icon = VelvetGlyph.Refresh,
                busy = listing == null || listing == FolderListing.Looking,
            )
        } else {
            LazyColumn(
                Modifier.heightIn(max = ListMostHeight)
                    .outset(TvRowInset + RingRoom)
                    .focusRestorer()
                    .testTag("backup:folder-list"),
                contentPadding = PaddingValues(RingRoom),
            ) {
                itemsIndexed(backups, key = { _, backup -> backup.document }, contentType = { _, _ -> "backup" }) {
                    index,
                    backup ->
                    val first = if (index == 0) Modifier.focusRequester(start) else Modifier
                    TvListRow(
                        onClick = { onChoose(backup.document) },
                        modifier =
                            first.fillMaxWidth().rowLine(VelvetTheme.colors).testTag("backup:in-folder:${backup.name}"),
                    ) { inks ->
                        RowContent(SettingsRow.Value(backup.document, backup.name, backup.at, ""), inks)
                    }
                }
            }
        }
    }
}

/**
 * A dialog of the page: its [title], what it is about ([line]) and [content], on a card. Focus goes to what [content]
 * puts the requester it is given on, as the dialog opens and again each time [focusKey] changes (what it shows does).
 */
@Composable
private fun BackupDialog(
    @StringRes title: Int,
    @StringRes line: Int,
    tag: String,
    onDismiss: () -> Unit,
    focusKey: Any? = null,
    content: @Composable ColumnScope.(start: FocusRequester) -> Unit,
) {
    val colors = VelvetTheme.colors
    val type = VelvetTheme.type
    Dialog(onDismissRequest = onDismiss) {
        val start = remember { FocusRequester() }
        LaunchedEffect(focusKey) {
            // The dialog's own content is laid out a frame after it opens: one frame later there is something to focus.
            withFrameNanos {}
            start.requestFocus()
        }
        Column(
            Modifier.width(DialogWidth).surfaceCard(colors).padding(DialogPadding).testTag(tag),
            verticalArrangement = Arrangement.spacedBy(DialogGap),
        ) {
            BasicText(stringResource(title), style = type.title, color = { colors.fg })
            BasicText(stringResource(line), style = type.story, color = { colors.fgDim })
            content(start)
        }
    }
}

/** Velvet's folder, as `adb` and a file manager write it: in DM Mono, a file's name. */
@Composable
internal fun FolderPath(path: String, modifier: Modifier = Modifier) {
    val ink = VelvetTheme.colors.fg
    BasicText(path, modifier.testTag("backup:folder-path"), style = VelvetTheme.type.fileName, color = { ink })
}

/**
 * What is still needed, in the dim ink; or, when it [warns], what went wrong, in the ink beside a warning in the
 * warning's ink.
 */
@Composable
private fun Hint(text: String, warns: Boolean) {
    val colors = VelvetTheme.colors
    Row(
        Modifier.testTag("backup:hint"),
        horizontalArrangement = Arrangement.spacedBy(HintGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (warns) VelvetIcon(VelvetGlyph.Warning, null, Modifier.size(HintGlyph), tint = colors.warningText)
        BasicText(text, style = VelvetTheme.type.sub, color = { if (warns) colors.fg else colors.fgDim })
    }
}

/** The dialog's buttons, in a row under what it asks. */
@Composable
private fun ButtonRow(content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.padding(top = HintGap),
        horizontalArrangement = Arrangement.spacedBy(DialogGap),
        content = content,
    )
}

/**
 * The dialog's action: Hanji's ink button, its spinner in place of the glyph while [busy]. [focus] is how Down from the
 * last field reaches it.
 */
@Composable
private fun ActionButton(
    @StringRes label: Int,
    icon: VelvetGlyph,
    busy: Boolean,
    onClick: () -> Unit,
    tag: String,
    focus: FocusRequester,
) {
    TvPillButton(
        stringResource(label),
        onClick,
        Modifier.focusRequester(focus).testTag(tag),
        kind = ButtonKind.Primary,
        icon = icon,
        busy = busy,
    )
}

/** Shows or hides the passphrase: the eye while it is hidden, the eye struck through while it is [revealed]. */
@Composable
private fun RevealButton(revealed: Boolean, onReveal: () -> Unit) {
    TvPillButton(
        stringResource(R.string.backup_show_passphrase),
        onReveal,
        Modifier.testTag("backup:reveal"),
        icon = if (revealed) VelvetGlyph.EyeOff else VelvetGlyph.Eye,
    )
}
