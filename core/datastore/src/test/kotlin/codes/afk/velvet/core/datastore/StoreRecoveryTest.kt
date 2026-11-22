package codes.afk.velvet.core.datastore

import codes.afk.velvet.core.model.AiostreamsAccount
import codes.afk.velvet.core.testing.FakeLogger
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeysetHandle
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.aead.PredefinedAeadParameters
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * A store that can't read its file starts empty and says so in the log; its disk work runs on the injected dispatcher.
 */
class StoreRecoveryTest {
    @get:Rule val folder = TemporaryFolder()
    private val logger = FakeLogger()
    private val aead: Lazy<Aead> = lazyOf(newAead())

    private val secretHost = "my-private-box.fake-tailnet.ts.net"
    private val secretPassword = "fake-hunter2-password"
    private val secretUuid = "11111111-2222-3333-4444-555555555555"

    private fun newAead(): Aead {
        AeadConfig.register()
        val entry =
            KeysetHandle.generateEntryFromParameters(PredefinedAeadParameters.AES256_GCM).withRandomId().makePrimary()
        return KeysetHandle.newBuilder()
            .addEntry(entry)
            .build()
            .getPrimitive(RegistryConfiguration.get(), Aead::class.java)
    }

    private fun garbage(name: String): File =
        File(folder.root, name).also {
            it.writeText("""{"url":"https://$secretHost/x","password":"$secretPassword"}""")
        }

    private fun assertNoSecretLogged() {
        val log = logger.lines.joinToString("\n")
        listOf(secretHost, secretPassword, secretUuid).forEach { assertFalse("log contains $it", log.contains(it)) }
    }

    @Test
    fun `an unreadable add-on store is reset and logs one warning without a secret`() = runBlocking {
        val store = installedAddonsStore({ garbage("installed_addons.enc") }, aead, Dispatchers.IO, logger)

        assertEquals(emptyList<Any>(), store.addons.first())

        assertEquals(listOf("W/Secrets: The installed add-ons store was unreadable and was reset"), logger.lines)
        assertNoSecretLogged()
    }

    @Test
    fun `an unreadable account store is reset and logs one warning without a secret`() = runBlocking {
        val store = aiostreamsAccountStore({ garbage("aiostreams_account.enc") }, aead, Dispatchers.IO, logger)

        assertNull(store.account.first())

        assertEquals(listOf("W/Secrets: The AIOStreams account store was unreadable and was reset"), logger.lines)
        assertNoSecretLogged()
    }

    @Test
    fun `a healthy store logs nothing`() = runBlocking {
        val store =
            aiostreamsAccountStore({ File(folder.root, "aiostreams_account.enc") }, aead, Dispatchers.IO, logger)
        store.set(AiostreamsAccount("https://$secretHost", secretUuid, secretPassword))

        assertEquals(secretUuid, store.account.first()?.uuid)

        assertEquals(emptyList<String>(), logger.lines)
    }

    @Test
    fun `disk work runs on the injected dispatcher`() = runBlocking {
        val dispatches = AtomicInteger()
        val counting =
            object : CoroutineDispatcher() {
                override fun dispatch(context: CoroutineContext, block: Runnable) {
                    dispatches.incrementAndGet()
                    Dispatchers.IO.dispatch(context, block)
                }
            }
        val store = installedAddonsStore({ File(folder.root, "installed_addons.enc") }, aead, counting, logger)

        store.update { it }
        store.addons.first()

        assertTrue("nothing ran on the injected dispatcher", dispatches.get() > 0)
    }
}
