package codes.afk.velvet.feature.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import codes.afk.velvet.core.testing.FAKE_BACKUP_FOLDER
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.feature.settings.backup.BackupProblem
import codes.afk.velvet.feature.settings.backup.BackupTask
import codes.afk.velvet.feature.settings.backup.BackupUiState
import codes.afk.velvet.feature.settings.backup.ui.tv.BackupTvScreen
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The Backup page on TV (960 x 540 dp) with the remote: on a TV with a document picker, and on one with none, where it
 * keeps backups in Velvet's folder. A dialog has a window of its own: its keys are sent to it ([pressInDialog]), and
 * its controls are mostly pressed through their semantics.
 */
@OptIn(ExperimentalTestApi::class)
class BackupTvTest : TvScreenshotTest() {
    private val actions = RecordingBackupActions()
    private var state: BackupUiState by mutableStateOf(BackupSamples.made)

    private fun show(shown: BackupUiState, restoreAtOnce: Boolean = false) {
        state = shown
        compose.setContent { BackupTvScreen(state, actions, restoreAtOnce = restoreAtOnce) }
        compose.waitForIdle()
    }

    private fun press(key: Key) {
        compose.onRoot().performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }

    /** A key to the dialog's own window, where its focus is. */
    private fun pressInDialog(key: Key) {
        compose.onNode(isDialog()).performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }

    private fun update(shown: BackupUiState) {
        compose.runOnIdle { state = shown }
        compose.waitForIdle()
    }

