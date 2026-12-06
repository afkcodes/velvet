package codes.afk.velvet.feature.settings

import app.cash.turbine.test
import codes.afk.velvet.core.common.BackupFault
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.BackupPlace
import codes.afk.velvet.core.model.FolderBackup
import codes.afk.velvet.core.model.LastBackup
import codes.afk.velvet.core.testing.FAKE_BACKUP_FOLDER
import codes.afk.velvet.core.testing.FakeBackupRepository
import codes.afk.velvet.core.testing.FixedClock
import codes.afk.velvet.core.testing.MainDispatcherRule
import codes.afk.velvet.feature.settings.backup.BackupProblem
import codes.afk.velvet.feature.settings.backup.BackupTask
import codes.afk.velvet.feature.settings.backup.BackupViewModel
import codes.afk.velvet.feature.settings.backup.FolderBackupLine
import codes.afk.velvet.feature.settings.backup.FolderListing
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
import kotlinx.collections.immutable.persistentListOf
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
// The passphrase typed is BackupSamples' PASSPHRASE.
private const val FOLDER_DOCUMENT = "file://$FAKE_BACKUP_FOLDER/velvet-backup-2026-12-06.velvet"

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

    @Test
    fun `a phone chooses its backups with the system's picker`() = runTest {
        viewModel.state.test {
            val state = expectMostRecentItem()
            assertEquals(BackupPlace.Picker, state.place)
            assertNull(state.folder)
        }
    }

    @Test
    fun `a device with no picker keeps its backups in Velvet's folder, and says where`() = runTest {
        backups.placeAnswer = BackupPlace.Folder(FAKE_BACKUP_FOLDER)
        viewModel.state.test { assertEquals(FAKE_BACKUP_FOLDER, expectMostRecentItem().folder) }
    }

    @Test
    fun `restoring from the folder lists its backups by name and when each was written`() = runTest {
        backups.placeAnswer = BackupPlace.Folder(FAKE_BACKUP_FOLDER)
        backups.folderAnswer =
            Outcome.Success(
                listOf(
                    FolderBackup(
                        FOLDER_DOCUMENT,
                        "velvet-backup-2026-12-06.velvet",
                        Instant.parse("2026-12-06T14:10:00Z"),
                    ),
                    FolderBackup("$FOLDER_DOCUMENT.old", "phone.velvet", Instant.parse("2026-11-24T22:10:00Z")),
                )
            )
        backups.folderPause = CompletableDeferred()
        viewModel.state.test {
            assertNull(expectMostRecentItem().listing)

            viewModel.onListFolder()
            assertEquals(FolderListing.Looking, expectMostRecentItem().listing)
            backups.folderPause?.complete(Unit)

            assertEquals(
                FolderListing.Found(
                    persistentListOf(
                        FolderBackupLine(FOLDER_DOCUMENT, "velvet-backup-2026-12-06.velvet", "6 Dec 2026, 14:10"),
                        FolderBackupLine("$FOLDER_DOCUMENT.old", "phone.velvet", "24 Nov 2026, 22:10"),
                    )
                ),
                expectMostRecentItem().listing,
            )
        }
    }

    @Test
    fun `an empty folder is found empty, and one that cannot be read says so`() = runTest {
        viewModel.state.test {
            viewModel.onListFolder()
            assertEquals(FolderListing.Found(persistentListOf()), expectMostRecentItem().listing)

            backups.folderAnswer = Outcome.Failure(DomainError.Storage)
            viewModel.onListFolder()
            assertEquals(FolderListing.Unreadable, expectMostRecentItem().listing)
        }
    }

    @Test
    fun `a backup chosen from the folder is restored as a picked one is`() = runTest {
        viewModel.onRestore(FOLDER_DOCUMENT, PASSPHRASE.toCharArray())

        assertEquals(listOf(FOLDER_DOCUMENT to PASSPHRASE), backups.restores)
    }

    @Test
    fun `saving with no picker writes into the folder under the new backup's name`() = runTest {
        backups.placeAnswer = BackupPlace.Folder(FAKE_BACKUP_FOLDER)
        viewModel.state.test {
            viewModel.onSaveInFolder(PASSPHRASE.toCharArray())

            val saved = expectMostRecentItem()
            assertEquals(BackupTask.Idle, saved.task)
            assertNull(saved.problem)
        }
        assertEquals(listOf("velvet-backup-2026-11-22.velvet"), backups.newInFolderNames)
        assertEquals(listOf("file://$FAKE_BACKUP_FOLDER/velvet-backup-2026-11-22.velvet" to PASSPHRASE), backups.saves)
    }

    @Test
    fun `with no folder to save into nothing is saved, the passphrase is wiped and the page says so`() = runTest {
        backups.newInFolderAnswer = { Outcome.Failure(DomainError.Storage) }
        val passphrase = PASSPHRASE.toCharArray()
        viewModel.state.test {
            viewModel.onSaveInFolder(passphrase)

            assertEquals(BackupProblem.CouldNotSaveInFolder, expectMostRecentItem().problem)
        }
        assertTrue(passphrase.all { it == Char.MIN_VALUE })
        assertEquals(emptyList<Pair<String, String>>(), backups.saves)
    }

    @Test
    fun `a backup the folder could not take says so`() = runTest {
        backups.saveOutcome = Outcome.Failure(DomainError.Storage)
        viewModel.state.test {
            viewModel.onSaveInFolder(PASSPHRASE.toCharArray())
            assertEquals(BackupProblem.CouldNotSaveInFolder, expectMostRecentItem().problem)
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
