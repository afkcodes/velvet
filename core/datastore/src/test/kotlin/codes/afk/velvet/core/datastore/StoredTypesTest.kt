package codes.afk.velvet.core.datastore

import org.junit.Assert.assertFalse
import org.junit.Test

/** The types written to the encrypted files hold the secrets in the clear in memory, so they must print none. */
class StoredTypesTest {
    private val url = "https://my-private-box.fake-tailnet.ts.net/stremio/fake-uuid/fake-config-token/manifest.json"
    private val server = "https://aio.fake-tailnet.ts.net"
    private val uuid = "11111111-2222-3333-4444-555555555555"
    private val password = "fake-hunter2-password"

    private fun assertNothingSecretIn(text: String) {
        listOf("my-private-box", "fake-config-token", "fake-tailnet", uuid, password).forEach {
            assertFalse("\"$text\" contains $it", text.contains(it))
        }
    }

    @Test
    fun `a stored add-on prints no url`() {
        assertNothingSecretIn(StoredAddon(url, isAiostreams = true).toString())
    }

    @Test
    fun `a stored add-on list prints no url`() {
        assertNothingSecretIn(StoredAddons(listOf(StoredAddon(url), StoredAddon(url))).toString())
    }

    @Test
    fun `a stored account prints no server, uuid or password`() {
        assertNothingSecretIn(StoredAccount(server, uuid, password).toString())
    }

    @Test
    fun `a stored account file prints no server, uuid or password`() {
        assertNothingSecretIn(StoredAccountFile(StoredAccount(server, uuid, password)).toString())
    }

    @Test
    fun `a stored TMDB token prints nothing of it`() {
        assertNothingSecretIn(StoredTmdbToken("made.up.fake-config-token").toString())
    }
}
