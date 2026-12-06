package codes.afk.velvet.core.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.common.BackupFault
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.backup.BackedUpTmdb
import codes.afk.velvet.core.data.backup.BackupCipher
import codes.afk.velvet.core.data.backup.BackupData
import codes.afk.velvet.core.data.backup.BackupDocuments
import codes.afk.velvet.core.data.backup.BackupFile
import codes.afk.velvet.core.data.backup.BackupPlaces
import codes.afk.velvet.core.data.backup.BackupSecrets
import codes.afk.velvet.core.data.backup.ContentResolverDocuments
import codes.afk.velvet.core.data.backup.DeviceBackup
import codes.afk.velvet.core.data.backup.DocumentPicker
import codes.afk.velvet.core.data.backup.everyPart
import codes.afk.velvet.core.database.VelvetDatabase
import codes.afk.velvet.core.model.AddonKey
import codes.afk.velvet.core.model.AppPreferences
import codes.afk.velvet.core.model.BackupPlace
import codes.afk.velvet.core.model.InstalledAddon
import codes.afk.velvet.core.model.LastBackup
import codes.afk.velvet.core.model.PlayerChoices
import codes.afk.velvet.core.model.SubtitleStyle
import codes.afk.velvet.core.model.TmdbToken
import codes.afk.velvet.core.testing.FakeAddonHealthStore
import codes.afk.velvet.core.testing.FakeAddonRepository
import codes.afk.velvet.core.testing.FakeInstalledAddonsStore
import codes.afk.velvet.core.testing.FakeLastBackupStore
import codes.afk.velvet.core.testing.FakeLogger
import codes.afk.velvet.core.testing.FakePlayerChoicesStore
import codes.afk.velvet.core.testing.FakePreferencesStore
import codes.afk.velvet.core.testing.FakeRecentSearchesStore
import codes.afk.velvet.core.testing.FakeTmdbTokenStore
import codes.afk.velvet.core.testing.FixedClock
import codes.afk.velvet.core.testing.addonUrl
import codes.afk.velvet.core.testing.manifest
import codes.afk.velvet.core.testing.watchProgress
import java.io.IOException
import java.security.SecureRandom
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

private const val PASSPHRASE = "correct horse battery staple"
private const val DOCUMENT = "content://com.example.documents/document/velvet-backup.velvet"

/** Documents in memory, by URI. */
private class FakeDocuments : BackupDocuments {
    val files = mutableMapOf<String, ByteArray>()
    var failWith: IOException? = null

    override suspend fun write(uri: String, bytes: ByteArray): String {
        failWith?.let { throw it }
        files[uri] = bytes
        return uri.substringAfterLast('/')
    }

    override suspend fun read(uri: String, limit: Int): ByteArray? {
        failWith?.let { throw it }
        return files[uri] ?: throw IOException("no such document")
    }
}

/** A backup file reached through [documents], on a device with no document picker of its own (Robolectric's). */
private fun backupFile(documents: BackupDocuments): BackupFile {
    val context: Context = ApplicationProvider.getApplicationContext()
    val places = BackupPlaces(context, DocumentPicker(context, Dispatchers.IO), Dispatchers.IO)
    return BackupFile(documents, BackupCipher(SecureRandom(), 1_000), places, Dispatchers.Default)
}

/**
 * One device: its own stores, an in-memory database and the documents it can reach: [documents] in memory, or the
 * device's own [files].
 */
private class Device(val documents: FakeDocuments = FakeDocuments(), files: BackupDocuments = documents) {
    val addons = FakeInstalledAddonsStore()
    val preferences = FakePreferencesStore()
    val choices = FakePlayerChoicesStore()
    val searches = FakeRecentSearchesStore()
    val health = FakeAddonHealthStore()
    val database = VelvetDatabase.inMemory(ApplicationProvider.getApplicationContext())
    val lastBackups = FakeLastBackupStore()
    val addonRepository = FakeAddonRepository()
    val clock = FixedClock()
    val logger = FakeLogger()
    val tmdbToken = FakeTmdbTokenStore()
    val parts = DeviceBackup(BackupSecrets(addons, tmdbToken), preferences, choices, searches, health, database)
    val repository = DefaultBackupRepository(parts, backupFile(files), lastBackups, addonRepository, clock, logger)
}

/**
 * Two devices, real in-memory Room and the stores' fakes: a backup made on one is restored on the other, whole, or not
 * at all.
 */
@RunWith(RobolectricTestRunner::class)
class BackupRepositoryTest {
    private val phone = Device()
    private val newPhone = Device(phone.documents)

