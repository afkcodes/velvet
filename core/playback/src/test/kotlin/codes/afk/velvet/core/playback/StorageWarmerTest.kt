package codes.afk.velvet.core.playback

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource.HttpDataSourceException
import androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException
import androidx.media3.datasource.cache.Cache
import androidx.media3.test.utils.FakeDataSet
import androidx.media3.test.utils.FakeDataSource
import codes.afk.velvet.core.addons.releaseOf
import codes.afk.velvet.core.data.playbackRequestOf
import codes.afk.velvet.core.data.toChosen
import codes.afk.velvet.core.model.PickedSubtitles
import codes.afk.velvet.core.model.PlaybackPreferences
import codes.afk.velvet.core.model.PlaybackRequest
import codes.afk.velvet.core.model.ReleaseIdentity
import codes.afk.velvet.core.model.StartLead
import codes.afk.velvet.core.model.Subtitle
import codes.afk.velvet.core.model.TitleChoices
import codes.afk.velvet.core.testing.addon
import codes.afk.velvet.core.testing.stream
import java.net.SocketTimeoutException
import java.util.concurrent.CountDownLatch
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The warm-up reads what the player's start reads of a Matroska file whose cues come last: the header, the cues at the
 * end, and the first seconds from where the start begins, into the storage buffer under the release's key, and nothing
 * in between.
 */
@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class StorageWarmerTest {
    private val link = "https://resolver.example/resolve/film.mkv"
    private val film = MatroskaFilm.of(clusterCount = 6)
    private val logger = RecordingLogger()
    private val release = ReleaseIdentity(addon = "addon-key", fileName = "Film.2024.mkv", sizeBytes = 1_234)

    private fun request(startMs: Long = 0, url: String = link) =
        PlaybackRequest(url, "Film", startPositionMs = startMs, release = release)

    private val key = checkNotNull(StorageKeys.of(request()))

    // A data set each: Media3's fake keeps how far it read in the data set, so two readers at once can't share one.
    private fun served(vararg links: String): DataSource.Factory = DataSource.Factory {
        FakeDataSource(FakeDataSet().apply { links.forEach { newData(it).appendReadData(film.bytes) } })
    }

    private suspend fun TestScope.warmer(
        network: DataSource.Factory,
        io: CoroutineDispatcher = StandardTestDispatcher(testScheduler),
    ): Pair<StorageWarmer, MediaStorage> {
        val storage = testStorage(budget = 100_000_000, io = io)
        storage.cache()
        return StorageWarmer(storage, RedirectMemory(), logger, network) to storage
    }

    private fun Cache.holds(range: LongRange): Long = getCachedBytes(key, range.first, range.last - range.first)

    private fun LongRange.size(): Long = last - first

    @Test
    fun `from a resume point it stores the header, the cues at the end and the seconds there, nothing between`() =
        runTest {
            val (warmer, storage) = warmer(served(link))

            val warmed = warmer.warm(request(startMs = 30_000), WarmDepth.Start)

            val cache = checkNotNull(storage.cache())
            assertEquals(Warmed.Ready, warmed)
            assertEquals(film.headerEnd, cache.getCachedBytes(key, 0, film.headerEnd))
            assertEquals(film.cues.size(), cache.holds(film.cues))
            assertTrue(cache.holds(film.clusters[3]) > 0)
            listOf(1, 2, 4, 5).forEach { assertEquals("cluster $it", 0L, cache.holds(film.clusters[it])) }
        }

    @Test
    fun `from the beginning it stores the header, the cues and the first seconds`() = runTest {
        val (warmer, storage) = warmer(served(link))

        assertEquals(Warmed.Ready, warmer.warm(request(), WarmDepth.Start))

        val cache = checkNotNull(storage.cache())
        assertEquals(film.cues.size(), cache.holds(film.cues))
        assertTrue(cache.holds(film.clusters[0]) > 0)
        assertEquals(0L, cache.holds(film.clusters[1]))
    }

    @Test
    fun `on a metered network it stores the header and the cues, and no media`() = runTest {
        val (warmer, storage) = warmer(served(link))

        assertEquals(Warmed.Ready, warmer.warm(request(startMs = 30_000), WarmDepth.Index))

        val cache = checkNotNull(storage.cache())
        assertEquals(film.cues.size(), cache.holds(film.cues))
        assertEquals(0L, cache.holds(film.clusters[3]))
    }

    @Test
    fun `the warm-up and the player build the release's request in one place and land on one storage key`() = runTest {
        val (warmer, storage) = warmer(served(link))
        val release =
            releaseOf(addon("AIOStreams"), 0, stream("4K", url = link, filename = "Film.mkv", videoSize = 9), null)
        // The title page warms it with the default languages and no subtitles yet...
        val warm = playbackRequestOf(release.toChosen("tt1", "Film", PlaybackPreferences()), null, 30_000)
        // ...and the player opens it with the viewer's languages, the add-ons' subtitles, the start's lead and what the
        // viewer picked by hand in the title.
        val viewer = PlaybackPreferences(audioLanguage = "fr", subtitleLanguage = "de")
        val subtitles = mapOf("de" to listOf(Subtitle("de", "https://subs.example/de.srt", "de")))
        val picked = TitleChoices(audioLanguage = "hin", subtitles = PickedSubtitles.Off)
        val player =
            playbackRequestOf(release.toChosen("tt1", "Film", viewer), subtitles, 30_000, StartLead(1, 2, 3), picked)

        warmer.warm(checkNotNull(warm), WarmDepth.Start)

        val playerKey = checkNotNull(MediaItems.of(checkNotNull(player)).localConfiguration?.customCacheKey)
        assertEquals(StorageKeys.of(warm), playerKey)
        assertEquals(film.headerEnd, checkNotNull(storage.cache()).getCachedBytes(playerKey, 0, film.headerEnd))
    }

    @Test
    fun `a refused link marks the release refused`() = runTest {
        val (warmer, _) = warmer(DataSource.Factory { Refusing() })

        assertEquals(Warmed.Refused, warmer.warm(request(), WarmDepth.Start))
    }

    @Test
    fun `a link that answers nothing in time marks the release silent`() = runTest {
        val (warmer, _) = warmer(DataSource.Factory { Quiet() })

        assertEquals(Warmed.Silent, warmer.warm(request(), WarmDepth.Start))
    }

    @Test
    fun `media the storage buffer doesn't keep is not warmed`() = runTest {
        val (warmer, _) = warmer(served(link))

        assertEquals(
            Warmed.Skipped,
            warmer.warm(request(url = "https://cdn.example/live/master.m3u8"), WarmDepth.Start),
        )
    }

    @Test
    fun `the title page's warm-up waits while a player is open`() = runTest {
        val (warmer, storage) = warmer(served(link))
        storage.acquire()

        val warming = async { warmer.warm(request(), WarmDepth.Start) }
        runCurrent()

        assertTrue(warming.isActive)
        storage.release(null)
        assertEquals(Warmed.Ready, warming.await())
    }

    @Test
    fun `a newer warm-up stops the one under way`() = runTest {
        val gate = CountDownLatch(1)
        // Real threads: the held open blocks its own, as a slow network does.
        val (warmer, _) = warmer(Held(served(link), gate), Dispatchers.IO)

        val first = async { warmer.warm(request(), WarmDepth.Start) }
        runCurrent()
        val second = async { warmer.warm(request(startMs = 30_000), WarmDepth.Start, besidePlayer = true) }
        runCurrent()
        gate.countDown()

        assertEquals(Warmed.Stopped, first.await())
        assertEquals(Warmed.Ready, second.await())
    }

    @Test
    fun `the player preparing the media stops its warm-up, and no other`() = runTest {
        val gate = CountDownLatch(1)
        val (warmer, _) = warmer(Held(served(link), gate), Dispatchers.IO)

        val warming = async { warmer.warm(request(), WarmDepth.Start, besidePlayer = true) }
        runCurrent()
        warmer.yieldTo("velvet.release.other")
        warmer.yieldTo(key)
        gate.countDown()

        assertEquals(Warmed.Stopped, warming.await())
    }

    @Test
    fun `the title page's warm-up stops when a player opens`() = runTest {
        val gate = CountDownLatch(1)
        val (warmer, storage) = warmer(Held(served(link), gate), Dispatchers.IO)

        val warming = async { warmer.warm(request(), WarmDepth.Start) }
        runCurrent()
        storage.acquire()
        // The warm-up sees the player open while its network is still held (issue #83): opened first, the gate let a
        // fast IO thread finish the warm-up before the test's dispatcher ran what watches for the player.
        runCurrent()
        gate.countDown()

        assertEquals(Warmed.Stopped, warming.await())
    }
}

