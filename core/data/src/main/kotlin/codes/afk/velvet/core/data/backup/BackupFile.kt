package codes.afk.velvet.core.data.backup

import codes.afk.velvet.core.common.BackupFault
import codes.afk.velvet.core.common.DefaultDispatcher
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.common.flatMap
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/** The largest file a restore reads. Years of watching are well under a megabyte; anything this big is not a backup. */
internal const val MOST_BACKUP_BYTES = 16 * 1024 * 1024

/**
 * A backup as a file the viewer chose: the payload, locked ([BackupCipher]) on the default dispatcher (its key takes a
 * good part of a second to make), read and written through [BackupDocuments] on the IO one; and where such files are on
 * this device ([places]: the system's picker, or Velvet's folder). Main-safe.
 */
internal class BackupFile
@Inject
constructor(
    private val documents: BackupDocuments,
    private val cipher: BackupCipher,
    val places: BackupPlaces,
    @DefaultDispatcher private val cpu: CoroutineDispatcher,
) {
    /**
     * [data], made at [created], locked with [passphrase] and written to the document [uri]. Returns the document's
     * name when its place says it. Throws [java.io.IOException] when it cannot be written.
     */
    suspend fun write(uri: String, data: BackupData, created: Instant, passphrase: CharArray): String? {
        val sealed = withContext(cpu) { cipher.seal(encodePayload(data, created), passphrase) }
        return documents.write(uri, sealed)
    }

    /**
     * What the document [uri] holds, opened with [passphrase]; or why it cannot be, as [DomainError.Backup]. Throws
     * [java.io.IOException] when it cannot be read.
     */
    suspend fun read(uri: String, passphrase: CharArray): Outcome<BackupData> {
        val bytes = documents.read(uri, MOST_BACKUP_BYTES)
        return if (bytes == null) {
            Outcome.Failure(DomainError.Backup(BackupFault.NotABackup))
        } else {
            withContext(cpu) { cipher.open(bytes, passphrase).flatMap(::decodePayload) }
        }
    }
}
