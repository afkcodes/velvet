package codes.afk.velvet.core.datastore

import codes.afk.velvet.core.common.Logger
import com.google.crypto.tink.Aead
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob

private const val TAG = "Secrets"

/** The names of the files; each is also bound into what is encrypted in it, so a file renamed is unreadable. */
internal const val INSTALLED_ADDONS_FILE = "installed_addons.enc"
internal const val AIOSTREAMS_ACCOUNT_FILE = "aiostreams_account.enc"
internal const val TMDB_TOKEN_FILE = "tmdb_token.enc"

/**
 * The plain (non-secret) files: the viewer's choices, their recent searches, how the add-ons answered, what they set in
 * the player, the quality videos are offered in, when the last backup was made, the episodes' intro timings, the
 * connection's usual speed and how many connections at once each host served fastest.
 */
internal const val PREFERENCES_FILE = "preferences.json"
internal const val RECENT_SEARCHES_FILE = "recent_searches.json"
internal const val ADDON_HEALTH_FILE = "addon_health.json"
internal const val PLAYER_CHOICES_FILE = "player_choices.json"
internal const val QUALITY_FILE = "quality.json"
internal const val LAST_BACKUP_FILE = "last_backup.json"
internal const val INTRO_TIMINGS_FILE = "intro_timings.json"
internal const val CONNECTION_SPEED_FILE = "connection_speed.json"
internal const val HOST_CONNECTIONS_FILE = "host_connections.json"

/** DataStore does all its reading and writing on this scope, on the app's injected IO dispatcher. */
internal fun scopeOn(ioDispatcher: CoroutineDispatcher) = CoroutineScope(SupervisorJob() + ioDispatcher)

/** Logs that [store] had to start empty. It names the store only: a log line never carries a secret. */
internal fun Logger.reset(store: String) = warn(TAG, "The $store store was unreadable and was reset")

internal fun installedAddonsStore(
    produceFile: () -> File,
    aead: Lazy<Aead>,
    ioDispatcher: CoroutineDispatcher,
    logger: Logger,
): InstalledAddonsStore =
    DataStoreInstalledAddonsStore(
        encryptedDataStore(
            fileName = INSTALLED_ADDONS_FILE,
            produceFile = produceFile,
            serializer = StoredAddons.serializer(),
            defaultValue = StoredAddons(),
            aead = aead,
            scope = scopeOn(ioDispatcher),
            onReset = { logger.reset("installed add-ons") },
        )
    )

internal fun aiostreamsAccountStore(
    produceFile: () -> File,
    aead: Lazy<Aead>,
    ioDispatcher: CoroutineDispatcher,
    logger: Logger,
): AiostreamsAccountStore =
    DataStoreAiostreamsAccountStore(
        encryptedDataStore(
            fileName = AIOSTREAMS_ACCOUNT_FILE,
            produceFile = produceFile,
            serializer = StoredAccountFile.serializer(),
            defaultValue = StoredAccountFile(),
            aead = aead,
            scope = scopeOn(ioDispatcher),
            onReset = { logger.reset("AIOStreams account") },
        )
    )

internal fun tmdbTokenStore(
    produceFile: () -> File,
    aead: Lazy<Aead>,
    ioDispatcher: CoroutineDispatcher,
    logger: Logger,
): TmdbTokenStore =
    DataStoreTmdbTokenStore(
        encryptedDataStore(
            fileName = TMDB_TOKEN_FILE,
            produceFile = produceFile,
            serializer = StoredTmdbToken.serializer(),
            defaultValue = StoredTmdbToken(),
            aead = aead,
            scope = scopeOn(ioDispatcher),
            onReset = { logger.reset("TMDB token") },
        )
    )
