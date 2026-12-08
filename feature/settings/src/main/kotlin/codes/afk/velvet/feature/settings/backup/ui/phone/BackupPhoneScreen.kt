package codes.afk.velvet.feature.settings.backup.ui.phone

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.Spinner
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.motion.pagePart
import codes.afk.velvet.core.designsystem.phone.GroupHead
import codes.afk.velvet.core.designsystem.phone.GroupPlace
import codes.afk.velvet.core.designsystem.phone.GroupRow
import codes.afk.velvet.core.designsystem.phone.GroupValue
import codes.afk.velvet.core.designsystem.phone.PageTopBar
import codes.afk.velvet.core.designsystem.phone.TitleUnderTopBar
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.theme.cssLineBox
import codes.afk.velvet.feature.settings.R
import codes.afk.velvet.feature.settings.backup.BackupActions
import codes.afk.velvet.feature.settings.backup.BackupTask
import codes.afk.velvet.feature.settings.backup.BackupUiState
import codes.afk.velvet.feature.settings.backup.LastBackupLine
import codes.afk.velvet.feature.settings.backup.createDetail
import codes.afk.velvet.feature.settings.backup.sentence
import codes.afk.velvet.feature.settings.ui.ProblemNote
import kotlinx.coroutines.delay

// What a backup is, and the notes: 16 dp under what is above; a note's 16 dp glyph 8 dp from its words, 1 dp lower
// than they start.
private val BlockTop = 16.dp
private val NoteGap = 8.dp
private val NoteGlyph = 16.dp
private val NoteGlyphDrop = 1.dp
private val SpinnerSize = 16.dp
private val EndSpace = 24.dp
private const val PROBLEM_MILLIS = 4_000L

/**
 * The Backup page on the phone: Back over the page; the large title and what a backup is; Create a backup and Restore
 * from a backup as Hanji's settings rows; the last backup made here (when, the file's name, how many add-ons: never a
 * link); and that a lost passphrase is lost. Creating raises the "Lock your backup" sheet, then the system's picker for
 * where it goes; restoring asks the picker for the file, then the sheet for its passphrase. Once restored, the app goes
 * home. Opened from Setup to restore ([restoreAtOnce]), it asks the picker for the file as it comes up. On a device
 * with no picker it says where Velvet's folder is, saves into it and lists it to restore.
 */
