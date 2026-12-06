package codes.afk.velvet.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Test

class AddonKeyTest {
    private fun url(path: String) = checkNotNull(AddonUrl.parse("https://addon.example.net/$path/manifest.json"))

    @Test
    fun `the same url always gives the same key`() {
        assertEquals(AddonKey.of(url("stremio/fake-uuid/ZmFrZQ")), AddonKey.of(url("stremio/fake-uuid/ZmFrZQ")))
    }

    @Test
    fun `a url's key is worked out once, as every release a list shows asks for it`() {
        val url = url("stremio/fake-uuid/ZmFrZQ")

        assertSame(AddonKey.of(url).value, AddonKey.of(url).value)
    }

    @Test
    fun `different urls give different keys`() {
        assertNotEquals(AddonKey.of(url("stremio/one/cfg")), AddonKey.of(url("stremio/two/cfg")))
    }

    @Test
    fun `the key is the sha-256 of the base url in lowercase hex`() {
        // Computed independently with `shasum -a 256` over the bytes of the base URL.
        val expected = "38dad244cb8fa0a6a159fae1943411821e4a3670ecefebf1c4b96102b18fc2b6"

        assertEquals(expected, AddonKey.of(url("a")).value)
    }

    @Test
    fun `the key reveals nothing of the url`() {
        val key = AddonKey.of(url("stremio/fake-uuid/ZmFrZQ")).value

        assertFalse(key.contains("fake-uuid"))
        assertFalse(key.contains("addon.example.net"))
    }

    @Test
    fun `an add-on is keyed by its url`() {
        val addon = Addon(url("a"), manifest = emptyManifest(), isAiostreams = false)

        assertEquals(AddonKey.of(url("a")), addon.key)
    }

    private fun emptyManifest() =
        AddonManifest(
            id = "x",
            name = "x",
            version = "1",
            description = null,
            logo = null,
            types = emptyList(),
            resources = emptyList(),
            catalogs = emptyList(),
            behaviorHints = AddonBehaviorHints(configurable = false, configurationRequired = false),
        )
}