    /** What the new phone holds before a restore: one add-on, one choice, one title, one search. */
    private val already =
        BackupData(
            addons = listOf(InstalledAddon(addonUrl("other"), isAiostreams = false)),
            preferences = AppPreferences(),
            playerChoices = PlayerChoices(audioDelayMs = 40),
            recentSearches = listOf("arrival"),
            watchlist = emptyList(),
            progress = listOf(watchProgress("tt5")),
            addonHealth = emptyMap(),
            tmdb = BackedUpTmdb(TmdbToken.parse("already.madeUp.token")),
        )

    @After
    fun tearDown() {
        phone.database.close()
        newPhone.database.close()
    }

    private fun backUpEveryPart(): LastBackup = runBlocking {
        phone.parts.write(everyPart)
        (phone.repository.save(DOCUMENT, PASSPHRASE.toCharArray()) as Outcome.Success).value
    }

    private fun restore(passphrase: String = PASSPHRASE) = runBlocking {
        newPhone.repository.restore(DOCUMENT, passphrase.toCharArray())
    }

    private fun fault(outcome: Outcome<*>): BackupFault? =
        ((outcome as? Outcome.Failure)?.error as? DomainError.Backup)?.fault

    /** The database gives its rows in no particular order; everything else keeps its order. */
    private fun newPhoneHolds(data: BackupData) = runBlocking {
        val held = newPhone.parts.read()
        assertEquals(
            data.copy(watchlist = emptyList(), progress = emptyList()),
            held.copy(watchlist = emptyList(), progress = emptyList()),
        )
        assertEquals(data.watchlist.toSet(), held.watchlist.toSet())
        assertEquals(data.progress.toSet(), held.progress.toSet())
    }

    @Test
    fun `every part made on one phone arrives on another, replacing what it had`() {
        runBlocking { newPhone.parts.write(already) }
        backUpEveryPart()

        assertEquals(Outcome.Success(Unit), restore())

        newPhoneHolds(everyPart)
        // The restored add-ons are listed once their manifests are in: they are asked for at once.
        assertEquals(listOf(true), newPhone.addonRepository.refreshCalls)
    }

    /** Restores, on a phone that has a token, a backup whose TMDB part is [tmdb]; returns the token it has then. */
    private fun tokenAfterRestoring(tmdb: BackedUpTmdb?): TmdbToken? = runBlocking {
        newPhone.parts.write(already)
        val file = backupFile(phone.documents)
        file.write(DOCUMENT, everyPart.copy(tmdb = tmdb), phone.clock.instant(), PASSPHRASE.toCharArray())
        assertEquals(Outcome.Success(Unit), newPhone.repository.restore(DOCUMENT, PASSPHRASE.toCharArray()))
        newPhone.tmdbToken.token.first()
    }

    @Test
    fun `a backup made before there was a TMDB token leaves the one on the phone alone`() {
        assertEquals(already.tmdb?.token, tokenAfterRestoring(tmdb = null))
    }

    @Test
    fun `a backup with a TMDB token brings it, and one made without a token takes it away`() {
        val brought = TmdbToken.parse("brought.madeUp.token")

        assertEquals(brought, tokenAfterRestoring(BackedUpTmdb(brought)))
        assertNull(tokenAfterRestoring(BackedUpTmdb(null)))
    }

    @Test
    fun `the subtitle style made on one phone is the style on the other`() {
        backUpEveryPart()

        assertEquals(Outcome.Success(Unit), restore())

        val style = runBlocking { newPhone.preferences.preferences.first().subtitleStyle }
        assertEquals(everyPart.preferences.subtitleStyle, style)
        assertNotEquals(SubtitleStyle(), style)
    }

    @Test
    fun `the backup is remembered by when it was made, its name and its add-ons, never its place`() {
        val last = backUpEveryPart()

        assertEquals(LastBackup(phone.clock.instant(), "velvet-backup.velvet", addons = 2), last)
        assertEquals(last, runBlocking { phone.repository.last.first() })
    }

    @Test
    fun `the passphrase is wiped once used`() = runBlocking {
        val passphrase = PASSPHRASE.toCharArray()
        phone.repository.save(DOCUMENT, passphrase)
        assertTrue(passphrase.all { it == Char.MIN_VALUE })

        val again = PASSPHRASE.toCharArray()
        newPhone.repository.restore(DOCUMENT, again)
        assertTrue(again.all { it == Char.MIN_VALUE })
    }

    @Test
    fun `a wrong passphrase changes nothing and says so`() {
        runBlocking { newPhone.parts.write(already) }
        backUpEveryPart()

        assertEquals(BackupFault.WrongPassphrase, fault(restore("correct horse battery stapler")))

        newPhoneHolds(already)
        assertEquals(emptyList<Boolean>(), newPhone.addonRepository.refreshCalls)
    }

