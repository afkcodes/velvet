package codes.afk.velvet.core.data.backup

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.net.toUri
import codes.afk.velvet.core.common.IoDispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/**
 * The files the viewer chose through the system's document picker (the Storage Access Framework): Velvet holds no
 * storage permission, only the grant the picker gives for the one document. A document is named by its content URI, or,
 * on a device with no picker, by the `file://` URI of a file in Velvet's own folder ([BackupFolder]), which the same
 * calls read and write.
 */
internal interface BackupDocuments {
    /**
     * Writes [bytes] to the document [uri], replacing what it held, and returns its name as the viewer's files show it,
     * or null when the place it was saved to does not say. Throws [IOException] when it cannot be written.
     */
    suspend fun write(uri: String, bytes: ByteArray): String?

    /**
     * The document [uri], or null when it is larger than [limit] bytes. Throws [IOException] when it cannot be read.
     */
    suspend fun read(uri: String, limit: Int): ByteArray?
}

internal class ContentResolverDocuments
@Inject
constructor(@ApplicationContext private val context: Context, @IoDispatcher private val io: CoroutineDispatcher) :
    BackupDocuments {
    override suspend fun write(uri: String, bytes: ByteArray): String? =
        withContext(io) {
            val document = uri.toUri()
            // "wt": a document written over must not keep the end of a longer file it held before.
            resolve { context.contentResolver.openOutputStream(document, "wt") }.use { it.write(bytes) }
            nameOf(document)
        }

    override suspend fun read(uri: String, limit: Int): ByteArray? =
        withContext(io) {
            resolve { context.contentResolver.openInputStream(uri.toUri()) }.use { it.readAtMost(limit) }
        }

    /** The name is only for the Backup page to say: a place that will not tell it costs the backup nothing. */
    private fun nameOf(document: Uri): String? =
        if (document.scheme == ContentResolver.SCHEME_FILE) document.lastPathSegment else displayName(document)

    private fun displayName(document: Uri): String? =
        try {
            context.contentResolver.query(document, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        } catch (_: SecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
}

/**
 * What [open] gives, as an [IOException] when it gives nothing or the grant is gone: a provider answers a document it
 * cannot open with null, a refused grant with [SecurityException], a URI it does not know with
 * [IllegalArgumentException].
 */
private inline fun <T : Any> resolve(open: () -> T?): T =
    try {
        open() ?: throw IOException("The document could not be opened")
    } catch (e: SecurityException) {
        throw IOException("The document is no longer ours to open", e)
    } catch (e: IllegalArgumentException) {
        throw IOException("The document is not one this device knows", e)
    }

private const val CHUNK_BYTES = 64 * 1024

/** The stream's bytes, or null once it has more than [limit] of them. */
private fun InputStream.readAtMost(limit: Int): ByteArray? {
    val out = ByteArrayOutputStream()
    val chunk = ByteArray(CHUNK_BYTES)
    var read = read(chunk)
    while (read >= 0 && out.size() <= limit) {
        out.write(chunk, 0, read)
        read = read(chunk)
    }
    return if (out.size() > limit) null else out.toByteArray()
}
