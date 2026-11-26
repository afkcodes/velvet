package codes.afk.velvet.core.playback

import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.drm.DrmSessionManager
import codes.afk.velvet.core.model.ClearKeyInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ClearKeyDrmTest {

    @Test
    fun `hex to base64url encodes a 16-byte key id`() {
        assertEquals(
            "ABEiM0RVZneImaq7zN3u_w",
            ClearKeyDrm.hexToBase64Url("00112233445566778899aabbccddeeff"),
        )
    }

    @Test
    fun `hex to base64url encodes a 16-byte key`() {
        assertEquals(
            "_-7dzLuqmYh3ZlVEMyIRAA",
            ClearKeyDrm.hexToBase64Url("ffeeddccbbaa99887766554433221100"),
        )
    }

    @Test
    fun `hex to base64url handles all zeroes`() {
        assertEquals(
            "AAAAAAAAAAAAAAAAAAAAAA",
            ClearKeyDrm.hexToBase64Url("00000000000000000000000000000000"),
        )
    }

    @Test
    fun `hex to base64url handles all ones`() {
        assertEquals(
            "_____________________w",
            ClearKeyDrm.hexToBase64Url("ffffffffffffffffffffffffffffffff"),
        )
    }

    @Test
    fun `license JSON has the W3C ClearKey format`() {
        val info =
            ClearKeyInfo(
                keyId = "00112233445566778899aabbccddeeff",
                key = "ffeeddccbbaa99887766554433221100",
            )
        val json = String(ClearKeyDrm.licenseJson(info))
        val kid = "ABEiM0RVZneImaq7zN3u_w"
        val k = "_-7dzLuqmYh3ZlVEMyIRAA"
        val expected = """{"keys":[{"kty":"oct","kid":"$kid","k":"$k"}],"type":"temporary"}"""
        assertEquals(expected, json)
    }

    @Test
    fun `license JSON is valid UTF-8 bytes`() {
        val info =
            ClearKeyInfo(
                keyId = "abcdef0123456789abcdef0123456789",
                key = "0123456789abcdef0123456789abcdef",
            )
        val bytes = ClearKeyDrm.licenseJson(info)
        val json = String(bytes, Charsets.UTF_8)
        assert(json.startsWith("{\"keys\":[")) { "Unexpected start: $json" }
        assert(json.endsWith("\"type\":\"temporary\"}")) { "Unexpected end: $json" }
    }

    @Test(expected = IllegalStateException::class)
    fun `hex to base64url rejects an odd-length string`() {
        ClearKeyDrm.hexToBase64Url("abc")
    }

    @Test
    fun `keys the license can't be made from give no DRM rather than a crash where the media is created`() {
        val provider = ClearKeyDrmProvider().apply { scope = ClearKeyInfo(keyId = "abc", key = "not hex at all") }

        val manager = provider.get(MediaItem.fromUri("https://cdn.example.net/stream.mpd"))

        assertSame(DrmSessionManager.DRM_UNSUPPORTED, manager)
    }
}
