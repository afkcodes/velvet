package codes.afk.velvet.core.datastore

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import codes.afk.velvet.core.common.traced
import com.google.crypto.tink.Aead
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.GeneralSecurityException
import kotlinx.coroutines.CoroutineScope
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

private val json = Json { ignoreUnknownKeys = true }

/**
 * Stores [serializer]'s JSON encrypted with [aead] (AES-256-GCM through Tink). The file name is bound into the
 * ciphertext as associated data, so one store's file can't be swapped for another's. [aead] is [Lazy] because opening
 * the Android Keystore is disk work: it happens on DataStore's IO thread at first use, never at injection.
 *
 * A file that can't be decrypted or decoded (tampered with, or written under a Keystore key that no longer exists)
 * throws [CorruptionException], and [encryptedDataStore] recovers by starting empty.
 *
 * Traced as `store.secret.read` and `store.secret.write` with the type the file holds (never what is in it); opening
 * the Keystore the first time is inside the first read.
 */
internal class EncryptedSerializer<T>(
    private val serializer: KSerializer<T>,
    override val defaultValue: T,
    private val aead: Lazy<Aead>,
    private val associatedData: ByteArray,
) : Serializer<T> {
    override suspend fun readFrom(input: InputStream): T =
        traced({ "store.secret.read ${serializer.traceName}" }) {
            val bytes = input.readBytes()
            if (bytes.isEmpty()) return defaultValue
            try {
                val plain = aead.value.decrypt(bytes, associatedData)
                json.decodeFromString(serializer, plain.decodeToString())
            } catch (e: GeneralSecurityException) {
                throw CorruptionException("The file can't be decrypted", e)
            } catch (e: SerializationException) {
                throw CorruptionException("The decrypted file can't be read", e)
            }
        }

    override suspend fun writeTo(t: T, output: OutputStream) {
        traced({ "store.secret.write ${serializer.traceName}" }) {
            val plain = json.encodeToString(serializer, t).encodeToByteArray()
            output.write(aead.value.encrypt(plain, associatedData))
        }
    }
}

/**
 * A DataStore over the file [produceFile] returns, whose content is encrypted. DataStore calls [produceFile] on [scope]
 * when it first reads or writes, never while the store is being created, so no disk is touched on the thread that
 * injects it; [fileName] is bound into every ciphertext. A file that is corrupt, or can't be decrypted, is replaced by
 * [defaultValue]: the user adds their add-ons again rather than the app failing to start. [onReset] is told when that
 * happens, so it is never silent. Cancelling [scope] closes the store.
 */
internal fun <T> encryptedDataStore(
    fileName: String,
    produceFile: () -> File,
    serializer: KSerializer<T>,
    defaultValue: T,
    aead: Lazy<Aead>,
    scope: CoroutineScope,
    onReset: () -> Unit,
): DataStore<T> =
    DataStoreFactory.create(
        serializer = EncryptedSerializer(serializer, defaultValue, aead, fileName.encodeToByteArray()),
        corruptionHandler =
            ReplaceFileCorruptionHandler {
                onReset()
                defaultValue
            },
        scope = scope,
        produceFile = produceFile,
    )
