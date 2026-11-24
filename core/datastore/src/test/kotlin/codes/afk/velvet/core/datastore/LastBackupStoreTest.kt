package codes.afk.velvet.core.datastore

import codes.afk.velvet.core.model.LastBackup
import java.io.File
import java.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LastBackupStoreTest {
    @get:Rule val folder = TemporaryFolder()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var resets = 0

    @After fun tearDown() = scope.cancel()

    private val file: File
        get() = File(folder.root, LAST_BACKUP_FILE)

    @Test
    fun `no backup was made until one is set, and the last one survives a restart`() = runTest {
        val backup = LastBackup(Instant.parse("2026-11-24T16:40:00Z"), "velvet-backup-2026-11-24.velvet", addons = 2)
        val firstRun = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val store = lastBackupStore({ file }, firstRun) { resets++ }
        assertNull(store.last.first())

        store.set(backup)
        firstRun.coroutineContext.job.cancelAndJoin()

        assertEquals(backup, lastBackupStore({ file }, scope) { resets++ }.last.first())
        assertEquals(0, resets)
    }

    @Test
    fun `a file that does not read is told and starts with no backup`() = runTest {
        file.writeText("not json")

        assertNull(lastBackupStore({ file }, scope) { resets++ }.last.first())
        assertEquals(1, resets)
    }
}
