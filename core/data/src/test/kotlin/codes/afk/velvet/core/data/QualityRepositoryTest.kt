package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.AddonResponse
import codes.afk.velvet.core.addons.AddonResponses
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.AudioFormat
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.DynamicRange
import codes.afk.velvet.core.model.QualitySummary
import codes.afk.velvet.core.model.Resolution
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.model.StreamSource
import codes.afk.velvet.core.model.Subtitle
import codes.afk.velvet.core.testing.FakeStreamRepository
import codes.afk.velvet.core.testing.FakeSubtitleRepository
import codes.afk.velvet.core.testing.addon
import codes.afk.velvet.core.testing.searchResult
import codes.afk.velvet.core.testing.stream
import codes.afk.velvet.core.testing.subtitle
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class) // runCurrent and advanceTimeBy: virtual time, no sleeps
class QualityRepositoryTest {
    private val streams = FakeStreamRepository()
    private val subtitles = FakeSubtitleRepository()
    private val aiostreams = addon("AIOStreams", isAiostreams = true)
    private val torrentio = addon("Torrentio")

    private fun TestScope.repository(subtitleSource: SubtitleRepository = subtitles) =
        DefaultQualityRepository(streams, subtitleSource, StandardTestDispatcher(testScheduler))

    private fun ok(addon: Addon, vararg releases: Stream) = AddonResponse(addon, Outcome.Success(releases.toList()))

    private fun results(
        vararg answered: AddonResponse<List<Stream>>,
        pending: List<Addon> = emptyList(),
        details: SearchDetails = SearchDetails.NotConfigured,
    ) = StreamResults(AddonResponses(answered.toList(), pending), details)

    private fun subtitled(vararg languages: String) {
        subtitles.outcome = Outcome.Success(languages.associateWith { listOf(subtitle(it)) })
    }

    /** A stream answer that waits for [gate] before it says anything. */
    private fun respondAfter(gate: CompletableDeferred<Unit>, videoId: String, answer: StreamResults) =
        streams.respond(
            videoId,
            flow {
                gate.await()
                emit(answer)
            },
        )

    @Test
    fun `sums up every add-on's releases once all have answered, with captions when a subtitle exists`() = runTest {
        val first = results(ok(aiostreams, stream("[TB+] AIOStreams 4K\nTrueHD Atmos")), pending = listOf(torrentio))
        val all =
            results(
                ok(aiostreams, stream("[TB+] AIOStreams 4K\nTrueHD Atmos")),
                ok(torrentio, stream("Torrentio\n1080p DV | HDR")),
            )
        streams.respond("tt1", first, all)
        subtitled("eng")

        val summary = repository().quality(ContentType.Movie, "tt1")

        assertEquals(
            QualitySummary(Resolution.Uhd, DynamicRange.DolbyVision, AudioFormat.Atmos, captions = true),
            summary,
        )
        assertEquals(listOf(ContentType.Movie to "tt1"), streams.requests)
        assertEquals(listOf("tt1"), subtitles.requests)
    }

    @Test
    fun `AIOStreams' releases are described by the Search API's details`() = runTest {
        val link = "https://aio.example.net/api/v1/proxy/fake-token/a.mkv"
        val details = searchResult().copy(source = StreamSource.Url(link), visualTags = listOf("HDR10+"))
        streams.respond(
            "tt1",
            results(
                ok(aiostreams, stream("[TB+] AIOStreams", url = link)),
                details = SearchDetails.Loaded(listOf(details)),
            ),
        )

        val summary = repository().quality(ContentType.Movie, "tt1")

        assertEquals(Resolution.Uhd, summary?.resolution)
        assertEquals(DynamicRange.Hdr10Plus, summary?.dynamicRange)
    }

    @Test
    fun `no captions when no add-on has a subtitle, or the subtitles failed`() = runTest {
        streams.respond("tt1", results(ok(torrentio, stream("1080p"))))
        streams.respond("tt2", results(ok(torrentio, stream("1080p"))))
        val repository = repository()

        subtitles.outcome = Outcome.Success(mapOf("eng" to emptyList<Subtitle>()))
        assertEquals(false, repository.quality(ContentType.Movie, "tt1")?.captions)
        subtitles.outcome = Outcome.Failure(DomainError.Timeout)
        assertEquals(false, repository.quality(ContentType.Movie, "tt2")?.captions)
    }

