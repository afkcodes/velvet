package codes.afk.velvet.core.data

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.AddonKey
import codes.afk.velvet.core.model.CacheFreshness
import codes.afk.velvet.core.model.Cached
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.testing.FakeMetaRepository
import codes.afk.velvet.core.testing.metaDetail
import codes.afk.velvet.core.testing.metaPreview
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * A card's art: a title's own backdrop and logo pass through; one that lacks them takes them from its cached detail at
 * once, and one never looked up from the add-ons, a few at a time; a title nobody can say anything of keeps its poster.
 */
@RunWith(RobolectricTestRunner::class)
class TitleArtRepositoryTest {
    private val harness = Harness()
    private val meta = FakeMetaRepository()
    private lateinit var repository: DefaultTitleArtRepository

    @Before
    fun setUp() {
        harness.start()
        repository = DefaultTitleArtRepository(harness.database.metas, meta, Dispatchers.Unconfined)
    }

    @After fun tearDown() = harness.stop()

    private fun detail(id: String) =
        metaDetail(id)
            .copy(background = "https://img.example.net/bg-$id.jpg", logo = "https://img.example.net/lg-$id.png")

    private suspend fun cache(id: String) {
        harness.database.metas.put(
            AddonKey("a"),
            ContentType.Movie,
            id,
            Cached(detail(id), harness.clock.instant(), CacheFreshness.Unspecified),
        )
    }

    private fun answers(titles: List<MetaPreview>) = runBlocking { repository.withArt(titles).toList() }

    @Test
    fun `a title with its own art passes untouched and nobody is asked`() {
        val own = metaPreview("tt1").copy(background = "bg", logo = "lg")
        assertEquals(listOf(listOf(own)), answers(listOf(own)))
    }

    @Test
    fun `a title that lacks its art takes it from its cached detail at once`() = runBlocking {
        cache("tt1")
        val answers = answers(listOf(metaPreview("tt1")))
        assertEquals(1, answers.size)
        assertEquals("https://img.example.net/bg-tt1.jpg", answers.single().single().background)
        assertEquals("https://img.example.net/lg-tt1.png", answers.single().single().logo)
    }

    @Test
    fun `a title never looked up takes its art from the add-ons, emitted again as they answer`() {
        meta.respond(ContentType.Movie, "tt2", Outcome.Success(detail("tt2")))
        val answers = answers(listOf(metaPreview("tt2")))
        assertNull("its poster first", answers.first().single().background)
        assertEquals("https://img.example.net/bg-tt2.jpg", answers.last().single().background)
        assertEquals("https://img.example.net/lg-tt2.png", answers.last().single().logo)
    }

    @Test
    fun `a title nobody can say anything of keeps its poster`() {
        val answers = answers(listOf(metaPreview("tt3")))
        assertEquals(listOf(listOf(metaPreview("tt3"))), answers)
    }

    @Test
    fun `a list asks the add-ons about its first titles only`() {
        val many = (1..TitleArtRepository.MOST_LOOKED_UP + 3).map { metaPreview("tt$it") }
        many.forEach { meta.respond(it.type, it.id, Outcome.Success(detail(it.id))) }
        val last = answers(many).last()
        assertEquals(TitleArtRepository.MOST_LOOKED_UP, last.count { it.background != null })
        assertNull(last.last().background)
    }
}
