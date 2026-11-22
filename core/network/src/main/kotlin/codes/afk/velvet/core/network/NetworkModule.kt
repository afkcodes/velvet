package codes.afk.velvet.core.network

import codes.afk.velvet.core.common.IoDispatcher
import codes.afk.velvet.core.common.Logger
import dagger.Lazy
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
    /**
     * One client for the whole app, so connections are shared. Building it loads the TLS stack, so nothing injects it
     * eagerly: consumers take a `Lazy<OkHttpClient>` and first call `get()` off the main thread.
     */
    @Provides
    @Singleton
    fun okHttpClient(@AppVersion appVersion: String, logger: Logger): OkHttpClient =
        createHttpClient(appVersion, logger)

    @Provides
    @Singleton
    fun httpFetcher(client: Lazy<OkHttpClient>, @IoDispatcher ioDispatcher: CoroutineDispatcher): HttpFetcher =
        HttpFetcher({ client.get() }, ioDispatcher)
}
