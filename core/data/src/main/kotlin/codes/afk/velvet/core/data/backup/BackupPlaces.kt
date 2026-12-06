package codes.afk.velvet.core.data.backup

import android.content.Context
import android.net.Uri
import codes.afk.velvet.core.common.IoDispatcher
import codes.afk.velvet.core.model.BackupPlace
import codes.afk.velvet.core.model.FolderBackup
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/** Under Velvet's files on shared storage: `Android/data/<package>/files/backups`. */
private const val FOLDER = "backups"

/**
 * Where this device's backups are: chosen with the system's document picker, or, on a device with none
 * ([DocumentPicker]: a TV), in Velvet's own folder on shared storage. The folder needs no permission
 * (`Context.getExternalFilesDir`), and `adb push` or a file manager reach it. A file in it is a document as a picked
 * one is, named by its `file://` URI instead of a content URI, so it is read and written the same way
 * ([BackupDocuments]). Main-safe.
 */
internal class BackupPlaces
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val picker: DocumentPicker,
    @IoDispatcher private val io: CoroutineDispatcher,
) {
    /**
     * The picker where there is one, else the folder. A device with neither (no picker, and shared storage not there)
     * keeps to the picker, whose absence the Backup page then says.
     */
    suspend fun place(): BackupPlace {
        if (picker.available()) return BackupPlace.Picker
        val folder = withContext(io) { context.getExternalFilesDir(FOLDER) }
        return folder?.let { BackupPlace.Folder(it.path) } ?: BackupPlace.Picker
    }

    /**
     * The files in the folder, the one written last first: any file, since a copy may have lost its `.velvet` on the
     * way, and a restore tells a backup from anything else. Throws [IOException] when the folder cannot be read.
     */
    suspend fun inFolder(): List<FolderBackup> =
        withContext(io) {
            val files = folder().listFiles() ?: throw IOException("Velvet's folder could not be read")
            files
                .filter { it.isFile && !it.isHidden }
                .sortedWith(compareByDescending<File> { it.lastModified() }.thenBy { it.name })
                .map { FolderBackup(it.document(), it.name, Instant.ofEpochMilli(it.lastModified())) }
        }

    /**
     * Where a new backup called [name] goes in the folder: that name, or, when a file is already called that, the first
     * of "name (1).velvet", "name (2).velvet"… that is free, as the system's picker names a copy. Throws [IOException]
     * when there is no folder.
     */
    suspend fun newInFolder(name: String): String = withContext(io) { freeFile(folder(), name).document() }

    private fun folder(): File = context.getExternalFilesDir(FOLDER) ?: throw IOException("Shared storage is not there")
}

/** [name] in [folder] if no file is called that, else the first "stem (n).extension" that is free. */
internal fun freeFile(folder: File, name: String): File {
    val wanted = File(folder, name)
    if (!wanted.exists()) return wanted
    val dot = name.lastIndexOf('.').takeIf { it > 0 } ?: name.length
    val stem = name.substring(0, dot)
    val extension = name.substring(dot)
    return generateSequence(1) { it + 1 }.map { File(folder, "$stem ($it)$extension") }.first { !it.exists() }
}

private fun File.document(): String = Uri.fromFile(this).toString()