@Composable
internal fun BackupPhoneScreen(
    state: BackupUiState,
    actions: BackupActions,
    modifier: Modifier = Modifier,
    restoreAtOnce: Boolean = false,
) {
    VelvetTheme(FormFactor.Phone) {
        val colors = VelvetTheme.colors
        val scroll = rememberScrollState()
        // The sheets read the state as it is when they draw: they were raised with an earlier one.
        val current = rememberUpdatedState(state)
        val sheets = rememberBackupSheets({ current.value }, actions)
        RestoredGoesHome(state.restored, actions)
        // Once the page knows where backups are: the picker, or the list of Velvet's folder.
        if (restoreAtOnce && state.place != null) ChooseBackupOnce(sheets)
        Box(modifier.fillMaxSize().drawBehind { drawRect(colors.bg) }.testTag("screen:backup")) {
            BackupPage(state, sheets, scroll)
            PageTopBar(
                stringResource(R.string.settings_back),
                actions::onBack,
                Modifier.testTag("backup:top"),
                scrolled = { scroll.value > 0 },
            )
            Problem(state, actions, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
        }
    }
}

@Composable
private fun BackupPage(state: BackupUiState, sheets: BackupSheets, scroll: ScrollState) {
    val colors = VelvetTheme.colors
    val type = VelvetTheme.type
    Column(Modifier.fillMaxSize().verticalScroll(scroll).testTag("backup:list")) {
        BasicText(
            stringResource(R.string.backup_title),
            Modifier.windowInsetsPadding(WindowInsets.statusBars)
                .padding(start = VelvetSpacing.gutter, top = TitleUnderTopBar)
                .pagePart(0, wordsOnly = true)
                .cssLineBox(type.display),
            style = type.display,
            color = { colors.fg },
        )
        BasicText(
            stringResource(R.string.backup_about),
            Modifier.padding(start = VelvetSpacing.gutter, end = VelvetSpacing.gutter, top = BlockTop)
                .pagePart(1, wordsOnly = true),
            style = type.story,
            color = { colors.fgDim },
        )
        BackupActionsGroup(state, sheets, Modifier.pagePart(2))
        // With no picker, where the backups are (the folder on a line of its own), with the actions that use it.
        state.folder?.let {
            Note("${stringResource(R.string.backup_folder_note)}\n$it", VelvetGlyph.Archive, Modifier.pagePart(2))
        }
        state.last?.let { LastBackupGroup(it, Modifier.pagePart(PART_LAST)) }
        Note(stringResource(R.string.backup_note), VelvetGlyph.Info, Modifier.pagePart(PART_NOTE))
        Spacer(Modifier.navigationBarsPadding().height(EndSpace))
    }
}

private const val PART_LAST = 3
private const val PART_NOTE = 4

/**
 * Create a backup and Restore from a backup; until the page knows where backups are, and while one is under way,
 * neither takes a press.
 */
@Composable
private fun BackupActionsGroup(state: BackupUiState, sheets: BackupSheets, modifier: Modifier = Modifier) {
    val task = state.task
    val idle = task == BackupTask.Idle && state.place != null
    val dim = VelvetTheme.colors.fgDim
    Column(modifier.padding(horizontal = VelvetSpacing.gutter)) {
        GroupHead(null)
        GroupRow(
            stringResource(if (task == BackupTask.Saving) R.string.backup_saving else R.string.backup_create),
            GroupPlace.First,
            Modifier.testTag("backup:create"),
            detail = stringResource(state.createDetail),
            onClick = sheets.showLock.takeIf { idle },
        ) {
            if (task == BackupTask.Saving) Spinner(size = SpinnerSize, color = dim) else GroupValue(null)
        }
        GroupRow(
            stringResource(R.string.backup_restore),
            GroupPlace.Last,
            Modifier.testTag("backup:restore"),
            detail = stringResource(R.string.backup_restore_detail),
            onClick = sheets.chooseBackup.takeIf { idle },
        ) {
            GroupValue(null)
        }
    }
}

/** The last backup made here: when, then the file's name and how many add-ons it holds. */
@Composable
private fun LastBackupGroup(last: LastBackupLine, modifier: Modifier = Modifier) {
    val addons = pluralStringResource(R.plurals.backup_addons, last.addons, last.addons)
    val detail =
        if (last.name.isEmpty()) {
            stringResource(R.string.backup_last_detail_unnamed, addons)
        } else {
            stringResource(R.string.backup_last_detail, last.name, addons)
        }
    val label = stringResource(R.string.backup_last)
    Column(modifier.padding(horizontal = VelvetSpacing.gutter)) {
        GroupHead(remember(label) { label.uppercase() })
        GroupRow(last.at, GroupPlace.Alone, Modifier.testTag("backup:last"), detail = detail)
    }
}

/** A note beside its glyph: what nobody can do for a lost passphrase, or where the backups are kept. */
@Composable
private fun Note(text: String, icon: VelvetGlyph, modifier: Modifier = Modifier) {
    val ink = VelvetTheme.colors.fgDim
    Row(
        modifier.padding(start = VelvetSpacing.gutter, end = VelvetSpacing.gutter, top = BlockTop),
        horizontalArrangement = Arrangement.spacedBy(NoteGap),
    ) {
        VelvetIcon(icon, null, Modifier.padding(top = NoteGlyphDrop).size(NoteGlyph), tint = ink)
        BasicText(text, style = VelvetTheme.type.sub, color = { ink })
    }
}

/**
 * Opened to restore: the picker (or, with none, Velvet's folder) asks for the file as the page comes up, once (not
 * again after a rotation).
 */
@Composable
private fun ChooseBackupOnce(sheets: BackupSheets) {
    var asked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!asked) {
            asked = true
            sheets.chooseBackup()
        }
    }
}

/** A restore is done: the sheet goes and the app goes home, once. */
@Composable
private fun RestoredGoesHome(restored: Boolean, actions: BackupActions) {
    val current = rememberUpdatedState(actions)
    LaunchedEffect(restored) { if (restored) current.value.onRestored() }
}

/**
 * A line at the bottom when saving did not work; it goes by itself after a few seconds. A restore's are on its sheet.
 */
@Composable
private fun Problem(state: BackupUiState, actions: BackupActions, modifier: Modifier = Modifier) {
    val problem = state.problem?.takeUnless { it.duringRestore } ?: return
    LaunchedEffect(problem) {
        delay(PROBLEM_MILLIS)
        actions.onProblemShown()
    }
    ProblemNote(stringResource(problem.sentence), modifier.padding(VelvetSpacing.s4).testTag("backup:problem"))
}
