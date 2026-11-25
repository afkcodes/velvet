package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.AddonResponse
import codes.afk.velvet.core.addons.AddonResponses
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.PreferredQuality
import codes.afk.velvet.core.model.StreamSource
import codes.afk.velvet.core.testing.FakePlaybackCapabilities
import codes.afk.velvet.core.testing.addon
import codes.afk.velvet.core.testing.searchResult
import codes.afk.velvet.core.testing.stream
import org.junit.Assert.assertEquals
import org.junit.Test

/** The results of a stream request, ranked with the Search API's details once they are in. */
class RankedReleasesTest {
    private val aio = addon("AIOStreams", isAiostreams = true)
    private val plain = stream("Plain", url = "https://cdn.example.net/plain.mkv")
    private val known = stream("Known", url = "https://cdn.example.net/known.mkv")

    private fun results(details: SearchDetails) =
        StreamResults(
            AddonResponses(listOf(AddonResponse(aio, Outcome.Success(listOf(plain, known)))), emptyList()),
            details,
        )

    @Test
    fun `the Search API's details join the ranking once they arrive`() {
        val cached = searchResult().copy(source = StreamSource.Url("https://cdn.example.net/known.mkv"), cached = true)

        assertEquals(
            listOf("Plain", "Known"),
            results(SearchDetails.Loading).ranked(PreferredQuality.Best, FakePlaybackCapabilities()).map {
                it.stream.name
            },
        )
        assertEquals(
            listOf("Known", "Plain"),
            results(SearchDetails.Loaded(listOf(cached)))
                .ranked(PreferredQuality.Best, FakePlaybackCapabilities())
                .map { it.stream.name },
        )
    }

    @Test
    fun `details are described only once loaded`() {
        assertEquals(emptyList<Any>(), SearchDetails.NotConfigured.described)
        assertEquals(emptyList<Any>(), SearchDetails.Loading.described)
        assertEquals(emptyList<Any>(), SearchDetails.Failed(DomainError.Timeout).described)
        assertEquals(listOf(searchResult()), SearchDetails.Loaded(listOf(searchResult())).described)
    }
}
