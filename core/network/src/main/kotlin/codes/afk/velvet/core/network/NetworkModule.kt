package codes.afk.velvet.core.network

import codes.afk.velvet.core.common.IoDispatcher
import codes.afk.velvet.core.common.Logger
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import okhttp3.OkHttpClient

/** The app's version name, which the application provides; the HTTP client sends it as `Velvet/<version>`. */
@Qualifier @Retention(AnnotationRetention.RUNTIME) public annotation class AppVersion

@Module
@InstallIn(SingletonComponent::class)
internal object NetworkModule {
    /** One client for the whole app, so connections are shared. */
    @Provides
    @Singleton
    fun okHttpClient(@AppVersion appVersion: String, logger: Logger): OkHttpClient =
        createHttpClient(appVersion, logger)

    @Provides
    @Singleton
    fun httpFetcher(client: OkHttpClient, @IoDispatcher ioDispatcher: CoroutineDispatcher): HttpFetcher =
        HttpFetcher(client, ioDispatcher)
}
