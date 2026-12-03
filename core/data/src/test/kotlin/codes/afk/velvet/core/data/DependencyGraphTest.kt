package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.AddonClient
import codes.afk.velvet.core.addons.AiostreamsSearchClient
import codes.afk.velvet.core.common.Logger
import codes.afk.velvet.core.datastore.AiostreamsAccountStore
import codes.afk.velvet.core.datastore.InstalledAddonsStore
import codes.afk.velvet.core.network.AppVersion
import codes.afk.velvet.core.network.TmdbCacheFolder
import codes.afk.velvet.core.testing.FakeLogger
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import dagger.hilt.components.SingletonComponent
import java.io.File
import javax.inject.Inject
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val TEST_VERSION = "test"

/** What the application provides: the two bindings the core modules ask of it and don't make themselves. */
@Module
@InstallIn(SingletonComponent::class)
internal object ApplicationBindings {
    @Provides fun logger(): Logger = FakeLogger()

    @Provides @AppVersion fun appVersion(): String = TEST_VERSION

    @Provides @TmdbCacheFolder fun tmdbCacheFolder(): File = File("unused")
}

/**
 * Compiling this class makes Hilt build the whole component from every core module's bindings, so a missing or
 * duplicate binding fails the build; running it proves each repository can actually be created from that graph.
 */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class)
class DependencyGraphTest {
    @get:Rule val hilt = HiltAndroidRule(this)

    @Inject lateinit var addonRepository: AddonRepository
    @Inject lateinit var catalogRepository: CatalogRepository
    @Inject lateinit var metaRepository: MetaRepository
    @Inject lateinit var streamRepository: StreamRepository
    @Inject lateinit var subtitleRepository: SubtitleRepository
    @Inject lateinit var qualityRepository: QualityRepository
    @Inject lateinit var watchlistRepository: WatchlistRepository
    @Inject lateinit var progressRepository: ProgressRepository
    @Inject lateinit var searchRepository: SearchRepository
    @Inject lateinit var preferencesRepository: PreferencesRepository
    @Inject lateinit var backupRepository: BackupRepository
    @Inject lateinit var hostConnectionsRepository: HostConnectionsRepository
    @Inject lateinit var castRepository: CastRepository
    @Inject lateinit var tmdbKeyRepository: TmdbKeyRepository
    @Inject lateinit var addonClient: AddonClient
    @Inject lateinit var searchClient: AiostreamsSearchClient
    @Inject lateinit var installedAddons: InstalledAddonsStore
    @Inject lateinit var aiostreamsAccount: AiostreamsAccountStore

    @Test
    fun `every repository and store can be created from the graph`() {
        hilt.inject()

        listOf(
                addonRepository,
                catalogRepository,
                metaRepository,
                streamRepository,
                subtitleRepository,
                qualityRepository,
                watchlistRepository,
                progressRepository,
                searchRepository,
                preferencesRepository,
                backupRepository,
                hostConnectionsRepository,
                castRepository,
                tmdbKeyRepository,
                addonClient,
                searchClient,
                installedAddons,
                aiostreamsAccount,
            )
            .forEach { assertNotNull(it) }
    }
}
