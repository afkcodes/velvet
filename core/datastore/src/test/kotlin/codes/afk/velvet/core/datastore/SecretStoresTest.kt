package codes.afk.velvet.core.datastore

import app.cash.turbine.test
import codes.afk.velvet.core.model.AddonUrl
import codes.afk.velvet.core.model.AiostreamsAccount
import codes.afk.velvet.core.model.InstalledAddon
import codes.afk.velvet.core.model.TmdbToken
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeysetHandle
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.aead.PredefinedAeadParameters
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Real Tink with an in-memory keyset; the Android Keystore wrapping is verified on a device (keystoreAead). */
class SecretStoresTest {
    @get:Rule val folder = TemporaryFolder()
    private val scopes = mutableListOf<CoroutineScope>()
    private lateinit var aead: Lazy<Aead>

    private val secretHost = "my-private-box.fake-tailnet.ts.net"
    private val secretToken = "fake-config-token-9f3a"
    private val secretPassword = "fake-hunter2-password"
    private val secretUuid = "11111111-2222-3333-4444-555555555555"

    @Before
    fun setUp() {
        aead = lazyOf(newAead())
    }

    @After
    fun tearDown() {
        scopes.forEach { it.cancel() }
    }

    private fun newAead(): Aead {
        AeadConfig.register()
        val entry =
            KeysetHandle.generateEntryFromParameters(PredefinedAeadParameters.AES256_GCM).withRandomId().makePrimary()
        return KeysetHandle.newBuilder()
            .addEntry(entry)
            .build()
            .getPrimitive(RegistryConfiguration.get(), Aead::class.java)
    }

    private fun scope() = CoroutineScope(SupervisorJob() + Dispatchers.IO).also { scopes += it }

    private fun addonsFile() = File(folder.root, "installed_addons.enc")

    private fun accountFile() = File(folder.root, "aiostreams_account.enc")

    private fun addonsStore(file: File = addonsFile(), key: Lazy<Aead> = aead, scope: CoroutineScope = scope()) =
        DataStoreInstalledAddonsStore(
            encryptedDataStore(file.name, { file }, StoredAddons.serializer(), StoredAddons(), key, scope) {}
        )

    private fun accountStore(file: File = accountFile(), key: Lazy<Aead> = aead, scope: CoroutineScope = scope()) =
        DataStoreAiostreamsAccountStore(
            encryptedDataStore(file.name, { file }, StoredAccountFile.serializer(), StoredAccountFile(), key, scope) {}
        )

    private fun tokenFile() = File(folder.root, "tmdb_token.enc")

    private fun tokenStore(file: File = tokenFile(), key: Lazy<Aead> = aead, scope: CoroutineScope = scope()) =
        DataStoreTmdbTokenStore(
            encryptedDataStore(file.name, { file }, StoredTmdbToken.serializer(), StoredTmdbToken(), key, scope) {}
        )

    private fun token() = checkNotNull(TmdbToken.parse("made.upTmdb.$secretToken"))

    private fun url(name: String) = checkNotNull(AddonUrl.parse("https://$secretHost/$name/$secretToken/manifest.json"))

    private fun account() = AiostreamsAccount("https://$secretHost", secretUuid, secretPassword)

    private fun containsText(file: File, text: String): Boolean =
        String(file.readBytes(), Charsets.ISO_8859_1).contains(text)

    @Test
    fun `no add-ons are installed at first`() = runTest {
        assertEquals(emptyList<InstalledAddon>(), addonsStore().addons.first())
    }

    @Test
    fun `installed add-ons keep their order and the aiostreams flag`() = runTest {
        val store = addonsStore()
        val installed =
            listOf(InstalledAddon(url("b"), false), InstalledAddon(url("a"), true), InstalledAddon(url("c"), false))

        store.update { installed }

        assertEquals(installed, store.addons.first())
    }

    @Test
    fun `an add-on that is switched off stays off, and one that is on is on by default`() = runTest {
        val store = addonsStore()

        store.update { listOf(InstalledAddon(url("a"), false, isEnabled = false), InstalledAddon(url("b"), false)) }

        assertEquals(listOf(false, true), store.addons.first().map { it.isEnabled })
    }

    @Test
    fun `installed add-ons survive reopening the store`() = runTest {
        val first = scope()
        addonsStore(scope = first).update { listOf(InstalledAddon(url("a"), true)) }
        first.cancel()

        assertEquals(listOf(InstalledAddon(url("a"), true)), addonsStore().addons.first())
    }