    @Test
    fun `a damaged file changes nothing and says so`() {
        runBlocking { newPhone.parts.write(already) }
        backUpEveryPart()
        val file = phone.documents.files.getValue(DOCUMENT)
        file[file.size / 2] = (file[file.size / 2].toInt() xor 1).toByte()

        assertEquals(BackupFault.Damaged, fault(restore()))

        newPhoneHolds(already)
    }

    @Test
    fun `a file that is not a backup changes nothing`() {
        runBlocking { newPhone.parts.write(already) }
        phone.documents.files[DOCUMENT] = """{"format":"velvet-backup"}""".encodeToByteArray()

        assertEquals(BackupFault.NotABackup, fault(restore()))

        newPhoneHolds(already)
    }

    @Test
    fun `a document that cannot be read is a storage failure and changes nothing`() {
        runBlocking { newPhone.parts.write(already) }
        backUpEveryPart()
        phone.documents.failWith = IOException("gone")

        assertEquals(Outcome.Failure(DomainError.Storage), restore())

        newPhoneHolds(already)
    }

    @Test
    fun `when the phone cannot take the backup, what it had is put back`() {
        runBlocking { newPhone.parts.write(already) }
        backUpEveryPart()
        newPhone.preferences.failWith = IOException("disk full")

        assertEquals(Outcome.Failure(DomainError.Storage), restore())

        newPhone.preferences.failWith = null
        newPhoneHolds(already)
        assertEquals(emptyList<Boolean>(), newPhone.addonRepository.refreshCalls)
    }

    @Test
    fun `what was cached from an add-on the backup does not have is forgotten`() = runBlocking {
        newPhone.parts.write(already)
        val dropped = AddonKey.of(addonUrl("other"))
        val kept = AddonKey.of(addonUrl("aio"))
        newPhone.database.manifests.put(dropped, manifest("Other"), newPhone.clock.instant())
        newPhone.database.manifests.put(kept, manifest("AIOStreams"), newPhone.clock.instant())
        backUpEveryPart()

        restore()

        assertEquals(setOf(kept), newPhone.database.manifests.observeAll().first().keys)
    }

    @Test
    fun `a backup that cannot be written is a storage failure and is not remembered`() = runBlocking {
        phone.documents.failWith = IOException("no room")

        assertEquals(Outcome.Failure(DomainError.Storage), phone.repository.save(DOCUMENT, PASSPHRASE.toCharArray()))
        assertNull(phone.repository.last.first())
    }

    @Test
    fun `a backup that was written but could not be remembered is still saved`() = runBlocking {
        phone.lastBackups.failWith = IOException("no room")

        assertTrue(phone.repository.save(DOCUMENT, PASSPHRASE.toCharArray()) is Outcome.Success)
        assertTrue(DOCUMENT in phone.documents.files)
    }
}

/**
 * A TV with no document picker: a backup saved into Velvet's folder, then found there and restored, through the same
 * calls a picked document goes through (`file://` documents, the device's real files).
 */
@RunWith(RobolectricTestRunner::class)
class FolderBackupTest {
    private val files = ContentResolverDocuments(ApplicationProvider.getApplicationContext(), Dispatchers.IO)
    private val tv = Device(files = files)
    private val newTv = Device(files = files)

    @After
    fun tearDown() {
        tv.database.close()
        newTv.database.close()
    }

    @Test
    fun `a backup saved in Velvet's folder is listed there and restores on another device`() = runBlocking {
        tv.parts.write(everyPart)
        val place = tv.repository.place()
        assertTrue(place is BackupPlace.Folder)

        val target = (tv.repository.newInFolder("velvet-backup-2026-12-06.velvet") as Outcome.Success).value
        val saved = tv.repository.save(target, PASSPHRASE.toCharArray())

        assertEquals("velvet-backup-2026-12-06.velvet", (saved as Outcome.Success).value.name)
        val found = (newTv.repository.inFolder() as Outcome.Success).value
        assertEquals(listOf("velvet-backup-2026-12-06.velvet"), found.map { it.name })
        assertEquals(Outcome.Success(Unit), newTv.repository.restore(found.single().document, PASSPHRASE.toCharArray()))
        assertEquals(everyPart.addons, newTv.parts.read().addons)
    }

    @Test
    fun `a second backup the same day is saved beside the first, never over it`() = runBlocking {
        val name = "velvet-backup-2026-12-06.velvet"
        val first = (tv.repository.newInFolder(name) as Outcome.Success).value
        tv.repository.save(first, PASSPHRASE.toCharArray())

        val second = (tv.repository.newInFolder(name) as Outcome.Success).value
        tv.repository.save(second, PASSPHRASE.toCharArray())

        val names = (tv.repository.inFolder() as Outcome.Success).value.map { it.name }.toSet()
        assertEquals(setOf(name, "velvet-backup-2026-12-06 (1).velvet"), names)
    }
}
