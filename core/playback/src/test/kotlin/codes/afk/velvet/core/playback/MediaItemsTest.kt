package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import codes.afk.velvet.core.model.ClearKeyInfo
import codes.afk.velvet.core.model.PlaybackRequest
import codes.afk.velvet.core.model.ReleaseIdentity
import codes.afk.velvet.core.model.StreamHints
import codes.afk.velvet.core.model.StreamSource
import codes.afk.velvet.core.model.Subtitle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class MediaItemsTest {
    private fun request(subtitles: List<Subtitle> = emptyList()) =
        PlaybackRequest(url = "https://cdn.example/movie.mkv?token=secret", title = "Dune", subtitles = subtitles)

    @Test
    fun `the item plays the request's link and carries its title`() {
        val item = MediaItems.of(request())
        assertEquals("https://cdn.example/movie.mkv?token=secret", item.localConfiguration?.uri.toString())
        assertEquals("Dune", item.mediaMetadata.title)
    }

    @Test
    fun `the link is not exposed as request metadata to media controllers`() {
        assertNull(MediaItems.of(request()).requestMetadata.mediaUri)
    }

    @Test
    fun `external subtitles become side-loaded subtitle configurations`() {
        val item =
            MediaItems.of(
                request(
                    listOf(
                        Subtitle(id = "os-1", url = "https://subs.example/a/en.srt", language = "eng"),
                        Subtitle(id = "os-2", url = "https://subs.example/b/fr.vtt", language = "fr"),
                    )
                )
            )
        val configs = item.localConfiguration!!.subtitleConfigurations
        assertEquals(2, configs.size)
        assertEquals("https://subs.example/a/en.srt", configs[0].uri.toString())
        assertEquals("os-1", configs[0].id)
        assertEquals(MimeTypes.APPLICATION_SUBRIP, configs[0].mimeType)
        assertEquals("eng", configs[0].language)
        assertEquals(MimeTypes.TEXT_VTT, configs[1].mimeType)
        assertEquals("fra", configs[1].language)
    }

    @Test
    fun `an external subtitle is never selected by the engine on its own`() {
        val subtitle = Subtitle("os-1", "https://subs.example/a.srt", "eng")
        val config = MediaItems.of(request(listOf(subtitle))).localConfiguration!!.subtitleConfigurations.single()
        assertEquals(0, config.selectionFlags)
        assertFalse(config.label != null)
    }

    @Test
    fun `no subtitles means no subtitle configurations`() {
        assertTrue(MediaItems.of(request()).localConfiguration!!.subtitleConfigurations.isEmpty())
    }

    @Test
    fun `the subtitle format comes from the file extension`() {
        assertEquals(MimeTypes.APPLICATION_SUBRIP, MediaItems.subtitleMimeType("https://s.example/a.srt"))
        assertEquals(MimeTypes.APPLICATION_SUBRIP, MediaItems.subtitleMimeType("https://s.example/A.SRT"))
        assertEquals(MimeTypes.TEXT_VTT, MediaItems.subtitleMimeType("https://s.example/a.vtt"))
        assertEquals(MimeTypes.TEXT_SSA, MediaItems.subtitleMimeType("https://s.example/a.ass"))
        assertEquals(MimeTypes.TEXT_SSA, MediaItems.subtitleMimeType("https://s.example/a.ssa"))
        assertEquals(MimeTypes.APPLICATION_TTML, MediaItems.subtitleMimeType("https://s.example/a.ttml"))
        assertEquals(MimeTypes.APPLICATION_TTML, MediaItems.subtitleMimeType("https://s.example/a.dfxp"))
    }

    @Test
    fun `a query string or fragment does not hide the extension`() {
        assertEquals(MimeTypes.TEXT_VTT, MediaItems.subtitleMimeType("https://s.example/a.vtt?lang=en&x=.srt"))
        assertEquals(MimeTypes.TEXT_VTT, MediaItems.subtitleMimeType("https://s.example/a.vtt#t=1"))
    }

    @Test
    fun `an unknown format is read as SubRip, the format add-ons serve`() {
        assertEquals(MimeTypes.APPLICATION_SUBRIP, MediaItems.subtitleMimeType("https://s.example/subtitle/12345"))
        assertEquals(MimeTypes.APPLICATION_SUBRIP, MediaItems.subtitleMimeType("https://s.example/a.sub"))
    }

    @Test
    fun `a request built from add-on hints carries the request headers and no response headers`() {
        val hints =
            StreamHints(
                bingeGroup = null,
                filename = null,
                videoSize = null,
                videoHash = null,
                requestHeaders = mapOf("Authorization" to "Bearer secret"),
                responseHeaders = mapOf("X-Other" to "1"),
                countryWhitelist = emptyList(),
            )
        val request = PlaybackRequest.of(StreamSource.Url("https://cdn.example/a.mkv"), hints, "Dune")
        assertEquals(mapOf("Authorization" to "Bearer secret"), request.requestHeaders)
        assertFalse(request.toString().contains("secret"))
        assertFalse(request.toString().contains("cdn.example"))
    }

    @Test
    fun `a file's item carries the key the storage buffer keeps it under, and a stream's none`() {
        val release = ReleaseIdentity("addon-1", "Dune.mkv", 1_000)
        val file = PlaybackRequest(url = "https://cdn.example/d/abc?token=secret", title = "Dune", release = release)
        val stream = PlaybackRequest(url = "https://cdn.example/live/master.m3u8", title = "Live")

        assertEquals(StorageKeys.of(file), MediaItems.of(file).localConfiguration?.customCacheKey)
        assertNull(MediaItems.of(stream).localConfiguration?.customCacheKey)
    }

    @Test
    fun `the request says whether it names its release, never the file name`() {
        val request =
            PlaybackRequest(
                url = "https://cdn.example/a.mkv",
                title = "Dune",
                release = ReleaseIdentity("addon-1", "Dune.Secret.Name.mkv", 1_000),
            )
        assertTrue(request.toString().contains("release=true"))
        assertFalse(request.toString().contains("Secret"))
        assertFalse(request.release.toString().contains("Secret"))
    }

    @Test
    fun `the item has no media id derived from the link`() {
        assertEquals(MediaItem.DEFAULT_MEDIA_ID, MediaItems.of(request()).mediaId)
    }

    @Test
    fun `a request without ClearKey has no DRM configuration`() {
        assertNull(MediaItems.of(request()).localConfiguration?.drmConfiguration)
    }

    @Test
    fun `a request with ClearKey sets ClearKey DRM on the item`() {
        val clearKeyRequest =
            PlaybackRequest(
                url = "https://cdn.example/stream.mpd",
                title = "Test",
                clearKey = ClearKeyInfo("00112233445566778899aabbccddeeff", "ffeeddccbbaa99887766554433221100"),
            )
        val drm = MediaItems.of(clearKeyRequest).localConfiguration?.drmConfiguration
        assertNotNull(drm)
        assertEquals(C.CLEARKEY_UUID, drm!!.scheme)
    }
}
