package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.AddonCallObserver
import codes.afk.velvet.core.data.backup.BackupDocuments
import codes.afk.velvet.core.data.backup.ContentResolverDocuments
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.util.Locale

@Module
@InstallIn(SingletonComponent::class)
internal abstract class DataBindings {
    @Binds abstract fun addonRepository(repository: DefaultAddonRepository): AddonRepository

    @Binds abstract fun catalogRepository(repository: DefaultCatalogRepository): CatalogRepository

    @Binds abstract fun metaRepository(repository: DefaultMetaRepository): MetaRepository

    @Binds abstract fun titleArtRepository(repository: DefaultTitleArtRepository): TitleArtRepository

    @Binds abstract fun streamRepository(repository: DefaultStreamRepository): StreamRepository

    @Binds abstract fun subtitleRepository(repository: DefaultSubtitleRepository): SubtitleRepository

    @Binds abstract fun qualityRepository(repository: DefaultQualityRepository): QualityRepository

    @Binds abstract fun watchlistRepository(repository: DefaultWatchlistRepository): WatchlistRepository

    @Binds abstract fun progressRepository(repository: DefaultProgressRepository): ProgressRepository

    @Binds abstract fun searchRepository(repository: DefaultSearchRepository): SearchRepository

    @Binds abstract fun preferencesRepository(repository: DefaultPreferencesRepository): PreferencesRepository
}

/** What the data layer gets ready behind the screens, unasked: reading streams, before a title's first read. */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class WarmUpBindings {
    @Binds abstract fun readingWarmUp(warmUp: DefaultReadingWarmUp): ReadingWarmUp
}

/** The backup (ADR 0017), and where it is read from and written to: the documents chosen with the system's picker. */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class BackupBindings {
    @Binds abstract fun backupRepository(repository: DefaultBackupRepository): BackupRepository

    @Binds abstract fun backupDocuments(documents: ContentResolverDocuments): BackupDocuments
}

/**
 * What the data layer listens to: the device's connection and the speed it sustains, and every request sent to an
 * add-on.
 */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class ObserverBindings {
    @Binds abstract fun networkMonitor(monitor: ConnectivityNetworkMonitor): NetworkMonitor

    @Binds
    abstract fun connectionSpeedRepository(repository: DefaultConnectionSpeedRepository): ConnectionSpeedRepository

    @Binds abstract fun addonCallObserver(recorder: AddonHealthRecorder): AddonCallObserver
}

/** What the player asks of the data layer beyond the repositories every screen uses. */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class PlayerBindings {
    @Binds abstract fun playerChoicesRepository(repository: DefaultPlayerChoicesRepository): PlayerChoicesRepository

    @Binds abstract fun introTimingsRepository(repository: DefaultIntroTimingsRepository): IntroTimingsRepository

    @Binds
    abstract fun hostConnectionsRepository(repository: DefaultHostConnectionsRepository): HostConnectionsRepository
}

/** The cast of titles and the people in them, from TMDB, and the viewer's token for it (ADR 0019). */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class CastBindings {
    @Binds abstract fun castRepository(repository: DefaultCastRepository): CastRepository

    @Binds abstract fun tmdbKeyRepository(repository: DefaultTmdbKeyRepository): TmdbKeyRepository
}

@Module
@InstallIn(SingletonComponent::class)
internal object DataProviders {
    /** The region of the device's locale: the best country guess a TV without a SIM card has. */
    @Provides @DeviceCountry fun deviceCountry(): String = Locale.getDefault().country
}
