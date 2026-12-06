package codes.afk.velvet.feature.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import codes.afk.velvet.core.designsystem.component.LocalSheet
import codes.afk.velvet.core.designsystem.component.SheetHost
import codes.afk.velvet.core.designsystem.component.SheetState
import codes.afk.velvet.core.designsystem.component.rememberSheetState
import codes.afk.velvet.core.designsystem.frost.backdropSource
import codes.afk.velvet.core.designsystem.frost.rememberBackdrop
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.FAKE_BACKUP_FOLDER
import codes.afk.velvet.core.testing.PocoScreenshotTest
import codes.afk.velvet.feature.settings.backup.BackupUiState
import codes.afk.velvet.feature.settings.backup.ui.phone.BackupPhoneScreen
import codes.afk.velvet.feature.settings.backup.ui.phone.FOLDER_SHEET
import codes.afk.velvet.feature.settings.backup.ui.phone.LOCK_SHEET
import codes.afk.velvet.feature.settings.backup.ui.phone.RESTORE_SHEET
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Backup page on a device with no document picker, at the POCO's size: it says where Velvet's folder is, saves into
 * it and lists it to restore. (Phones have a picker; this is the phone layout of what a TV does.)
 */
class BackupFolderPhoneTest : PocoScreenshotTest() {
    private val actions = RecordingBackupActions()
    private lateinit var sheet: SheetState
    private var state by mutableStateOf(BackupSamples.inFolder)

    private fun show(shown: BackupUiState, restoreAtOnce: Boolean = false) {
        state = shown
        showOnPoco {
            VelvetTheme(FormFactor.Phone) {
                sheet = rememberSheetState()
                val pages = rememberBackdrop()
                CompositionLocalProvider(LocalSheet provides sheet) {
                    Box(Modifier.fillMaxSize()) {
                        BackupPhoneScreen(state, actions, Modifier.backdropSource(pages), restoreAtOnce)
                        SheetHost(sheet, pages)
                    }
                }
            }
        }
    }

    private fun type(tag: String, text: String) {
        compose.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag(tag))).performTextInput(text)
    }

    private fun update(shown: BackupUiState) {
        state = shown
        compose.mainClock.advanceTimeBy(REVEAL_MILLIS)
        compose.waitForIdle()
    }

    @Test
    fun `the page says where Velvet's folder is`() {
        show(BackupSamples.inFolderMade)

        compose
            .onNodeWithText(
                "This device has no file picker, so Velvet keeps its backups in its own folder:\n$FAKE_BACKUP_FOLDER"
            )
            .assertIsDisplayed()
        compose.onNodeWithText("Saved in Velvet's folder on this device").assertIsDisplayed()
        captureWindow("phone-backup-folder")
    }

    @Test
    fun `Restore lists Velvet's folder, and a backup chosen there asks for its passphrase and restores`() {
        show(BackupSamples.inFolder)
        compose.onNodeWithTag("backup:restore").performClick()
        update(BackupSamples.folderFound)

        assertEquals(listOf("listFolder"), actions.calls)
        assertTrue(sheet.isShowing(FOLDER_SHEET))
        captureWindow("phone-backup-folder-list")

        compose.onNodeWithTag("sheet:action:velvet-backup-2026-12-06.velvet").performClick()
        compose.waitForIdle()
        assertTrue(sheet.isShowing(RESTORE_SHEET))
        type("backup:open-passphrase", PASSPHRASE)
        compose.onNodeWithTag("backup:open").performClick()

        assertEquals(listOf("listFolder", "restore:$IN_FOLDER:$PASSPHRASE"), actions.calls)
    }

    @Test
    fun `an empty folder says where to copy a backup, and Look again looks again`() {
        show(BackupSamples.inFolder)
        compose.onNodeWithTag("backup:restore").performClick()
        update(BackupSamples.folderEmpty)

        compose
            .onNodeWithText("No backups found in Velvet's folder. Copy a .velvet backup into it, then look again.")
            .assertIsDisplayed()
        compose.onNodeWithText(FAKE_BACKUP_FOLDER).assertIsDisplayed()
        captureWindow("phone-backup-folder-empty")

        compose.onNodeWithTag("backup:look-again").performClick()
        assertEquals(listOf("listFolder", "listFolder"), actions.calls)
    }

    @Test
    fun `a folder that cannot be read says so`() {
        show(BackupSamples.inFolder)
        compose.onNodeWithTag("backup:restore").performClick()
        update(BackupSamples.folderUnreadable)

        compose.onNodeWithText("Velvet couldn't look in its folder. Try again.").assertIsDisplayed()
        compose.onNodeWithText(FAKE_BACKUP_FOLDER).assertIsDisplayed()
    }

    @Test
    fun `Save backup saves into Velvet's folder, with no picker asked, and lowers the sheet`() {
        show(BackupSamples.inFolder)
        compose.onNodeWithTag("backup:create").performClick()
        assertTrue(sheet.isShowing(LOCK_SHEET))
        type("backup:passphrase", PASSPHRASE)
        type("backup:passphrase-again", PASSPHRASE)
        compose.onNodeWithTag("backup:save").performClick()
        compose.waitForIdle()

        assertEquals(listOf("saveInFolder:$PASSPHRASE"), actions.calls)
        assertFalse(sheet.isOpen)
    }

    @Test
    fun `opened from Setup to restore, it lists the folder at once`() {
        show(BackupSamples.inFolder, restoreAtOnce = true)

        assertEquals(listOf("listFolder"), actions.calls)
        assertTrue(sheet.isShowing(FOLDER_SHEET))
    }

    @Test
    fun `until the page knows where backups are, it asks for nothing, even opened to restore`() {
        show(BackupSamples.placeUnknown, restoreAtOnce = true)
        compose.onNodeWithTag("backup:create").performClick()
        compose.onNodeWithTag("backup:restore").performClick()

        assertEquals(emptyList<String>(), actions.calls)
        assertFalse(sheet.isOpen)

        update(BackupSamples.made)
        assertEquals(listOf("source"), actions.calls)
    }

    private companion object {
        /** A password field shows the last character typed for a moment; screenshots wait it out. */
        const val REVEAL_MILLIS = 2_000L
    }
}
