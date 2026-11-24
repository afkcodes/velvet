package codes.afk.velvet.feature.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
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
import codes.afk.velvet.core.testing.PocoScreenshotTest
import codes.afk.velvet.feature.settings.backup.BackupActions
import codes.afk.velvet.feature.settings.backup.BackupProblem
import codes.afk.velvet.feature.settings.backup.BackupTask
import codes.afk.velvet.feature.settings.backup.BackupUiState
import codes.afk.velvet.feature.settings.backup.LastBackupLine
import codes.afk.velvet.feature.settings.backup.ui.phone.BackupPhoneScreen
import codes.afk.velvet.feature.settings.backup.ui.phone.LOCK_SHEET
import codes.afk.velvet.feature.settings.backup.ui.phone.RESTORE_SHEET
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val TARGET = "content://com.example.documents/document/new.velvet"
private const val SOURCE = "content://com.example.documents/document/old.velvet"
private const val PASSPHRASE = "correct horse battery"

/** The Backup page in every state it draws: the mock's numbers, a made-up file. */
internal object BackupSamples {
    val made =
        BackupUiState(
            last = LastBackupLine("24 Nov 2026, 22:10", "velvet-backup-2026-11-24.velvet", addons = 2),
            fileName = "velvet-backup-2026-11-24.velvet",
        )
    val none = made.copy(last = null)
    val saving = made.copy(task = BackupTask.Saving)
    val couldNotSave = made.copy(problem = BackupProblem.CouldNotSave)
}

/** Records what the page asked for; a picker answers at once with [TARGET] or [SOURCE], or not at all. */
private class RecordingBackupActions : BackupActions {
    val calls = mutableListOf<String>()
    var pickerAnswers = true

    override fun onChooseTarget(name: String, onChosen: (String) -> Unit) {
        calls += "target:$name"
        if (pickerAnswers) onChosen(TARGET)
    }

    override fun onChooseSource(onChosen: (String) -> Unit) {
        calls += "source"
        if (pickerAnswers) onChosen(SOURCE)
    }

    override fun onSave(target: String, passphrase: CharArray) {
        calls += "save:$target:${passphrase.concatToString()}"
    }

    override fun onRestore(source: String, passphrase: CharArray) {
        calls += "restore:$source:${passphrase.concatToString()}"
    }

    override fun onProblemShown() {
        calls += "problemShown"
    }

    override fun onRestored() {
        calls += "restored"
    }

    override fun onBack() {
        calls += "back"
    }
}

/** The Backup page at the POCO's size, under the app's one sheet: its states, its two sheets, and touch. */
class BackupPhoneTest : PocoScreenshotTest() {
    private val actions = RecordingBackupActions()
    private lateinit var sheet: SheetState
    private var state by mutableStateOf(BackupSamples.made)

    private fun show(shown: BackupUiState, name: String? = null, restoreAtOnce: Boolean = false) {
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
        if (name != null) captureWindow(name)
    }

    /** The text field inside the field tagged [tag]. */
    private fun field(tag: String) = hasSetTextAction() and hasAnyAncestor(hasTestTag(tag))

    private fun type(tag: String, text: String) {
        compose.onNode(field(tag)).performTextInput(text)
    }

    /** Setup's "Restore from a backup": the page opens on the file picker, then the passphrase sheet, once. */
    @Test
    fun `opened to restore it asks the picker for the file at once and raises the passphrase sheet`() {
        show(BackupSamples.none, restoreAtOnce = true)
        compose.waitForIdle()

        assertEquals(listOf("source"), actions.calls)
        assertTrue(sheet.isShowing(RESTORE_SHEET))
    }

    @Test
    fun `the Back circle is 44 dp in a 48 dp target that leaves it where it was`() {
        show(BackupSamples.made)
        val back = compose.onNodeWithContentDescription("Back").getBoundsInRoot()

        assertEquals(48f, (back.right - back.left).value, 0.1f)
        assertEquals(48f, (back.bottom - back.top).value, 0.1f)
        // `.topbar`: the circle 16 dp in and 4 dp under the status bar (28 dp on the POCO).
        assertEquals(16f, back.left.value + 2f, 0.3f)
        assertEquals(28f + 4f, back.top.value + 2f, 0.3f)
    }

