package codes.afk.velvet.core.data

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

    @Binds abstract fun streamRepository(repository: DefaultStreamRepository): StreamRepository

    @Binds abstract fun subtitleRepository(repository: DefaultSubtitleRepository): SubtitleRepository

    @Binds abstract fun qualityRepository(repository: DefaultQualityRepository): QualityRepository

    @Binds abstract fun watchlistRepository(repository: DefaultWatchlistRepository): WatchlistRepository

    @Binds abstract fun progressRepository(repository: DefaultProgressRepository): ProgressRepository

    @Binds abstract fun searchRepository(repository: DefaultSearchRepository): SearchRepository

    @Binds abstract fun preferencesRepository(repository: DefaultPreferencesRepository): PreferencesRepository
}

/** What the player asks of the data layer beyond the repositories every screen uses. */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class PlayerBindings {
    @Binds abstract fun playerChoicesRepository(repository: DefaultPlayerChoicesRepository): PlayerChoicesRepository

    @Binds abstract fun releaseRanking(ranking: AddonOrderRanking): ReleaseRanking
}

@Module
@InstallIn(SingletonComponent::class)
internal object DataProviders {
    /** The region of the device's locale: the best country guess a TV without a SIM card has. */
    @Provides @DeviceCountry fun deviceCountry(): String = Locale.getDefault().country
}
