package codes.afk.velvet.core.data

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.testing.FakeMetaRepository
import codes.afk.velvet.core.testing.metaDetail
import codes.afk.velvet.core.testing.metaPreview
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * A card's art: a title's own backdrop and logo pass through; one that lacks them takes them from what is known of its
 * detail (in memory or cached) at once, and one never looked up from the add-ons, a few at a time; a title nobody can
 * say anything of keeps its poster.
 */
class TitleArtRepositoryTest {
    private val meta = FakeMetaRepository()
    private val repository = DefaultTitleArtRepository(meta, Dispatchers.Unconfined)

    private fun detail(id: String) =
        metaDetail(id)
            .copy(background = "https://img.example.net/bg-$id.jpg", logo = "https://img.example.net/lg-$id.png")

    /** Makes title [id]'s detail known without asking anyone, as one cached is. */
    private fun cache(id: String) {
        meta.respond(ContentType.Movie, id, Outcome.Success(detail(id)))
        meta.known += "movie:$id"
    }

    private fun answers(titles: List<MetaPreview>) = runBlocking { repository.withArt(titles).toList() }

    @Test
    fun `a title with its own art passes untouched and nobody is asked`() {
        val own = metaPreview("tt1").copy(background = "bg", logo = "lg")
        assertEquals(listOf(listOf(own)), answers(listOf(own)))
    }

    @Test
    fun `a title that lacks its art takes it from its cached detail at once`() {
        cache("tt1")
        val answers = answers(listOf(metaPreview("tt1")))
        assertEquals(1, answers.size)
        assertEquals(emptyList<String>(), meta.summaryRequests)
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

    @Test
    fun `asking again about a list whose first titles are known asks nobody about the ones after them`() {
        // The same list comes again each time a catalog answers: it must not ask about a few more titles each time.
        val many = (1..TitleArtRepository.MOST_LOOKED_UP + 3).map { metaPreview("tt$it") }
        many.forEach { meta.respond(it.type, it.id, Outcome.Success(detail(it.id))) }
        many.take(TitleArtRepository.MOST_LOOKED_UP).forEach { meta.known += "movie:${it.id}" }

        val answers = answers(many)

        assertEquals(1, answers.size)
        assertEquals(emptyList<String>(), meta.summaryRequests)
    }

    @Test
    fun `a title's art is read without its episodes`() {
        meta.respond(ContentType.Movie, "tt2", Outcome.Success(detail("tt2")))

        answers(listOf(metaPreview("tt2")))

        assertEquals(listOf("movie:tt2"), meta.summaryRequests)
        assertEquals(emptyList<String>(), meta.detailRequests)
    }
}
