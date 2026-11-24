package codes.afk.velvet.core.datastore

import codes.afk.velvet.core.model.IntroTimings
import codes.afk.velvet.core.model.SkipSpan
import java.io.File
import java.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class IntroTimingsStoreTest {
    @get:Rule val folder = TemporaryFolder()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var resets = 0

    @After fun tearDown() = scope.cancel()

    private fun store(file: File = File(folder.root, "t.json")) = introTimingsStore({ file }, scope) { resets++ }

    private val at = Instant.parse("2026-11-24T10:00:00Z")
    private val both = CachedIntroTimings(IntroTimings(SkipSpan(125_200, 203_992), SkipSpan(0, null)), at)
    private val none = CachedIntroTimings(IntroTimings.None, at.plusSeconds(5))

    @Test
    fun `a new store holds nothing`() = runTest {
        assertEquals(emptyMap<String, CachedIntroTimings>(), store().entries.first())
    }

    @Test
    fun `answers round trip through the file in order, a part nobody timed staying absent`() = runTest {
        val file = File(folder.root, "t.json")
        val writing = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        introTimingsStore({ file }, writing) {}.update { mapOf("tt1:1:1" to both, "tt1:1:2" to none) }
        writing.coroutineContext.job.cancelAndJoin()

        val read = store(file).entries.first()

        assertEquals(listOf("tt1:1:1", "tt1:1:2"), read.keys.toList())
        assertEquals(both, read.getValue("tt1:1:1"))
        assertEquals(none, read.getValue("tt1:1:2"))
    }

    @Test
    fun `a file that cannot be read starts empty and is reported`() = runTest {
        val file = File(folder.root, "bad.json").apply { writeText("{not json") }

        assertTrue(store(file).entries.first().isEmpty())
        assertEquals(1, resets)
    }
}
