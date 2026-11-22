package codes.afk.velvet.core.datastore

import codes.afk.velvet.core.common.Logger
import com.google.crypto.tink.Aead
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob

private const val TAG = "Secrets"

/** DataStore does all its reading and writing on this scope, on the app's injected IO dispatcher. */
private fun scopeOn(ioDispatcher: CoroutineDispatcher) = CoroutineScope(SupervisorJob() + ioDispatcher)

/** Logs that [store] had to start empty. It names the store only: a log line never carries a secret. */
private fun Logger.reset(store: String) = warn(TAG, "The $store store was unreadable and was reset")

internal fun installedAddonsStore(
    file: File,
    aead: Lazy<Aead>,
    ioDispatcher: CoroutineDispatcher,
    logger: Logger,
): InstalledAddonsStore =
    DataStoreInstalledAddonsStore(
        encryptedDataStore(
            file = file,
            serializer = StoredAddons.serializer(),
            defaultValue = StoredAddons(),
            aead = aead,
            scope = scopeOn(ioDispatcher),
            onReset = { logger.reset("installed add-ons") },
        )
    )

internal fun aiostreamsAccountStore(
    file: File,
    aead: Lazy<Aead>,
    ioDispatcher: CoroutineDispatcher,
    logger: Logger,
): AiostreamsAccountStore =
    DataStoreAiostreamsAccountStore(
        encryptedDataStore(
            file = file,
            serializer = StoredAccountFile.serializer(),
            defaultValue = StoredAccountFile(),
            aead = aead,
            scope = scopeOn(ioDispatcher),
            onReset = { logger.reset("AIOStreams account") },
        )
    )
