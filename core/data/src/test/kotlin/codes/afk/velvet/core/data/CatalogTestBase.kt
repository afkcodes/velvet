package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.AddonTimeouts
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.CacheFreshness
import codes.afk.velvet.core.model.Cached
import codes.afk.velvet.core.model.CatalogKey
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.model.key
import codes.afk.velvet.core.testing.FakeAddonRepository
import codes.afk.velvet.core.testing.FakeNetworkMonitor
import codes.afk.velvet.core.testing.catalogDefinition
import codes.afk.velvet.core.testing.metaPreview
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.junit.After
import org.junit.Before
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Shared setup of the catalog tests: real HTTP against MockWebServer and a real in-memory database (real time). */
@RunWith(RobolectricTestRunner::class)
internal abstract class CatalogTestBase {
    protected val harness = Harness(AddonTimeouts(catalog = 600.milliseconds))
    protected val addons = FakeAddonRepository()
    protected val network = FakeNetworkMonitor()
    protected lateinit var repository: DefaultCatalogRepository

    @Before
    fun setUp() {
        harness.start()
        repository =
            DefaultCatalogRepository(
                addons = addons,
                network = network,
                client = harness.client,
                store = harness.database.catalogs,
                clock = harness.clock,
                logger = harness.logger,
                defaultDispatcher = Dispatchers.Unconfined,
            )
    }

    @After fun tearDown() = harness.stop()

    protected fun install(vararg installed: Addon) = addons.install(*installed)

    protected fun addon(name: String, vararg catalogs: String) =
        harness.addon(name, catalogs = catalogs.map { catalogDefinition(id = it, name = "$it of $name") })

    protected fun key(addon: Addon, catalogId: String = "top") = CatalogKey(addon.key, ContentType.Movie, catalogId)

    protected fun page(vararg ids: String): List<MetaPreview> = ids.map { metaPreview(it) }

    protected suspend fun cache(
        addon: Addon,
        vararg ids: String,
        age: Duration = Duration.ZERO,
        freshness: CacheFreshness = CacheFreshness.Unspecified,
        catalogId: String = "top",
        skip: Int = 0,
    ) {
        val cached = Cached(page(*ids), harness.clock.instant().minusSeconds(age.inWholeSeconds), freshness)
        val catalog = key(addon, catalogId)
        if (skip == 0) harness.database.catalogs.replaceCatalog(catalog, cached)
        else harness.database.catalogs.putPage(catalog, skip, cached)
    }

    /** The rows with every catalog near the viewer, as when the whole of Home is on screen. */
    protected fun DefaultCatalogRepository.homeRows(): Flow<HomeRows> =
        homeRows(addons.addons.map { list -> list.homeSources().map { it.key } })

    /** The titles of each row that has them (a row waiting for its titles has none to show). */
    protected fun HomeRows.ids() = rows.filterNot { it.isWaiting }.map { row -> row.items.map { it.id } }

    protected fun route(
        addon: String,
        vararg ids: String,
        catalog: String = "top",
        delay: Long = 0,
        extras: String = "",
    ) = harness.route("/$addon/catalog/movie/$catalog$extras.json", catalogJson(*ids), delayMillis = delay)
}
