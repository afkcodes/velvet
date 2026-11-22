package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.AddonTimeouts
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.ResourceKind
import codes.afk.velvet.core.model.Subtitle
import codes.afk.velvet.core.testing.FakeAddonRepository
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SubtitleRepositoryTest {
    private val harness = Harness(AddonTimeouts(subtitles = 400.milliseconds))
    private val addons = FakeAddonRepository()
    private lateinit var repository: DefaultSubtitleRepository

    @Before
    fun setUp() {
        harness.start()
        repository = DefaultSubtitleRepository(addons = addons, client = harness.client)
    }

    @After fun tearDown() = harness.stop()

    private fun addon(name: String, resources: List<ResourceKind> = listOf(ResourceKind.Subtitles)): Addon =
        harness.addon(name, resources = resources).also { addons.install(it) }

    private fun subtitleJson(language: String, url: String) =
        """{"id":"$language-$url","url":"$url","lang":"$language"}"""

    private fun serve(addon: String, vararg subtitles: Pair<String, String>, extras: String = "") =
        harness.route(
            "/$addon/subtitles/movie/tt1$extras.json",
            """{"subtitles":[${subtitles.joinToString(",") { (lang, url) -> subtitleJson(lang, url) }}]}""",
        )

    private suspend fun subtitles(extras: Map<String, String> = emptyMap()) =
        repository.subtitles(ContentType.Movie, "tt1", extras)

    private fun urls(map: Map<String, List<Subtitle>>) = map.mapValues { (_, list) ->
        list.map { it.url }
    }

    @Test
    fun `subtitles from every add-on are merged by language`() = runBlocking {
        addon("a")
        addon("b")
        serve("a", "eng" to "https://s.example.net/a-eng.srt", "spa" to "https://s.example.net/a-spa.srt")
        serve("b", "eng" to "https://s.example.net/b-eng.srt", "fra" to "https://s.example.net/b-fra.srt")

        val merged = subtitles().value()

        assertEquals(
            mapOf(
                "eng" to listOf("https://s.example.net/a-eng.srt", "https://s.example.net/b-eng.srt"),
                "spa" to listOf("https://s.example.net/a-spa.srt"),
                "fra" to listOf("https://s.example.net/b-fra.srt"),
            ),
            urls(merged),
        )
        assertEquals(listOf("eng", "spa", "fra"), merged.keys.toList())
    }

    @Test
    fun `languages are merged whatever their case`() = runBlocking {
        addon("a")
        addon("b")
        serve("a", "ENG" to "https://s.example.net/1.srt")
        serve("b", "eng" to "https://s.example.net/2.srt")

        assertEquals(
            mapOf("eng" to listOf("https://s.example.net/1.srt", "https://s.example.net/2.srt")),
            urls(subtitles().value()),
        )
    }

    @Test
    fun `the same link offered twice appears once`() = runBlocking {
        addon("a")
        addon("b")
        serve("a", "eng" to "https://s.example.net/same.srt")
        serve("b", "eng" to "https://s.example.net/same.srt")

        assertEquals(mapOf("eng" to listOf("https://s.example.net/same.srt")), urls(subtitles().value()))
    }

    @Test
    fun `an add-on that fails leaves the others' subtitles`() = runBlocking {
        addon("a")
        addon("b")
        harness.route("/a/subtitles/movie/tt1.json", "{}", code = 500)
        serve("b", "eng" to "https://s.example.net/b.srt")

        assertEquals(mapOf("eng" to listOf("https://s.example.net/b.srt")), urls(subtitles().value()))
    }

    @Test
    fun `it fails only when every add-on asked failed`() = runBlocking {
        addon("a")
        addon("b")
        harness.route("/a/subtitles/movie/tt1.json", "{}", code = 503)
        harness.stall("/b/subtitles/movie/tt1.json")

        assertEquals(DomainError.Http(503), subtitles().error())
    }

    @Test
    fun `with no add-on that serves subtitles the answer is empty, not an error`() = runBlocking {
        addon("streams-only", resources = listOf(ResourceKind.Stream))

        assertEquals(emptyMap<String, Any>(), subtitles().value())
        assertEquals(emptyList<String>(), harness.requested)
    }

    @Test
    fun `the file details are passed to the add-ons`() = runBlocking {
        addon("a")
        serve("a", "eng" to "https://s.example.net/a.srt", extras = "/videoHash=8465d5a8c8b3d6d0&videoSize=84183982080")

        val merged = subtitles(linkedMapOf("videoHash" to "8465d5a8c8b3d6d0", "videoSize" to "84183982080")).value()

        assertEquals(listOf("eng"), merged.keys.toList())
    }
}
