package codes.afk.velvet.feature.settings.backup.ui.phone

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.SheetAction
import codes.afk.velvet.core.designsystem.component.SheetActionGroup
import codes.afk.velvet.core.designsystem.component.scrollFade
import codes.afk.velvet.core.designsystem.component.sheetFoot
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.settings.R
import codes.afk.velvet.feature.settings.backup.BackupUiState
import codes.afk.velvet.feature.settings.backup.FolderBackupLine
import codes.afk.velvet.feature.settings.backup.FolderListing
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

// The sheet's words 20 dp in, as its title's; 12 dp under the title.
private val Side = 20.dp
private val LineTop = 12.dp
private val PathTop = 6.dp
private val ListTop = 8.dp

/**
 * Restoring on a device with no picker: what Velvet's folder holds, each backup a row (its name, when it was written)
 * that asks for its passphrase in this sheet's place ([onChoose]). An empty folder says where a backup is to be copied,
 * and Look again reads it again ([onLookAgain]).
 */
@Composable
internal fun FolderBody(state: () -> BackupUiState, onLookAgain: () -> Unit, onChoose: (String) -> Unit) {
    val now = state()
    val folder = now.folder.orEmpty()
    when (val listing = now.listing) {
        null,
        FolderListing.Looking -> FolderLine(stringResource(R.string.backup_folder_looking), withFoot = true)
        FolderListing.Unreadable -> Retry(stringResource(R.string.backup_folder_unreadable), folder, onLookAgain)
        is FolderListing.Found ->
            if (listing.backups.isEmpty()) {
                Retry(stringResource(R.string.backup_folder_empty), folder, onLookAgain)
            } else {
                FolderRows(listing.backups, onChoose)
            }
    }
}

/** The backups as the sheet's rows; more than it holds scroll. */
@Composable
private fun FolderRows(backups: ImmutableList<FolderBackupLine>, onChoose: (String) -> Unit) {
    val scroll = rememberScrollState()
    Column(Modifier.fillMaxWidth().scrollFade(scroll).verticalScroll(scroll).testTag("backup:folder-list")) {
        Spacer(Modifier.height(ListTop))
        SheetActionGroup(
            backups
                .map { SheetAction(VelvetGlyph.Archive, it.name, { onChoose(it.document) }, detail = it.at) }
                .toImmutableList()
        )
        Spacer(Modifier.height(sheetFoot()))
    }
}

/**
 * What the folder could not give; the folder, on a line of its own so it reads (and is typed) whole; and Look again.
 */
@Composable
private fun Retry(text: String, folder: String, onLookAgain: () -> Unit) {
    val colors = VelvetTheme.colors
    Column(Modifier.fillMaxWidth()) {
        FolderLine(text, withFoot = false)
        BasicText(
            folder,
            Modifier.padding(start = Side, end = Side, top = PathTop).testTag("backup:folder-path"),
            style = VelvetTheme.type.sub,
            color = { colors.fgDim },
        )
        Action(R.string.backup_folder_again, VelvetGlyph.Refresh, busy = false, onLookAgain, tag = "backup:look-again")
    }
}

@Composable
private fun FolderLine(text: String, withFoot: Boolean) {
    val colors = VelvetTheme.colors
    Column(Modifier.fillMaxWidth()) {
        BasicText(
            text,
            Modifier.padding(start = Side, end = Side, top = LineTop).testTag("backup:folder-line"),
            style = VelvetTheme.type.story,
            color = { colors.fg },
        )
        if (withFoot) Spacer(Modifier.height(sheetFoot()))
    }
}
