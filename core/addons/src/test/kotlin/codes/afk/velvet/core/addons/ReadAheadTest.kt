package codes.afk.velvet.core.addons

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.SearchResult
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.model.StreamSource
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** As many threads as a television has cores. */
private const val CORES = 4

/** A dispatcher on [threads] threads of its own, as the default one on a device with that many cores. */
internal fun threadsOf(threads: Int): ExecutorCoroutineDispatcher =
    Executors.newFixedThreadPool(threads).asCoroutineDispatcher()

/** Reading an answer ahead of ranking reads it on several threads at once, each stream once. */
class ReadAheadTest {
    private val three = threeAddons(seed = 41, torrentio = 200, comet = 200, stremThru = 150)
    private val aio = aiostreamsAnswer(seed = 42, count = 120)
    private val cores = threadsOf(CORES)

    /** The threads that read, the streams read and the details each was read with. */
    private val threads = ConcurrentHashMap.newKeySet<Thread>()
    private val read = ConcurrentLinkedQueue<Pair<Stream, SearchResult?>>()

    /** No thread reads before a second one has started to: reading on one thread alone would never get past it. */
    private val second = CountDownLatch(2)

    private val reader = StreamReader { stream, detail ->
        if (threads.add(Thread.currentThread())) second.countDown()
        second.await(2, TimeUnit.SECONDS)
        readingOf(stream, detail).also { read += stream to detail }
    }

    private val List<AddonResponse<List<Stream>>>.links: List<Stream>
        get() = flatMap { (it.outcome as Outcome.Success).value }.filter { it.source is StreamSource.Url }

    @After fun closeThreads() = cores.close()

    @Test
    fun `an answer is read on more than one thread, each stream once, and ranking it then reads nothing`() {
        runBlocking { reader.readAhead(three, emptyList(), cores, parallelism = CORES) }

        assertTrue("read on ${threads.size} thread", threads.size > 1)
        assertEquals(three.links.size, read.size)
        assertEquals(three.links.toSet(), read.map { it.first }.toSet())

        rankReleases(three, emptyList(), MeasuredViewing, SdrTelevision, reader)
        summarizeQuality(three, emptyList(), captions = true, SdrTelevision, reader)
        assertEquals(three.links.size, read.size)
    }

    @Test
    fun `answers read ahead as they arrive are each read once, and details read AIOStreams' described again`() {
        val (answer, details) = aio
        val answers = listOf(answer) + three
        runBlocking {
            for (count in 1..answers.size) reader.readAhead(answers.take(count), emptyList(), cores, CORES)
        }
        assertEquals(answers.links.size, read.size)
        val before = read.size

        runBlocking { reader.readAhead(answers, details, cores, CORES) }

        val described = listOf(answer).links.filter { details.detailsOf(it) != null }
        assertEquals(described.toSet(), read.drop(before).map { it.first }.toSet())
        assertEquals(described.size, read.size - before)
        rankReleases(answers, details, MeasuredViewing, SdrTelevision, reader)
        assertEquals(before + described.size, read.size)
    }

    @Test
    fun `answers read ahead on four threads rank as answers read by ranking`() {
        val (answer, details) = aio
        val answers = listOf(answer) + three
        runBlocking { reader.readAhead(answers, details, cores, CORES) }

        assertEquals(
            rankReleases(answers, details, MeasuredViewing, SdrTelevision),
            rankReleases(answers, details, MeasuredViewing, SdrTelevision, reader),
        )
    }
}
