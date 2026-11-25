package codes.afk.velvet.core.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CodecStringsTest {
    @Test
    fun `HEVC names its profile, level and tier`() {
        assertEquals(CodecProfile("Main 10", "5.1"), CodecStrings.parse("hvc1.2.4.L153.B0"))
        assertEquals(CodecProfile("Main", "4", bitDepth = 8), CodecStrings.parse("hev1.1.6.L120.90"))
        assertEquals(CodecProfile("Main 10", "6.2", tier = "High"), CodecStrings.parse("hvc1.2.4.H186.B0"))
        assertEquals(CodecProfile("Range Extensions", "5.1"), CodecStrings.parse("hvc1.A4.10.L153"))
    }

    @Test
    fun `H_264 reads its profile and level from hexadecimal`() {
        assertEquals(CodecProfile("High", "4.1"), CodecStrings.parse("avc1.640029"))
        assertEquals(CodecProfile("Main", "3.1"), CodecStrings.parse("avc3.4D401F"))
        assertEquals(CodecProfile("High 10", "5"), CodecStrings.parse("avc1.6E0032"))
        assertEquals(CodecProfile("Baseline", "1b"), CodecStrings.parse("avc1.420009"))
    }

    @Test
    fun `AV1 and VP9 carry their bit depth`() {
        assertEquals(CodecProfile("Main", "5.1", bitDepth = 10), CodecStrings.parse("av01.0.13M.10"))
        assertEquals(CodecProfile("High", "4.0", tier = "High", bitDepth = 8), CodecStrings.parse("av01.1.08H.08"))
        assertEquals(CodecProfile("Profile 2", "4.1", bitDepth = 10), CodecStrings.parse("vp09.02.41.10"))
    }

    @Test
    fun `the first of several codecs is the one read`() {
        assertEquals("Main 10", CodecStrings.parse("hvc1.2.4.L153.B0, mp4a.40.2")?.profile)
    }

    @Test
    fun `anything else says nothing`() {
        assertNull(CodecStrings.parse(null))
        assertNull(CodecStrings.parse("dvhe.08.06"))
        assertNull(CodecStrings.parse("mp4a.40.2"))
        assertNull(CodecStrings.parse("hvc1"))
        assertNull(CodecStrings.parse("avc1.64"))
    }
}
