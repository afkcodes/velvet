package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** The process's storage buffer: its budget, what Settings reads of it, and Clear. */
@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class MediaStorageTest {
    private val budget = MutableStateFlow(2_000_000_000L)

    private fun TestScope.storage() =
        MediaStorage(
            RuntimeEnvironment.getApplication(),
            { budget },
            StandardTestDispatcher(testScheduler),
            RecordingLogger(),
        )

    /** Stores the whole test file through the player's reads, as playing it would. */
    private fun store(storage: MediaStorage) {
        StorageReads(FakeNetwork(FIRST_LINK), storage, ReadCursor(), TEST_PLAN).createDataSource().apply {
            open(fileSpec())
            readToEnd()
            close()
        }
    }

    @Test
    fun `it opens at the viewer's budget`() = runTest {
        val storage = storage()

        assertNotNull(storage.cache())
        assertEquals(2_000_000_000L, storage.budgetBytes)
    }

    @Test
    fun `Settings reads how much it holds, and Clear empties it`() = runTest {
        val storage = storage()
        storage.cache()
        store(storage)

        storage.refresh()
        assertEquals(testFile.size.toLong(), storage.state.value.usedBytes)

        storage.clear()
        assertEquals(0L, storage.state.value.usedBytes)
    }

    @Test
    fun `a file dropped is gone with its length, so opening it again asks its link anew`() = runTest {
        val storage = storage()
        val cache = checkNotNull(storage.cache())
        store(storage)

        storage.drop(TEST_KEY, running = null)
        advanceUntilIdle()

        assertEquals(0L, cache.held())
        val network = FakeNetwork(FIRST_LINK)
        StorageReads(network, storage, ReadCursor(), TEST_PLAN).createDataSource().apply {
            open(fileSpec())
            close()
        }
        assertEquals(listOf(0L to C.LENGTH_UNSET.toLong()), network.requests())
    }

    @Test
    fun `Clear does nothing while a player is open`() = runTest {
        val storage = storage()
        storage.cache()
        store(storage)

        storage.acquire()
        storage.clear()

        assertTrue(storage.state.value.inUse)
        assertEquals(testFile.size.toLong(), storage.state.value.usedBytes)
    }

    @Test
    fun `a new budget applies at once while no player is open, and after the last one closes otherwise`() = runTest {
        val storage = storage()
        storage.cache()
        storage.acquire()

        budget.value = 1_000_000_000L
        advanceUntilIdle()
        assertEquals(2_000_000_000L, storage.budgetBytes)

        storage.release(running = null)
        advanceUntilIdle()
        assertFalse(storage.state.value.inUse)
        assertEquals(1_000_000_000L, storage.budgetBytes)

        budget.value = 4_000_000_000L
        advanceUntilIdle()
        assertEquals(4_000_000_000L, storage.budgetBytes)
    }

    @Test
    fun `a player holds the storage buffer from when it opens until it is released`() = runTest {
        val storage = storage()
        val controller =
            createPlayerController(
                RuntimeEnvironment.getApplication(),
                backgroundScope,
                RecordingLogger(),
                StorageFill(storage, oneConnection()),
            )
        assertTrue(storage.state.value.inUse)

        controller.release()
        advanceUntilIdle()

        assertFalse(storage.state.value.inUse)
    }
}
