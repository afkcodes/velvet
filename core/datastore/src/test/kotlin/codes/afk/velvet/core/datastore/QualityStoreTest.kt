package codes.afk.velvet.core.datastore

import codes.afk.velvet.core.model.AudioFormat
import codes.afk.velvet.core.model.DynamicRange
import codes.afk.velvet.core.model.QualitySummary
import codes.afk.velvet.core.model.Resolution
import java.io.File
import java.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class QualityStoreTest {
    @get:Rule val folder = TemporaryFolder()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var resets = 0

    @After fun tearDown() = scope.cancel()

    private fun store(file: File = File(folder.root, "q.json")) = qualityStore({ file }, scope) { resets++ }

    private val at = Instant.parse("2026-11-23T10:00:00Z")
    private val full =
        CachedQuality(QualitySummary(Resolution.Uhd, DynamicRange.DolbyVision, AudioFormat.Atmos, true), at)
    private val bare = CachedQuality(QualitySummary(Resolution.Hd, null, null, false), at.plusSeconds(5))

    @Test
    fun `a new store holds nothing`() = runTest {
        assertEquals(emptyMap<String, CachedQuality>(), store().entries.first())
    }

    @Test
    fun `answers round trip through the file, in order, with the absent parts absent`() = runTest {
        val file = File(folder.root, "q.json")
        val writing = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        qualityStore({ file }, writing) { resets++ }.update { mapOf("movie:tt1" to full, "series:tt2:1:1" to bare) }
        // A second store on the same file is the next launch: the first one is gone.
        writing.coroutineContext[Job]!!.cancelAndJoin()

        val read = store(file).entries.first()

        assertEquals(listOf("movie:tt1", "series:tt2:1:1"), read.keys.toList())
        assertEquals(full, read.getValue("movie:tt1"))
        assertEquals(bare, read.getValue("series:tt2:1:1"))
    }

    @Test
    fun `a value that no longer parses is an absent part, not a lost answer`() = runTest {
        val file =
            File(folder.root, "old.json").apply {
                writeText(
                    """{"videos":{"movie:tt1":{"at":1,"resolution":"Gone","dynamicRange":"HDR9","captions":true}}}"""
                )
            }

        val read = store(file).entries.first().getValue("movie:tt1")

        assertEquals(QualitySummary(null, null, null, true), read.summary)
    }

    @Test
    fun `an unreadable file starts empty and says so`() = runTest {
        val file = File(folder.root, "broken.json").apply { writeText("{ not json") }

        assertTrue(store(file).entries.first().isEmpty())
        assertTrue(resets > 0)
        assertFalse(file.readText().contains("not json"))
    }
}
