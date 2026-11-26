package codes.afk.velvet.core.playback

import codes.afk.velvet.core.model.ClearKeyInfo
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ClearKeyDrmTest {

    @Test
    fun `hex to base64url encodes a 16-byte key id`() {
        assertEquals(
            "aaWqg1oGHOZKYw0QRnJ-QA",
            ClearKeyDrm.hexToBase64Url("69a5aa835a061ce64a630d1046727e40"),
        )
    }

    @Test
    fun `hex to base64url encodes a 16-byte key`() {
        assertEquals(
            "0C_qyKmZvQa_QFm_M0EXSQ",
            ClearKeyDrm.hexToBase64Url("d02feac8a999bd06bf4059bf33411749"),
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
                keyId = "69a5aa835a061ce64a630d1046727e40",
                key = "d02feac8a999bd06bf4059bf33411749",
            )
        val json = String(ClearKeyDrm.licenseJson(info))
        val kid = "aaWqg1oGHOZKYw0QRnJ-QA"
        val k = "0C_qyKmZvQa_QFm_M0EXSQ"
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
}
