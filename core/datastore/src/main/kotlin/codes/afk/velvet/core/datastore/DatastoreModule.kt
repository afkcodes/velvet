package codes.afk.velvet.core.datastore

import android.content.Context
import androidx.datastore.dataStoreFile
import codes.afk.velvet.core.common.IoDispatcher
import codes.afk.velvet.core.common.Logger
import com.google.crypto.tink.Aead
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher

/**
 * The one key every encrypted store uses. It is shared, and opened once: two threads creating the keyset at the same
 * moment could each generate a different one, and whatever was encrypted under the loser would be unreadable.
 */
internal class SecretsKey(context: Context) {
    val aead: Lazy<Aead> = lazy { keystoreAead(context) }
}

@Module
@InstallIn(SingletonComponent::class)
internal object DatastoreModule {
    @Provides @Singleton fun secretsKey(@ApplicationContext context: Context): SecretsKey = SecretsKey(context)

    @Provides
    @Singleton
    fun installedAddonsStore(
        @ApplicationContext context: Context,
        key: SecretsKey,
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
        logger: Logger,
    ): InstalledAddonsStore =
        installedAddonsStore({ context.dataStoreFile(INSTALLED_ADDONS_FILE) }, key.aead, ioDispatcher, logger)

    @Provides
    @Singleton
    fun aiostreamsAccountStore(
        @ApplicationContext context: Context,
        key: SecretsKey,
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
        logger: Logger,
    ): AiostreamsAccountStore =
        aiostreamsAccountStore({ context.dataStoreFile(AIOSTREAMS_ACCOUNT_FILE) }, key.aead, ioDispatcher, logger)

    @Provides
    @Singleton
    fun tmdbTokenStore(
        @ApplicationContext context: Context,
        key: SecretsKey,
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
        logger: Logger,
    ): TmdbTokenStore = tmdbTokenStore({ context.dataStoreFile(TMDB_TOKEN_FILE) }, key.aead, ioDispatcher, logger)

    @Provides
    @Singleton
    fun preferencesStore(
        @ApplicationContext context: Context,
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
        logger: Logger,
    ): PreferencesStore =
        preferencesStore({ context.dataStoreFile(PREFERENCES_FILE) }, scopeOn(ioDispatcher)) {
            logger.reset("preferences")
        }

    @Provides
    @Singleton
    fun addonHealthStore(
        @ApplicationContext context: Context,
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
        logger: Logger,
    ): AddonHealthStore =
        addonHealthStore({ context.dataStoreFile(ADDON_HEALTH_FILE) }, scopeOn(ioDispatcher)) {
            logger.reset("add-on health")
        }

    @Provides
    @Singleton
    fun recentSearchesStore(
        @ApplicationContext context: Context,
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
        logger: Logger,
    ): RecentSearchesStore =
        recentSearchesStore({ context.dataStoreFile(RECENT_SEARCHES_FILE) }, scopeOn(ioDispatcher)) {
            logger.reset("recent searches")
        }

    @Provides
    @Singleton
    fun playerChoicesStore(
        @ApplicationContext context: Context,
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
        logger: Logger,
    ): PlayerChoicesStore =
        playerChoicesStore({ context.dataStoreFile(PLAYER_CHOICES_FILE) }, scopeOn(ioDispatcher)) {
            logger.reset("player choices")
        }

    @Provides
    @Singleton
    fun qualityStore(
        @ApplicationContext context: Context,
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
        logger: Logger,
    ): QualityStore =
        qualityStore({ context.dataStoreFile(QUALITY_FILE) }, scopeOn(ioDispatcher)) { logger.reset("video quality") }

    @Provides
    @Singleton
    fun introTimingsStore(
        @ApplicationContext context: Context,
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
        logger: Logger,
    ): IntroTimingsStore =
        introTimingsStore({ context.dataStoreFile(INTRO_TIMINGS_FILE) }, scopeOn(ioDispatcher)) {
            logger.reset("intro timings")
        }

    @Provides
    @Singleton
    fun lastBackupStore(
        @ApplicationContext context: Context,
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
        logger: Logger,
    ): LastBackupStore =
        lastBackupStore({ context.dataStoreFile(LAST_BACKUP_FILE) }, scopeOn(ioDispatcher)) {
            logger.reset("last backup")
        }
}

/**
 * What the device learns of its connection while videos play: the speed each kind of network usually sustains, and how
 * many connections at once each host served fastest. About this device, so never in a backup.
 */
@Module
@InstallIn(SingletonComponent::class)
internal object ConnectionStoresModule {
    @Provides
    @Singleton
    fun connectionSpeedStore(
        @ApplicationContext context: Context,
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
        logger: Logger,
    ): ConnectionSpeedStore =
        connectionSpeedStore({ context.dataStoreFile(CONNECTION_SPEED_FILE) }, scopeOn(ioDispatcher)) {
            logger.reset("connection speed")
        }

    @Provides
    @Singleton
    fun hostConnectionsStore(
        @ApplicationContext context: Context,
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
        logger: Logger,
    ): HostConnectionsStore =
        hostConnectionsStore({ context.dataStoreFile(HOST_CONNECTIONS_FILE) }, scopeOn(ioDispatcher)) {
            logger.reset("host connections")
        }
}
