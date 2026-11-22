package codes.afk.velvet.core.addons

import codes.afk.velvet.core.network.HttpFetcher
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal object AddonsModule {
    @Provides @Singleton fun addonClient(fetcher: HttpFetcher): AddonClient = AddonClient(fetcher)

    @Provides
    @Singleton
    fun aiostreamsSearchClient(fetcher: HttpFetcher): AiostreamsSearchClient = AiostreamsSearchClient(fetcher)
}