    @Test
    fun `an update sees the list as the last one left it`() = runTest {
        val store = addonsStore()

        store.update { it + InstalledAddon(url("a"), false) }
        store.update { it + InstalledAddon(url("b"), false) }

        assertEquals(listOf(url("a"), url("b")), store.addons.first().map { it.url })
    }

    @Test
    fun `the list is emitted again after each update`() = runTest {
        val store = addonsStore()

        store.addons.test {
            assertEquals(emptyList<InstalledAddon>(), awaitItem())
            store.update { listOf(InstalledAddon(url("a"), false)) }
            assertEquals(1, awaitItem().size)
        }
    }

    @Test
    fun `the add-on file never contains the url or any part of it`() = runTest {
        addonsStore().update { listOf(InstalledAddon(url("a"), true)) }

        val file = addonsFile()
        assertTrue(file.length() > 0)
        listOf(secretHost, secretToken, "manifest.json", "https://", "isAiostreams").forEach {
            assertFalse("file contains $it", containsText(file, it))
        }
    }

    @Test
    fun `the account is empty at first, then stored, then forgotten`() = runTest {
        val store = accountStore()

        store.account.test {
            assertNull(awaitItem())
            store.set(account())
            assertEquals(account(), awaitItem())
            store.set(null)
            assertNull(awaitItem())
        }
    }

    @Test
    fun `the account survives reopening the store`() = runTest {
        val first = scope()
        accountStore(scope = first).set(account())
        first.cancel()

        assertEquals(account(), accountStore().account.first())
    }

    @Test
    fun `the account file never contains the server, the uuid or the password`() = runTest {
        accountStore().set(account())

        listOf(secretHost, secretUuid, secretPassword, "password", "uuid").forEach {
            assertFalse("file contains $it", containsText(accountFile(), it))
        }
    }

    @Test
    fun `the TMDB token is empty at first, then stored, then forgotten`() = runTest {
        val store = tokenStore()

        store.token.test {
            assertNull(awaitItem())
            store.set(token())
            assertEquals(token(), awaitItem())
            store.set(null)
            assertNull(awaitItem())
        }
    }

    @Test
    fun `the TMDB token survives reopening the store`() = runTest {
        val first = scope()
        tokenStore(scope = first).set(token())
        first.cancel()

        assertEquals(token(), tokenStore().token.first())
    }

    @Test
    fun `the TMDB token's file never contains the token or any part of it`() = runTest {
        tokenStore().set(token())

        listOf(secretToken, "upTmdb", "token").forEach {
            assertFalse("file contains $it", containsText(tokenFile(), it))
        }
    }

    @Test
    fun `a file written under another key reads as empty instead of failing`() = runTest {
        val first = scope()
        addonsStore(scope = first).update { listOf(InstalledAddon(url("a"), false)) }
        first.cancel()

        val store = addonsStore(key = lazyOf(newAead()))

        assertEquals(emptyList<InstalledAddon>(), store.addons.first())
        store.update { listOf(InstalledAddon(url("b"), false)) }
        assertEquals(listOf(url("b")), store.addons.first().map { it.url })
    }

    @Test
    fun `a tampered file reads as empty`() = runTest {
        val first = scope()
        addonsStore(scope = first).update { listOf(InstalledAddon(url("a"), false)) }
        first.cancel()
        val bytes = addonsFile().readBytes()
        bytes[bytes.size / 2] = (bytes[bytes.size / 2] + 1).toByte()
        addonsFile().writeBytes(bytes)

        assertEquals(emptyList<InstalledAddon>(), addonsStore().addons.first())
    }

    @Test
    fun `a file that is not ciphertext reads as empty`() = runTest {
        addonsFile().writeText("""{"addons":[{"url":"https://$secretHost/x/manifest.json"}]}""")

        assertEquals(emptyList<InstalledAddon>(), addonsStore().addons.first())
    }

    @Test
    fun `one store's file can't be passed off as another's`() = runTest {
        val first = scope()
        addonsStore(scope = first).update { listOf(InstalledAddon(url("a"), false)) }
        first.cancel()
        addonsFile().copyTo(accountFile())

        assertNull(accountStore().account.first())
    }

    @Test
    fun `the same list is encrypted differently each time`() = runTest {
        val store = addonsStore()
        val list = listOf(InstalledAddon(url("a"), false))
        store.update { list }
        val before = addonsFile().readBytes()

        store.update { emptyList() }
        store.update { list }

        assertFalse(before.contentEquals(addonsFile().readBytes()))
    }
}