    @Test
    fun `opened as usual it asks for nothing until Restore is pressed`() {
        show(BackupSamples.none)
        compose.waitForIdle()

        assertEquals(emptyList<String>(), actions.calls)
    }

    @Test fun made() = show(BackupSamples.made, "phone-backup")

    @Test fun noneMadeYet() = show(BackupSamples.none, "phone-backup-none")

    @Test fun saving() = show(BackupSamples.saving, "phone-backup-saving")

    @Test fun couldNotSave() = show(BackupSamples.couldNotSave, "phone-backup-problem")

    /** `m-backupsheet.html`: both fields typed and matching, the tick on the second. */
    @Test
    fun lockSheet() {
        show(BackupSamples.made)
        compose.onNodeWithTag("backup:create").performClick()
        type("backup:passphrase", PASSPHRASE)
        type("backup:passphrase-again", PASSPHRASE)
        compose.mainClock.advanceTimeBy(REVEAL_MILLIS)
        compose.waitForIdle()

        assertTrue(sheet.isShowing(LOCK_SHEET))
        compose.onNodeWithText("At least 10 characters. Both match.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Both match").assertIsDisplayed()
        captureWindow("phone-backup-lock")
    }

    @Test
    fun `Save backup with a short passphrase asks for more and goes nowhere`() {
        show(BackupSamples.made)
        compose.onNodeWithTag("backup:create").performClick()
        type("backup:passphrase", "short")
        compose.onNodeWithTag("backup:save").performClick()
        compose.mainClock.advanceTimeBy(REVEAL_MILLIS)
        compose.waitForIdle()

        assertEquals(emptyList<String>(), actions.calls)
        compose.onNodeWithText("At least 10 characters.").assertIsDisplayed()
        captureWindow("phone-backup-lock-short")
    }

    @Test
    fun `two passphrases that differ are told apart before anything is saved`() {
        show(BackupSamples.made)
        compose.onNodeWithTag("backup:create").performClick()
        type("backup:passphrase", PASSPHRASE)
        type("backup:passphrase-again", "correct horse batter")
        compose.onNodeWithTag("backup:save").performClick()

        assertEquals(emptyList<String>(), actions.calls)
        compose.onNodeWithText("At least 10 characters. They don't match yet.").assertIsDisplayed()
    }

    @Test
    fun `Save backup asks where it goes, saves it there with the passphrase and lowers the sheet`() {
        show(BackupSamples.made)
        compose.onNodeWithTag("backup:create").performClick()
        type("backup:passphrase", PASSPHRASE)
        type("backup:passphrase-again", PASSPHRASE)
        compose.onNodeWithTag("backup:save").performClick()
        compose.waitForIdle()

        assertEquals(
            listOf("target:velvet-backup-2026-11-24.velvet", "save:$TARGET:$PASSPHRASE"),
            actions.calls,
        )
        assertFalse(sheet.isOpen)
    }

    @Test
    fun `a picker closed with no place chosen keeps the sheet and saves nothing`() {
        actions.pickerAnswers = false
        show(BackupSamples.made)
        compose.onNodeWithTag("backup:create").performClick()
        type("backup:passphrase", PASSPHRASE)
        type("backup:passphrase-again", PASSPHRASE)
        compose.onNodeWithTag("backup:save").performClick()

        assertEquals(listOf("target:velvet-backup-2026-11-24.velvet"), actions.calls)
        assertTrue(sheet.isShowing(LOCK_SHEET))
    }