    @Test
    fun `nothing playable is null`() = runTest {
        val torrent = stream("4k DV").copy(source = StreamSource.Torrent("a".repeat(40), null, emptyList()))
        streams.respond(
            "tt1",
            results(ok(aiostreams, torrent), AddonResponse(torrentio, Outcome.Failure(DomainError.Network))),
        )
        subtitled("eng")
        val repository = repository()

        assertNull(repository.quality(ContentType.Movie, "tt1"))
        assertNull(repository.quality(ContentType.Movie, "unknown"))
    }

    @Test
    fun `an answer is kept, so a video is asked about once`() = runTest {
        streams.respond("tt1", results(ok(torrentio, stream("2160p"))))
        val repository = repository()

        val first = repository.quality(ContentType.Movie, "tt1")
        val second = repository.quality(ContentType.Movie, "tt1")

        assertEquals(first, second)
        assertEquals(1, streams.requests.size)
        assertEquals(1, subtitles.requests.size)
    }

    @Test
    fun `the same id is a different video for a different type`() = runTest {
        streams.respond("tt1", results(ok(torrentio, stream("2160p"))))
        val repository = repository()

        repository.quality(ContentType.Movie, "tt1")
        repository.quality(ContentType.Series, "tt1")

        assertEquals(listOf(ContentType.Movie to "tt1", ContentType.Series to "tt1"), streams.requests)
    }

    @Test
    fun `null is not kept, so a video nobody answered for is asked about again`() = runTest {
        val repository = repository()

        repository.quality(ContentType.Movie, "tt1")
        repository.quality(ContentType.Movie, "tt1")

        assertEquals(2, streams.requests.size)
    }

    @Test
    fun `only the last few dozen answers are kept`() = runTest {
        repeat(QUALITY_CACHE_SIZE + 1) { streams.respond("tt$it", results(ok(torrentio, stream("1080p")))) }
        val repository = repository()

        repeat(QUALITY_CACHE_SIZE + 1) { repository.quality(ContentType.Movie, "tt$it") }
        repository.quality(ContentType.Movie, "tt$QUALITY_CACHE_SIZE")
        repository.quality(ContentType.Movie, "tt0")

        assertEquals(QUALITY_CACHE_SIZE + 2, streams.requests.size)
        assertEquals(ContentType.Movie to "tt0", streams.requests.last())
    }

    @Test
    fun `callers asking about the same video at once share one request`() = runTest {
        val gate = CompletableDeferred<Unit>()
        respondAfter(gate, "tt1", results(ok(torrentio, stream("2160p"))))
        val repository = repository()

        val first = async { repository.quality(ContentType.Movie, "tt1") }
        val second = async { repository.quality(ContentType.Movie, "tt1") }
        runCurrent()
        gate.complete(Unit)

        assertEquals(Resolution.Uhd, first.await()?.resolution)
        assertEquals(Resolution.Uhd, second.await()?.resolution)
        assertEquals(1, streams.requests.size)
    }

    @Test
    fun `when the caller asking is cancelled, the one waiting asks again`() = runTest {
        val gate = CompletableDeferred<Unit>()
        respondAfter(gate, "tt1", results(ok(torrentio, stream("1080p"))))
        val repository = repository()

        val first = async { repository.quality(ContentType.Movie, "tt1") }
        val second = async { repository.quality(ContentType.Movie, "tt1") }
        runCurrent()
        first.cancel()
        runCurrent()
        gate.complete(Unit)

        assertEquals(Resolution.FullHd, second.await()?.resolution)
        assertTrue(first.isCancelled)
        assertEquals(2, streams.requests.size)
    }

    @Test
    fun `waits at most twenty seconds, then sums up what has arrived`() = runTest {
        streams.respond(
            "tt1",
            flow {
                emit(results(ok(aiostreams, stream("[TB+] AIOStreams 4K")), pending = listOf(torrentio)))
                awaitCancellation()
            },
        )
        val silent =
            object : SubtitleRepository {
                override suspend fun subtitles(
                    type: ContentType,
                    videoId: String,
                    extras: Map<String, String>,
                ): Outcome<Map<String, List<Subtitle>>> = awaitCancellation()
            }
        val repository = repository(silent)

        val answer = async { repository.quality(ContentType.Movie, "tt1") }
        advanceTimeBy(QUALITY_MAX_WAIT.inWholeMilliseconds - 1)
        assertFalse(answer.isCompleted)
        advanceTimeBy(2)

        assertEquals(QualitySummary(Resolution.Uhd, null, null, captions = false), answer.await())
    }
}
