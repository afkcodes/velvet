package codes.afk.velvet.feature.settings.backup.ui.phone

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.Spinner
import codes.afk.velvet.core.designsystem.frost.StatusBarStrip
import codes.afk.velvet.core.designsystem.frost.StripUnderTopBar
import codes.afk.velvet.core.designsystem.frost.backdropSource
import codes.afk.velvet.core.designsystem.frost.rememberBackdrop
import codes.afk.velvet.core.designsystem.frost.rememberStripShown
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.motion.pagePart
import codes.afk.velvet.core.designsystem.phone.GroupCard
import codes.afk.velvet.core.designsystem.phone.GroupHead
import codes.afk.velvet.core.designsystem.phone.GroupRow
import codes.afk.velvet.core.designsystem.phone.GroupValue
import codes.afk.velvet.core.designsystem.phone.PageGlow
import codes.afk.velvet.core.designsystem.phone.PageTopBar
import codes.afk.velvet.core.designsystem.phone.followPage
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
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
import kotlinx.coroutines.delay

// `.ptl.below`: the title 58 dp under the status bar (the mock's 92 under its 34 dp bar), 16 dp in. `.about2` and
// `.note2`: 16 dp under what is above, 20 dp in; the note's 16 dp glyph 8 dp from its words, 1 dp lower than they
// start.
private val HeadingTop = 58.dp
private val HeadingSide = 16.dp
private val TextSide = 20.dp
private val BlockTop = 16.dp
private val NoteGap = 8.dp
private val NoteGlyph = 16.dp
private val NoteGlyphDrop = 1.dp

// `.group`: 22 dp above each group, 16 dp in.
private val GroupTop = 22.dp
private val GroupSide = 16.dp
private val SpinnerSize = 16.dp
private val EndSpace = 24.dp
private const val PROBLEM_MILLIS = 4_000L

/**
 * The Backup page on the phone, the mock's `m-backup.html`: Back over the page; the title and what a backup is; Create
 * a backup and Restore from a backup; the last backup made here (when, the file's name, how many add-ons: never a
 * link); and that a lost passphrase is lost. Creating raises the "Lock your backup" sheet (`m-backupsheet.html`), then
 * the system's picker for where it goes; restoring asks the picker for the file, then the sheet for its passphrase.
 * Once restored, the app goes home. Opened from Setup to restore ([restoreAtOnce]), it asks the picker for the file as
 * it comes up. On a device with no picker it says where Velvet's folder is, saves into it and lists it to restore.
 */
@Composable
internal fun BackupPhoneScreen(
    state: BackupUiState,
    actions: BackupActions,
    modifier: Modifier = Modifier,
    restoreAtOnce: Boolean = false,
) {
    VelvetTheme(FormFactor.Phone, VelvetTheme.focusStyle) {
        val scroll = rememberScrollState()
        val page = rememberBackdrop()
        // The sheets read the state as it is when they draw: they were raised with an earlier one.
        val current = rememberUpdatedState(state)
        val sheets = rememberBackupSheets({ current.value }, actions)
        RestoredGoesHome(state.restored, actions)
        // Once the page knows where backups are: the picker, or the list of Velvet's folder.
        if (restoreAtOnce && state.place != null) ChooseBackupOnce(sheets)
        Box(modifier.fillMaxSize().background(VelvetColors.page).testTag("screen:backup")) {
            Box(Modifier.fillMaxSize().backdropSource(page)) {
                PageGlow(Modifier.followPage { scroll.value })
                BackupPage(state, sheets, scroll)
            }
            StatusBarStrip(page, shown = rememberStripShown { scroll.value }, below = StripUnderTopBar)
            PageTopBar(stringResource(R.string.settings_back), actions::onBack, page, Modifier.testTag("backup:top"))
            Problem(state, actions, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
        }
    }
}

@Composable
private fun BackupPage(state: BackupUiState, sheets: BackupSheets, scroll: ScrollState) {
    val typography = VelvetTheme.typography
    Column(Modifier.fillMaxSize().verticalScroll(scroll).testTag("backup:list")) {
        BasicText(
            stringResource(R.string.backup_title),
            Modifier.windowInsetsPadding(WindowInsets.statusBars)
                .padding(start = HeadingSide, top = HeadingTop)
                .pagePart(0, wordsOnly = true)
                .cssLineBox(typography.pageHeading),
            style = typography.pageHeading,
        )
        BasicText(
            stringResource(R.string.backup_about),
            Modifier.padding(start = TextSide, end = TextSide, top = BlockTop).pagePart(1, wordsOnly = true),
            style = typography.paragraph,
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
    Column(modifier.padding(start = GroupSide, end = GroupSide)) {
        GroupHead(null, GroupTop)
        GroupCard {
            GroupRow(
                stringResource(if (task == BackupTask.Saving) R.string.backup_saving else R.string.backup_create),
                Modifier.testTag("backup:create"),
                icon = VelvetGlyph.Download,
                detail = stringResource(state.createDetail),
                onClick = sheets.showLock.takeIf { idle },
            ) {
                if (task == BackupTask.Saving) Spinner(size = SpinnerSize, color = VelvetColors.fg3)
                else GroupValue(null)
            }
            GroupRow(
                stringResource(R.string.backup_restore),
                Modifier.testTag("backup:restore"),
                icon = VelvetGlyph.Refresh,
                detail = stringResource(R.string.backup_restore_detail),
                ruled = true,
                onClick = sheets.chooseBackup.takeIf { idle },
            ) {
                GroupValue(null)
            }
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
    Column(modifier.padding(start = GroupSide, end = GroupSide)) {
        GroupHead(stringResource(R.string.backup_last).uppercase(), GroupTop)
        GroupCard {
            GroupRow(last.at, Modifier.testTag("backup:last"), icon = VelvetGlyph.Shield, detail = detail)
        }
    }
}

/** `.note2`: a note beside its glyph; what nobody can do for a lost passphrase, or where the backups are kept. */
@Composable
private fun Note(text: String, icon: VelvetGlyph, modifier: Modifier = Modifier) {
    Row(
        modifier.padding(start = TextSide, end = TextSide, top = BlockTop),
        horizontalArrangement = Arrangement.spacedBy(NoteGap),
    ) {
        VelvetIcon(icon, null, Modifier.padding(top = NoteGlyphDrop).size(NoteGlyph), tint = VelvetColors.fg3)
        BasicText(text, style = VelvetTheme.typography.footnote)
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
    BasicText(
        stringResource(problem.sentence),
        modifier
            .padding(VelvetSpacing.lg)
            .background(VelvetColors.card, VelvetShapes.group)
            .padding(VelvetSpacing.lg)
            .testTag("backup:problem"),
        style = VelvetTheme.typography.body.copy(color = VelvetColors.fg),
    )
}