/** A link refused for good: a 404, as Media3's HTTP source reports it. */
@OptIn(UnstableApi::class)
private class Refusing : BaseDataSource(/* isNetwork= */ true) {
    override fun open(dataSpec: DataSpec): Long =
        throw InvalidResponseCodeException(404, "Not Found", null, emptyMap(), dataSpec, ByteArray(0))

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int = C.RESULT_END_OF_INPUT

    override fun getUri(): Uri? = null

    override fun close() = Unit
}

/** A link that never answers: its every open times out, as Media3's HTTP source reports it. */
@OptIn(UnstableApi::class)
private class Quiet : BaseDataSource(/* isNetwork= */ true) {
    override fun open(dataSpec: DataSpec): Long =
        throw HttpDataSourceException(
            SocketTimeoutException(),
            dataSpec,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
            HttpDataSourceException.TYPE_OPEN,
        )

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int = C.RESULT_END_OF_INPUT

    override fun getUri(): Uri? = null

    override fun close() = Unit
}

/** [network], whose every open waits for [gate] first. */
@OptIn(UnstableApi::class)
private class Held(private val network: DataSource.Factory, private val gate: CountDownLatch) : DataSource.Factory {
    override fun createDataSource(): DataSource {
        val source = network.createDataSource()
        return object : DataSource by source {
            override fun open(dataSpec: DataSpec): Long {
                gate.await()
                return source.open(dataSpec)
            }
        }
    }
}
