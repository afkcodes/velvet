package codes.afk.velvet.core.playback

import codes.afk.velvet.core.model.ClearKeyInfo
import codes.afk.velvet.core.model.PlaybackRequest
import codes.afk.velvet.core.model.ReleaseIdentity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class StorageKeysTest {
    private val dune = ReleaseIdentity("addon-1", "Dune.2021.2160p.REMUX.mkv", 61_234_567_890)

    private fun request(url: String, release: ReleaseIdentity? = dune) =
        PlaybackRequest(url = url, title = "Dune", release = release)

    @Test
    fun `the same release keeps its key when its link changes`() {
        assertEquals(
            StorageKeys.of(request("https://dl.debrid.example/d/AbC123/Dune.mkv?token=one")),
            StorageKeys.of(request("https://cdn2.debrid.example/x/ZzZ999?token=two")),
        )
    }

    @Test
    fun `another file, size, add-on or torrent is another key`() {
        val keys =
            listOf(
                    dune,
                    dune.copy(fileName = "Dune.2021.1080p.WEB.mkv"),
                    dune.copy(sizeBytes = 61_234_567_891),
                    dune.copy(addon = "addon-2"),
                    dune.copy(infoHash = "0123456789abcdef0123456789abcdef01234567"),
                )
                .map { StorageKeys.of(request("https://cdn.example/movie.mkv", it)) }

        assertEquals(keys.size, keys.toSet().size)
    }

    @Test
    fun `a bare link is its own key, without its query`() {
        val first = StorageKeys.of(request("https://cdn.example/films/dune.mkv?token=one", release = null))
        val second = StorageKeys.of(request("https://cdn.example/films/dune.mkv?token=two", release = null))
        val other = StorageKeys.of(request("https://cdn.example/films/arrival.mkv?token=one", release = null))

        assertEquals(first, second)
        assertNotEquals(first, other)
    }

    @Test
    fun `a release without a file name or a size falls back to its link`() {
        val unnamed = dune.copy(fileName = null)

        assertEquals(
            StorageKeys.of(request("https://cdn.example/dune.mkv?t=1", release = null)),
            StorageKeys.of(request("https://cdn.example/dune.mkv?t=2", release = unnamed)),
        )
    }

    @Test
    fun `a key never spells out the link or the file name`() {
        val keys =
            listOf(
                StorageKeys.of(request("https://dl.debrid.example/d/AbC123secret/Dune.mkv")),
                StorageKeys.of(request("https://dl.debrid.example/d/AbC123secret/Dune.mkv", release = null)),
            )

        keys.forEach { key ->
            assertTrue(StorageKeys.isStored(key))
            assertFalse(key.orEmpty().contains("AbC123secret"))
            assertFalse(key.orEmpty().contains("Dune"))
        }
    }

    @Test
    fun `adaptive streams and ClearKey media are not stored`() {
        assertNull(StorageKeys.of(request("https://cdn.example/live/master.m3u8")))
        assertNull(StorageKeys.of(request("https://cdn.example/film/manifest.mpd")))
        assertNull(
            StorageKeys.of(
                PlaybackRequest(
                    url = "https://cdn.example/film.mp4",
                    title = "Film",
                    clearKey = ClearKeyInfo("00112233445566778899aabbccddeeff", "00112233445566778899aabbccddeeff"),
                )
            )
        )
    }

    @Test
    fun `only keys made here are stored`() {
        assertFalse(StorageKeys.isStored(null))
        assertFalse(StorageKeys.isStored("1.2.3"))
    }
}
