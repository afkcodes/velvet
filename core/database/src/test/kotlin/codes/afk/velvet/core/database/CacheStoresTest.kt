package codes.afk.velvet.core.database

import app.cash.turbine.test
import codes.afk.velvet.core.model.AddonKey
import codes.afk.velvet.core.model.CacheFreshness
import codes.afk.velvet.core.model.Cached
import codes.afk.velvet.core.model.CatalogKey
import codes.afk.velvet.core.model.ContentType
import java.time.Instant
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CacheStoresTest {
    private lateinit var database: VelvetDatabase
    private val fetchedAt = Instant.parse("2026-11-22T10:00:00Z")
    private val freshness = CacheFreshness(14_400.seconds, 3_600.seconds, 604_800.seconds)

    @Before
    fun setUp() {
        database = VelvetDatabase.inMemory(context())
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun catalog(addon: AddonKey, id: String = "top") = CatalogKey(addon, ContentType.Movie, id)

    private fun page(vararg ids: String) = Cached(ids.map { preview(it) }, fetchedAt, freshness)

    @Test
    fun `a manifest round-trips with its resources and catalogs`() = runTest {
        database.manifests.observeAll().test {
            assertEquals(emptyMap<AddonKey, Any>(), awaitItem())

            database.manifests.put(keyOf("a"), manifest(), fetchedAt)

            val cached = awaitItem().getValue(keyOf("a"))
            assertEquals(manifest(), cached.value)
            assertEquals(fetchedAt, cached.fetchedAt)
        }
    }

    @Test
    fun `putting a manifest again replaces it`() = runTest {
        database.manifests.put(keyOf("a"), manifest("Old"), fetchedAt)
        database.manifests.put(keyOf("a"), manifest("New"), fetchedAt.plusSeconds(60))

        database.manifests.observeAll().test {
            val cached = awaitItem().getValue(keyOf("a"))
            assertEquals("New", cached.value.name)
            assertEquals(fetchedAt.plusSeconds(60), cached.fetchedAt)
        }
    }

    @Test
    fun `catalog pages come back in page order with the freshness the add-on sent`() = runTest {
        val top = catalog(keyOf("a"))
        database.catalogs.putPage(top, skip = 2, page = page("tt3", "tt4"))
        database.catalogs.replaceCatalog(top, page("tt1", "tt2"))
        database.catalogs.putPage(top, skip = 2, page = page("tt3", "tt4"))

        database.catalogs.observeAll().test {
            val pages = awaitItem()
            assertEquals(listOf(0, 2), pages.map { it.skip })
            assertEquals(listOf("tt1", "tt2"), pages[0].page.value.map { it.id })
            assertEquals(preview("tt1"), pages[0].page.value.first())
            assertEquals(freshness, pages[0].page.freshness)
            assertEquals(fetchedAt, pages[0].page.fetchedAt)
            assertEquals(top, pages[0].catalog)
        }
    }

    @Test
    fun `the item count is where the next page starts`() = runTest {
        val top = catalog(keyOf("a"))
        assertEquals(0, database.catalogs.itemCount(top))

        database.catalogs.replaceCatalog(top, page("tt1", "tt2"))
        database.catalogs.putPage(top, skip = 2, page = page("tt3"))

        assertEquals(3, database.catalogs.itemCount(top))
        assertEquals(0, database.catalogs.itemCount(catalog(keyOf("a"), id = "other")))
    }

    @Test
    fun `a refreshed first page drops the later pages, which may have shifted`() = runTest {
        val top = catalog(keyOf("a"))
        database.catalogs.replaceCatalog(top, page("tt1", "tt2"))
        database.catalogs.putPage(top, skip = 2, page = page("tt3"))

        database.catalogs.replaceCatalog(top, page("tt9", "tt1"))

        database.catalogs.observeAll().test {
            val pages = awaitItem()
            assertEquals(listOf(0), pages.map { it.skip })
            assertEquals(listOf("tt9", "tt1"), pages.single().page.value.map { it.id })
        }
    }

    @Test
    fun `watching the pages reads again only the pages written, the others are the very same`() = runTest {
        val a = catalog(keyOf("a"))
        val b = catalog(keyOf("b"))
        database.catalogs.replaceCatalog(a, page("tt1"))
        database.catalogs.replaceCatalog(b, page("tt2"))

        database.catalogs.observeAll().test {
            val before = awaitItem()
            // Written again at the very same instant with a page of the same size: still read anew.
            database.catalogs.replaceCatalog(a, page("tt3"))
            val after = awaitItem()

            assertEquals(listOf("tt3"), after.first { it.catalog == a }.page.value.map { it.id })
            assertSame(before.first { it.catalog == b }, after.first { it.catalog == b })
        }
    }

    @Test
    fun `replacing one catalog leaves the others alone`() = runTest {
        database.catalogs.replaceCatalog(catalog(keyOf("a"), "top"), page("tt1"))
        database.catalogs.replaceCatalog(catalog(keyOf("a"), "new"), page("tt2"))
        database.catalogs.replaceCatalog(catalog(keyOf("b"), "top"), page("tt3"))

        database.catalogs.replaceCatalog(catalog(keyOf("a"), "top"), page("tt4"))

        database.catalogs.observeAll().test {
            assertEquals(setOf("tt4", "tt2", "tt3"), awaitItem().flatMap { p -> p.page.value.map { it.id } }.toSet())
        }
    }

    @Test
    fun `a meta round-trips as its add-on wrote it, with its episodes`() = runTest {
        assertNull(database.metas.get(ContentType.Series, "tt0903747"))

        database.metas.put(keyOf("a"), ContentType.Series, "tt0903747", Cached(metaText(), fetchedAt, freshness))

        val cached = checkNotNull(database.metas.get(ContentType.Series, "tt0903747"))
        // The row says which form it is in as its first member, which readers of the detail skip.
        assertEquals(Json.parseToJsonElement(metaText()), JsonObject(members(cached.value) - "velvetMeta"))
        assertEquals(freshness, cached.freshness)
        assertEquals(fetchedAt, cached.fetchedAt)
    }

    @Test
    fun `a meta is found by the type and id it was asked for`() = runTest {
        database.metas.put(keyOf("a"), ContentType.Series, "tt0903747", Cached(metaText(), fetchedAt, freshness))

        assertNull(database.metas.get(ContentType.Movie, "tt0903747"))
    }

    @Test
    fun `an unspecified freshness stays unspecified`() = runTest {
        val cached = Cached(metaText(), fetchedAt, CacheFreshness.Unspecified)
        database.metas.put(keyOf("a"), ContentType.Series, "tt0903747", cached)

        assertEquals(CacheFreshness.Unspecified, database.metas.get(ContentType.Series, "tt0903747")?.freshness)
    }

    @Test
    fun `forgetting an add-on drops its manifest, pages and metas and nobody else's`() = runTest {
        val a = keyOf("a")
        val b = keyOf("b")
        database.manifests.put(a, manifest("A"), fetchedAt)
        database.manifests.put(b, manifest("B"), fetchedAt)
        database.catalogs.replaceCatalog(catalog(a), page("tt1"))
        database.catalogs.replaceCatalog(catalog(b), page("tt2"))
        database.metas.put(a, ContentType.Movie, "tt1", Cached(metaText("tt1"), fetchedAt, freshness))
        database.metas.put(b, ContentType.Movie, "tt2", Cached(metaText("tt2"), fetchedAt, freshness))

        database.forgetAddon(a)

        assertEquals(setOf(b), database.manifests.observeAll().first().keys)
        assertEquals(listOf(catalog(b)), database.catalogs.observeAll().first().map { it.catalog })
        assertNull(database.metas.get(ContentType.Movie, "tt1"))
        val kept = checkNotNull(database.metas.get(ContentType.Movie, "tt2")).value
        assertEquals(JsonPrimitive("tt2"), members(kept)["id"])
    }

    @Test
    fun `a cached row that no longer decodes is a miss, not a crash`() = runTest {
        val room = inMemoryRoom()
        room.metas().upsert(MetaRow("series", "tt1", "k", "{not json", 0, null, null, null))
        room.manifests().upsert(ManifestRow("k", "{not json", 0))

        assertNull(MetaStore(room.metas()).get(ContentType.Series, "tt1"))
        assertEquals(emptyMap<AddonKey, Any>(), ManifestStore(room.manifests()).observeAll().first())
        room.close()
    }

    @Test
    fun `a meta an older Velvet cached in a form of its own is a miss, fetched again`() = runTest {
        val room = inMemoryRoom()
        val older = """{"id":"tt1","type":"movie","name":"Dune","directors":["Denis Villeneuve"]}"""
        room.metas().upsert(MetaRow("movie", "tt1", "k", older, 0, null, null, null))

        assertNull(MetaStore(room.metas()).get(ContentType.Movie, "tt1"))
        room.close()
    }

    @Test
    fun `an empty meta still says its form`() = runTest {
        database.metas.put(keyOf("a"), ContentType.Movie, "tt1", Cached("{}", fetchedAt, freshness))

        assertEquals("""{"velvetMeta":2}""", database.metas.get(ContentType.Movie, "tt1")?.value)
    }

    private fun members(json: String): Map<String, JsonElement> = Json.parseToJsonElement(json).jsonObject
}
