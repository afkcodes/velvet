package codes.afk.velvet.core.datastore

import android.content.Context
import android.content.ContextWrapper
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.testing.FakeLogger
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Hilt provides the stores on the main thread, at start-up, so providing one must touch no file and open no keystore:
 * the disk is first reached when something reads or writes the store, on its own IO scope.
 */
@RunWith(RobolectricTestRunner::class)
class DatastoreModuleTest {
    private val filesAsked = AtomicInteger()

    /** A context that counts how often anyone asks where the app's files are. */
    private val context: Context =
        object : ContextWrapper(ApplicationProvider.getApplicationContext()) {
            override fun getApplicationContext(): Context = this

            override fun getFilesDir(): File {
                filesAsked.incrementAndGet()
                return super.getFilesDir()
            }
        }

    @Test
    fun `providing the stores touches no file`() {
        val key = DatastoreModule.secretsKey(context)
        DatastoreModule.installedAddonsStore(context, key, Dispatchers.IO, FakeLogger())
        DatastoreModule.aiostreamsAccountStore(context, key, Dispatchers.IO, FakeLogger())
        DatastoreModule.tmdbTokenStore(context, key, Dispatchers.IO, FakeLogger())

        assertEquals("a file was located while injecting", 0, filesAsked.get())
    }

    @Test
    fun `the file is located when the store is first used, and the store works`() = runBlocking {
        val store =
            DatastoreModule.installedAddonsStore(
                context,
                DatastoreModule.secretsKey(context),
                Dispatchers.IO,
                FakeLogger(),
            )

        assertTrue(store.addons.first().isEmpty())

        assertTrue("the file was never located", filesAsked.get() > 0)
    }
}