    private fun click(tag: String) {
        compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    /** OK on the field [tag] starts typing in it, as the remote does; then [text] is typed. */
    private fun type(tag: String, text: String) {
        click(tag)
        compose.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag(tag))).performTextInput(text)
        compose.waitForIdle()
    }

    private fun captureDialog(name: String) {
        // A password field shows the last character typed for a moment; screenshots wait it out.
        compose.mainClock.advanceTimeBy(2_000)
        compose.waitForIdle()
        capture(name, compose.onNode(isDialog()))
    }

    @Test
    fun withAPicker() {
        show(BackupSamples.made)
        capture("tv-backup")
    }

    @Test
    fun withNoPickerThePageSaysWhereTheFolderIs() {
        show(BackupSamples.inFolderMade)
        compose.onNodeWithTag("backup:folder").assertIsDisplayed()
        compose.onNodeWithText(FAKE_BACKUP_FOLDER).assertIsDisplayed()
        capture("tv-backup-folder")
    }

    @Test
    fun aProblemSavingIsSaidAtTheFoot() {
        show(BackupSamples.inFolder.copy(problem = BackupProblem.CouldNotSaveInFolder))
        compose.onNodeWithText("Velvet couldn't save the backup in its folder.").assertIsDisplayed()
        capture("tv-backup-problem")
    }

    @Test
    fun focusStartsOnCreateAndDownReachesRestore() {
        show(BackupSamples.made)
        compose.onNodeWithTag("backup:create").assertIsFocused()

        press(Key.DirectionDown)

        compose.onNodeWithTag("backup:restore").assertIsFocused()
    }

    @Test
    fun withAPickerRestoreAsksThePickerThenThePassphrase() {
        show(BackupSamples.made)
        press(Key.DirectionDown)
        press(Key.DirectionCenter)

        compose.onNodeWithTag("backup:open-passphrase").assertIsFocused()
        type("backup:open-passphrase", PASSPHRASE)
        click("backup:open")

        assertEquals(listOf("source", "restore:$SOURCE:$PASSPHRASE"), actions.calls)
    }

    @Test
    fun withNoPickerRestoreListsTheFolderAndTheChosenBackupAsksForItsPassphrase() {
        show(BackupSamples.inFolder)
        press(Key.DirectionDown)
        press(Key.DirectionCenter)
        assertEquals(listOf("listFolder"), actions.calls)
        compose.onNodeWithTag("backup:look-again").assertIsFocused()

        update(BackupSamples.folderFound)
        compose.onNodeWithTag("backup:in-folder:velvet-backup-2026-12-06.velvet").assertIsFocused()
        captureDialog("tv-backup-folder-list")

        click("backup:in-folder:velvet-backup-2026-12-06.velvet")
        compose.onNodeWithTag("backup:open-passphrase").assertIsFocused()
        type("backup:open-passphrase", PASSPHRASE)
        click("backup:open")

        assertEquals(listOf("listFolder", "restore:$IN_FOLDER:$PASSPHRASE"), actions.calls)
    }

    @Test
    fun anEmptyFolderSaysWhereToCopyABackupAndLookAgainLooksAgain() {
        show(BackupSamples.inFolder)
        press(Key.DirectionDown)
        press(Key.DirectionCenter)
        update(BackupSamples.folderEmpty)

        compose
            .onNodeWithText("No backups found in Velvet's folder. Copy a .velvet backup into it, then look again.")
            .assertIsDisplayed()
        compose
            .onNode(hasText(FAKE_BACKUP_FOLDER) and hasAnyAncestor(hasTestTag("backup:folder-dialog")))
            .assertIsDisplayed()
        compose.onNodeWithTag("backup:look-again").assertIsFocused()
        captureDialog("tv-backup-folder-empty")

        click("backup:look-again")
        assertEquals(listOf("listFolder", "listFolder"), actions.calls)
    }

    @Test
    fun openedFromSetupWithNoPickerItListsTheFolderAtOnce() {
        show(BackupSamples.inFolder, restoreAtOnce = true)

        assertEquals(listOf("listFolder"), actions.calls)
        compose.onNodeWithTag("backup:folder-dialog").assertExists()
    }

    @Test
    fun withNoPickerSaveBackupSavesIntoTheFolderAndCloses() {
        show(BackupSamples.inFolder)
        press(Key.DirectionCenter)
        compose.onNodeWithTag("backup:passphrase").assertIsFocused()
        type("backup:passphrase", PASSPHRASE)
        type("backup:passphrase-again", PASSPHRASE)
        compose.onNodeWithText("At least 10 characters. Both match.").assertIsDisplayed()
        captureDialog("tv-backup-lock")

        click("backup:save")

        assertEquals(listOf("saveInFolder:$PASSPHRASE"), actions.calls)
        compose.onNodeWithTag("backup:lock-dialog").assertDoesNotExist()
    }

    @Test
    fun withAPickerSaveBackupAsksWhereThenSavesThere() {
        show(BackupSamples.made)
        press(Key.DirectionCenter)
        type("backup:passphrase", PASSPHRASE)
        type("backup:passphrase-again", PASSPHRASE)
        click("backup:save")

        assertEquals(
            listOf("target:velvet-backup-2026-11-24.velvet", "save:$TARGET:$PASSPHRASE"),
            actions.calls,
        )
    }

    @Test
    fun aShortPassphraseAsksForMoreAndSavesNothing() {
        show(BackupSamples.inFolder)
        press(Key.DirectionCenter)
        type("backup:passphrase", "short")
        click("backup:save")

        assertEquals(emptyList<String>(), actions.calls)
        compose.onNodeWithText("At least 10 characters.").assertIsDisplayed()
    }

    @Test
    fun theEyeShowsThePassphrase() {
        show(BackupSamples.inFolder)
        press(Key.DirectionCenter)
        type("backup:passphrase", PASSPHRASE)
        click("backup:reveal")
        captureDialog("tv-backup-lock-shown")
    }

    /** Down from the last passphrase is the dialog's action, not the eye beside it, which stands nearer its middle. */
    @Test
    fun downFromTheSecondPassphraseReachesSaveBackup() {
        show(BackupSamples.inFolder)
        press(Key.DirectionCenter)
        compose.onNodeWithTag("backup:passphrase").assertIsFocused()

        pressInDialog(Key.DirectionDown)
        compose.onNodeWithTag("backup:passphrase-again").assertIsFocused()
        pressInDialog(Key.DirectionDown)

        compose.onNodeWithTag("backup:save").assertIsFocused()
    }

    @Test
    fun downWhileTypingTheSecondPassphraseReachesSaveBackupInOnePress() {
        show(BackupSamples.inFolder)
        press(Key.DirectionCenter)
        pressInDialog(Key.DirectionDown)
        pressInDialog(Key.DirectionCenter)
        compose
            .onNode(
                hasSetTextAction() and hasAnyAncestor(hasTestTag("backup:passphrase-again")),
                useUnmergedTree = true,
            )
            .assertIsFocused()
            .performTextInput(PASSPHRASE)

        pressInDialog(Key.DirectionDown)

        compose.onNodeWithTag("backup:save").assertIsFocused()
    }

    @Test
    fun downFromThePassphraseReachesRestore() {
        show(BackupSamples.made)
        press(Key.DirectionDown)
        press(Key.DirectionCenter)
        compose.onNodeWithTag("backup:open-passphrase").assertIsFocused()

        pressInDialog(Key.DirectionDown)

        compose.onNodeWithTag("backup:open").assertIsFocused()
    }

    @Test
    fun aWrongPassphraseIsSaidOnTheDialogWhichStays() {
        show(BackupSamples.made)
        press(Key.DirectionDown)
        press(Key.DirectionCenter)
        type("backup:open-passphrase", "not the passphrase")
        update(BackupSamples.made.copy(problem = BackupProblem.WrongPassphrase))

        compose.onNodeWithText("That passphrase doesn't open this backup.").assertIsDisplayed()
        captureDialog("tv-backup-restore-wrong")
    }

    @Test
    fun whileItRestoresTheDialogWaitsOnRestore() {
        show(BackupSamples.made)
        press(Key.DirectionDown)
        press(Key.DirectionCenter)
        update(BackupSamples.made.copy(task = BackupTask.Restoring))
        captureDialog("tv-backup-restoring")
    }

    @Test
    fun nothingStartsUntilThePlaceIsKnownOrWhileABackupIsUnderWay() {
        show(BackupSamples.placeUnknown)
        press(Key.DirectionCenter)
        update(BackupSamples.saving)
        press(Key.DirectionCenter)

        assertEquals(emptyList<String>(), actions.calls)
        compose.onNodeWithTag("backup:lock-dialog").assertDoesNotExist()
    }

    @Test
    fun onceRestoredThePageGoesHome() {
        show(BackupSamples.made.copy(restored = true))

        assertEquals(listOf("restored"), actions.calls)
    }
}
