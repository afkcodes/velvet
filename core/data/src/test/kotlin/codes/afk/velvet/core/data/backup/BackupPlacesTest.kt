package codes.afk.velvet.core.data.backup

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.model.BackupPlace
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

private val Documents = ComponentName("com.android.documentsui", "com.android.documentsui.picker.PickActivity")
private val TvStub = ComponentName("com.google.android.tv.frameworkpackagestubs", ".Stubs\$DocumentsStub")

/** Whether a device has a document picker, and Velvet's folder where it has none. */
@RunWith(RobolectricTestRunner::class)
class BackupPlacesTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val picker = DocumentPicker(context, Dispatchers.Unconfined)
    private val places = BackupPlaces(context, picker, Dispatchers.Unconfined)
    private val folder: File by lazy { requireNotNull(context.getExternalFilesDir("backups")) }

    /** [component] answers [action] for any type, as the system's documents app declares it. */
    private fun answers(component: ComponentName, action: String) {
        val packages = shadowOf(context.packageManager)
        packages.addActivityIfNotPresent(component)
        val filter =
            IntentFilter(action).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
                addCategory(Intent.CATEGORY_OPENABLE)
                addDataType("*/*")
            }
        packages.addIntentFilterForActivity(component, filter)
    }

    @Test
    fun `a phone's documents app is a picker`() = runBlocking {
        answers(Documents, Intent.ACTION_OPEN_DOCUMENT)
        answers(Documents, Intent.ACTION_CREATE_DOCUMENT)

        assertTrue(picker.available())
        assertEquals(BackupPlace.Picker, places.place())
    }

    @Test
    fun `a device with no activity for documents has no picker, and keeps backups in Velvet's folder`() = runBlocking {
        assertFalse(picker.available())
        assertEquals(BackupPlace.Folder(folder.path), places.place())
    }

    /** The Sony Bravia (Android TV 9): nothing opens a document, and creating one goes to a stub that does nothing. */
    @Test
    fun `Android TV's framework stub is no picker`() = runBlocking {
        answers(TvStub, Intent.ACTION_CREATE_DOCUMENT)

        assertFalse(picker.available())
    }

    @Test
    fun `a device that opens documents but only creates them with a stub has no picker`() = runBlocking {
        answers(Documents, Intent.ACTION_OPEN_DOCUMENT)
        answers(TvStub, Intent.ACTION_CREATE_DOCUMENT)

        assertFalse(picker.available())
    }

    @Test
    fun `the folder lists its files, the one written last first, as documents`() = runBlocking {
        file("older.velvet", modified = 1_000)
        file("newer.velvet", modified = 3_000)
        file("copied without its extension", modified = 2_000)
        file(".hidden", modified = 4_000)
        File(folder, "a folder").mkdirs()

        val found = places.inFolder()

        assertEquals(listOf("newer.velvet", "copied without its extension", "older.velvet"), found.map { it.name })
        assertEquals(3_000L, found.first().modified.toEpochMilli())
        assertEquals(File(folder, "newer.velvet").path, Uri.parse(found.first().document).path)
        assertEquals("file", Uri.parse(found.first().document).scheme)
    }

    @Test fun `an empty folder lists nothing`() = runBlocking { assertEquals(emptyList<Any>(), places.inFolder()) }

    @Test
    fun `a new backup takes its name, or the first numbered one that is free`() = runBlocking {
        val name = "velvet-backup-2026-12-06.velvet"
        assertEquals(File(folder, name).path, Uri.parse(places.newInFolder(name)).path)

        file(name, modified = 1_000)
        file("velvet-backup-2026-12-06 (1).velvet", modified = 1_000)

        assertEquals(File(folder, "velvet-backup-2026-12-06 (2).velvet").path, Uri.parse(places.newInFolder(name)).path)
    }

    @Test
    fun `a name with no extension is numbered at its end`() {
        File(folder, "backup").writeText("x")

        assertEquals("backup (1)", freeFile(folder, "backup").name)
    }

    private fun file(name: String, modified: Long) {
        val file = File(folder, name)
        file.writeText("not a backup")
        file.setLastModified(modified)
    }
}
