package codes.afk.velvet.feature.settings

import app.cash.turbine.test
import codes.afk.velvet.core.common.BackupFault
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.LastBackup
import codes.afk.velvet.core.testing.FakeBackupRepository
import codes.afk.velvet.core.testing.FixedClock
import codes.afk.velvet.core.testing.MainDispatcherRule
import codes.afk.velvet.feature.settings.backup.BackupProblem
import codes.afk.velvet.feature.settings.backup.BackupTask
import codes.afk.velvet.feature.settings.backup.BackupViewModel
import codes.afk.velvet.feature.settings.backup.LastBackupLine
import codes.afk.velvet.feature.settings.backup.PassphraseCheck
import codes.afk.velvet.feature.settings.backup.backupFileName
import codes.afk.velvet.feature.settings.backup.checkPassphrase
import codes.afk.velvet.feature.settings.backup.lastBackupLine
import codes.afk.velvet.feature.settings.backup.restoreProblem
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

private const val DOCUMENT = "content://com.example.documents/document/velvet-backup.velvet"
private const val PASSPHRASE = "correct horse battery staple"

@OptIn(ExperimentalCoroutinesApi::class) // UnconfinedTestDispatcher: every emission is seen, none is conflated away
class BackupViewModelTest {
    @get:Rule val main = MainDispatcherRule(UnconfinedTestDispatcher())

    private val made = LastBackup(Instant.parse("2026-11-24T16:40:00Z"), "velvet-backup-2026-11-24.velvet", 2)
    private val backups = FakeBackupRepository()
    private val viewModel by lazy { BackupViewModel(backups, FixedClock()) }
    private val zone = TimeZone.getDefault()

    @Before
    fun inUtc() {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    @After
    fun restoreZone() {
        TimeZone.setDefault(zone)
    }

    @Test
    fun `the page says the last backup made here and what a new one would be called`() = runTest {
        backups.saveOutcome = Outcome.Success(made)
        val withLast = BackupViewModel(FakeBackupRepository(made), FixedClock())

        withLast.state.test {
            val state = expectMostRecentItem()
            assertEquals(LastBackupLine("24 Nov 2026, 16:40", "velvet-backup-2026-11-24.velvet", 2), state.last)
            assertEquals("velvet-backup-2026-11-22.velvet", state.fileName)
        }
    }

    @Test
    fun `saving is under way until the file is written, then it is the last backup`() = runTest {
        backups.saveOutcome = Outcome.Success(made)
        backups.pause = CompletableDeferred()
        viewModel.state.test {
            assertNull(expectMostRecentItem().last)

            viewModel.onSave(DOCUMENT, PASSPHRASE.toCharArray())
            assertEquals(BackupTask.Saving, awaitItem().task)
            backups.pause?.complete(Unit)

            val saved = expectMostRecentItem()
            assertEquals(BackupTask.Idle, saved.task)
            assertEquals("24 Nov 2026, 16:40", saved.last?.at)
            assertNull(saved.problem)
        }
        assertEquals(listOf(DOCUMENT to PASSPHRASE), backups.saves)
    }

    @Test
    fun `a backup that could not be written says so on the page, until it has been told`() = runTest {
        backups.saveOutcome = Outcome.Failure(DomainError.Storage)
        viewModel.state.test {
            viewModel.onSave(DOCUMENT, PASSPHRASE.toCharArray())
            assertEquals(BackupProblem.CouldNotSave, expectMostRecentItem().problem)

            viewModel.onProblemShown()
            assertNull(expectMostRecentItem().problem)
        }
    }

    @Test
    fun `a restore goes home once it is done`() = runTest {
        viewModel.state.test {
            viewModel.onRestore(DOCUMENT, PASSPHRASE.toCharArray())
            assertTrue(expectMostRecentItem().restored)

            viewModel.onRestoredShown()
            assertFalse(expectMostRecentItem().restored)
        }
        assertEquals(listOf(DOCUMENT to PASSPHRASE), backups.restores)
    }

    @Test
    fun `a restore that fails says why on its sheet and stays here`() = runTest {
        backups.restoreOutcome = Outcome.Failure(DomainError.Backup(BackupFault.WrongPassphrase))
        backups.pause = CompletableDeferred()
        viewModel.state.test {
            viewModel.onRestore(DOCUMENT, "wrong passphrase".toCharArray())
            assertEquals(BackupTask.Restoring, expectMostRecentItem().task)
            backups.pause?.complete(Unit)

            val failed = expectMostRecentItem()
            assertEquals(BackupProblem.WrongPassphrase, failed.problem)
            assertEquals(true, failed.problem?.duringRestore)
            assertFalse(failed.restored)
            assertEquals(BackupTask.Idle, failed.task)
        }
    }

    @Test
    fun `nothing else starts while a backup is under way, and its passphrase is wiped`() = runTest {
        backups.pause = CompletableDeferred()
        viewModel.onSave(DOCUMENT, PASSPHRASE.toCharArray())
        val second = PASSPHRASE.toCharArray()

        viewModel.onRestore(DOCUMENT, second)

        assertTrue(second.all { it == Char.MIN_VALUE })
        assertEquals(emptyList<Pair<String, String>>(), backups.restores)
        backups.pause?.complete(Unit)
    }

    @Test
    fun `a device with no document picker says so`() = runTest {
        viewModel.state.test {
            viewModel.onNoPicker()
            assertEquals(BackupProblem.NoPicker, expectMostRecentItem().problem)
        }
    }
}

class BackupWordsTest {
    @Test
    fun `a passphrase needs ten characters, then the same again`() {
        assertEquals(PassphraseCheck.TooShort, checkPassphrase("123456789", ""))
        assertEquals(PassphraseCheck.TooShort, checkPassphrase("🎬".repeat(9), ""))
        assertEquals(PassphraseCheck.TypeAgain, checkPassphrase("🎬".repeat(10), ""))
        assertEquals(PassphraseCheck.Mismatch, checkPassphrase("correct horse", "correct hors"))
        assertEquals(PassphraseCheck.Ready, checkPassphrase("correct horse", "correct horse"))
    }

    @Test
    fun `the last backup is said in the device's zone, a new one named for its day there`() {
        val at = Instant.parse("2026-11-24T20:10:00Z")
        val kolkata = ZoneId.of("Asia/Kolkata")

        assertEquals(
            LastBackupLine("25 Nov 2026, 01:40", "b.velvet", 1),
            lastBackupLine(LastBackup(at, "b.velvet", 1), kolkata, Locale.UK),
        )
        assertEquals("velvet-backup-2026-11-25.velvet", backupFileName(at, kolkata))
        assertEquals("velvet-backup-2026-11-24.velvet", backupFileName(at, ZoneOffset.UTC))
    }

    @Test
    fun `each reason a restore fails has its own sentence`() {
        assertEquals(BackupProblem.NotABackup, DomainError.Backup(BackupFault.NotABackup).restoreProblem())
        assertEquals(BackupProblem.Damaged, DomainError.Backup(BackupFault.Damaged).restoreProblem())
        assertEquals(BackupProblem.WrongPassphrase, DomainError.Backup(BackupFault.WrongPassphrase).restoreProblem())
        assertEquals(BackupProblem.Newer, DomainError.Backup(BackupFault.Newer).restoreProblem())
        assertEquals(BackupProblem.CouldNotRestore, DomainError.Storage.restoreProblem())
    }
}