    @Test
    fun `the eye shows the passphrase as it was typed`() {
        show(BackupSamples.made)
        compose.onNodeWithTag("backup:create").performClick()
        type("backup:passphrase", PASSPHRASE)
        compose.onNodeWithContentDescription("Show the passphrase").performClick()
        compose.waitForIdle()

        compose.onNode(field("backup:passphrase") and hasText(PASSPHRASE)).assertExists()
    }

    @Test
    fun restoreSheet() {
        show(BackupSamples.made)
        compose.onNodeWithTag("backup:restore").performClick()
        compose.waitForIdle()

        assertEquals(listOf("source"), actions.calls)
        assertTrue(sheet.isShowing(RESTORE_SHEET))
        captureWindow("phone-backup-restore")
    }

    @Test
    fun `Restore opens the chosen file with the passphrase`() {
        show(BackupSamples.made)
        compose.onNodeWithTag("backup:restore").performClick()
        type("backup:open-passphrase", PASSPHRASE)
        compose.onNodeWithTag("backup:open").performClick()

        assertEquals(listOf("source", "restore:$SOURCE:$PASSPHRASE"), actions.calls)
    }

    @Test
    fun `a wrong passphrase is said on the sheet, which stays`() {
        show(BackupSamples.made)
        compose.onNodeWithTag("backup:restore").performClick()
        type("backup:open-passphrase", "not the passphrase")
        state = BackupSamples.made.copy(problem = BackupProblem.WrongPassphrase)
        compose.mainClock.advanceTimeBy(REVEAL_MILLIS)
        compose.waitForIdle()

        compose.onNodeWithText("That passphrase doesn't open this backup.").assertIsDisplayed()
        assertTrue(sheet.isShowing(RESTORE_SHEET))
        captureWindow("phone-backup-restore-wrong")
    }

    @Test
    fun `while it restores, the sheet waits on Restore`() {
        show(BackupSamples.made)
        compose.onNodeWithTag("backup:restore").performClick()
        state = BackupSamples.made.copy(task = BackupTask.Restoring)
        compose.waitForIdle()

        captureWindow("phone-backup-restoring")
    }

    @Test
    fun `each reason a restore fails has its sentence`() {
        val sentences =
            mapOf(
                BackupProblem.NotABackup to "That file isn't a Velvet backup.",
                BackupProblem.Damaged to "This backup is damaged; try another copy of it.",
                BackupProblem.Newer to "A newer Velvet made this backup; update Velvet to restore it.",
                BackupProblem.CouldNotRestore to "Velvet couldn't restore this backup; nothing on this device changed.",
            )
        show(BackupSamples.made)
        compose.onNodeWithTag("backup:restore").performClick()
        sentences.forEach { (problem, sentence) ->
            state = BackupSamples.made.copy(problem = problem)
            compose.waitForIdle()
            compose.onNodeWithText(sentence).assertIsDisplayed()
        }
    }

    @Test
    fun `once restored, the page goes home`() {
        show(BackupSamples.made.copy(restored = true))

        assertEquals(listOf("restored"), actions.calls)
    }

    @Test
    fun `nothing starts while a backup is under way`() {
        show(BackupSamples.saving)
        compose.onNodeWithTag("backup:create").performClick()
        compose.onNodeWithTag("backup:restore").performClick()

        assertEquals(emptyList<String>(), actions.calls)
        assertFalse(sheet.isOpen)
    }

    @Test
    fun `a problem saving is told once and then cleared`() {
        show(BackupSamples.couldNotSave)
        compose.onNodeWithText("Velvet couldn't save the backup there. Try another place.").assertIsDisplayed()
        compose.mainClock.advanceTimeBy(4_500)
        compose.waitForIdle()

        assertEquals(listOf("problemShown"), actions.calls)
    }

    @Test
    fun `Back leaves the page`() {
        show(BackupSamples.made)

        compose.onNodeWithContentDescription("Back").performClick()

        assertEquals(listOf("back"), actions.calls)
    }

    private companion object {
        /** A password field shows the last character typed for a moment; screenshots wait it out. */
        const val REVEAL_MILLIS = 2_000L
    }
}
