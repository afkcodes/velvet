package codes.afk.velvet.core.playback

import android.media.AudioFormat
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.ColorInfo
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class DiagnosticsMappingTest {
    private fun pq() =
        ColorInfo.Builder()
            .setColorSpace(C.COLOR_SPACE_BT2020)
            .setColorTransfer(C.COLOR_TRANSFER_ST2084)
            .setColorRange(C.COLOR_RANGE_LIMITED)
            .build()

    private fun hlg() = pq().buildUpon().setColorTransfer(C.COLOR_TRANSFER_HLG).build()

    private fun video(
        mime: String,
        codecs: String? = null,
        colorInfo: ColorInfo? = null,
        frameRate: Float = 23.976f,
        bitrate: Int = Format.NO_VALUE,
    ) =
        DiagnosticsMapping.video(
            Format.Builder()
                .setSampleMimeType(mime)
                .setCodecs(codecs)
                .setColorInfo(colorInfo)
                .setWidth(3840)
                .setHeight(2160)
                .setFrameRate(frameRate)
                .setAverageBitrate(bitrate)
                .build(),
            decoderName = "c2.test.decoder",
        )

    @Test
    fun `plain HEVC is reported with size, rate and decoder`() {
        val result = video(MimeTypes.VIDEO_H265)
        assertEquals("HEVC", result.codec)
        assertEquals(3840, result.widthPx)
        assertEquals(2160, result.heightPx)
        assertEquals(23.976f, result.frameRate)
        assertEquals("c2.test.decoder", result.decoderName)
        assertNull(result.hdr)
        assertNull(result.dolbyVisionProfile)
    }

    @Test
    fun `video codecs have readable names`() {
        assertEquals("H.264", video(MimeTypes.VIDEO_H264).codec)
        assertEquals("AV1", video(MimeTypes.VIDEO_AV1).codec)
        assertEquals("VP9", video(MimeTypes.VIDEO_VP9).codec)
        assertEquals("MPEG-2", video(MimeTypes.VIDEO_MPEG2).codec)
        assertEquals("VC-1", video(MimeTypes.VIDEO_VC1).codec)
    }

    @Test
    fun `PQ transfer is HDR10 and HLG transfer is HLG`() {
        assertEquals(HdrFormat.HDR10, video(MimeTypes.VIDEO_H265, colorInfo = pq()).hdr)
        assertEquals(HdrFormat.HLG, video(MimeTypes.VIDEO_H265, colorInfo = hlg()).hdr)
    }

    @Test
    fun `Dolby Vision profile 8 on an HDR10 base layer is 8_1 over HEVC`() {
        val result = video(MimeTypes.VIDEO_DOLBY_VISION, codecs = "dvhe.08.06", colorInfo = pq())
        assertEquals(HdrFormat.DOLBY_VISION, result.hdr)
        assertEquals("8.1", result.dolbyVisionProfile)
        assertEquals("HEVC", result.codec)
    }

    @Test
    fun `Dolby Vision profile 8 on an HLG base layer is 8_4`() {
        assertEquals(
            "8.4",
            video(MimeTypes.VIDEO_DOLBY_VISION, codecs = "dvhe.08.09", colorInfo = hlg()).dolbyVisionProfile,
        )
    }

    @Test
    fun `Dolby Vision profile 8 without base layer information is just 8`() {
        assertEquals("8", video(MimeTypes.VIDEO_DOLBY_VISION, codecs = "dvhe.08.06").dolbyVisionProfile)
    }

    @Test
    fun `Dolby Vision profiles 5 and 7 and the AVC and AV1 wrappers`() {
        assertEquals("5", video(MimeTypes.VIDEO_DOLBY_VISION, codecs = "dvhe.05.07").dolbyVisionProfile)
        assertEquals("7", video(MimeTypes.VIDEO_DOLBY_VISION, codecs = "dvh1.07.06").dolbyVisionProfile)
        val avc = video(MimeTypes.VIDEO_DOLBY_VISION, codecs = "dvav.09.04")
        assertEquals("9", avc.dolbyVisionProfile)
        assertEquals("H.264", avc.codec)
        val av1 = video(MimeTypes.VIDEO_DOLBY_VISION, codecs = "dav1.10.06")
        assertEquals("10", av1.dolbyVisionProfile)
        assertEquals("AV1", av1.codec)
    }

    @Test
    fun `a Dolby Vision stream whose codec string is missing still reports Dolby Vision`() {
        val result = video(MimeTypes.VIDEO_DOLBY_VISION)
        assertEquals(HdrFormat.DOLBY_VISION, result.hdr)
        assertNull(result.dolbyVisionProfile)
        assertEquals("Dolby Vision", result.codec)
    }

    @Test
    fun `an unknown frame rate and bitrate are null`() {
        val result = video(MimeTypes.VIDEO_H265, frameRate = Format.NO_VALUE.toFloat())
        assertNull(result.frameRate)
        assertEquals(TrackBitrate(), result.bitrate)
        assertEquals(60_000_000, video(MimeTypes.VIDEO_H265, bitrate = 60_000_000).bitrate.declaredAverageBps)
    }

    @Test
    fun `the declared average and peak are each reported when the container gives them`() {
        val format = Format.Builder().setAverageBitrate(24_000_000).setPeakBitrate(40_000_000).build()

        assertEquals(TrackBitrate(24_000_000, 40_000_000), DiagnosticsMapping.declaredBitrate(format))
        assertEquals(
            TrackBitrate(declaredPeakBps = 640_000),
            DiagnosticsMapping.declaredBitrate(Format.Builder().setPeakBitrate(640_000).build()),
        )
    }

    @Test
    fun `the video's details come with it, from its codec string and colour`() {
        val result = video(MimeTypes.VIDEO_H265, codecs = "hvc1.2.4.L153.B0", colorInfo = pq())

        assertEquals("hvc1.2.4.L153.B0", result.details.codecString)
        assertEquals("Main 10", result.details.profile)
        assertEquals("5.1", result.details.level)
        assertEquals(VideoColour("BT.2020", "PQ", "Limited"), result.details.colour)
    }

    private fun audio(
        mime: String,
        channels: Int,
        output: Int?,
        decoder: String? = null,
        mask: Int? = null,
        device: Int? = null,
    ) =
        DiagnosticsMapping.audio(
            Format.Builder().setSampleMimeType(mime).setChannelCount(channels).setSampleRate(48_000).build(),
            output,
            decoder,
            mask,
            device,
        )

    @Test
    fun `decoded sound reaches the device with no more channels than it takes`() {
        fun surroundOn(device: Int?) =
            audio(MimeTypes.AUDIO_AC3, 6, C.ENCODING_PCM_16BIT, mask = AudioFormat.CHANNEL_OUT_5POINT1, device = device)

        assertEquals(2, surroundOn(device = 2).outputChannels)
        assertEquals(6, surroundOn(device = 8).outputChannels)
        assertEquals(6, surroundOn(device = null).outputChannels)
    }

    @Test
    fun `the stats say who mixed the sound down, Velvet before the output or the system after it`() {
        val byVelvet =
            DiagnosticsMapping.audio(
                Format.Builder().setSampleMimeType(MimeTypes.AUDIO_AAC).setChannelCount(6).build(),
                C.ENCODING_PCM_FLOAT,
                "c2.android.aac.decoder",
                AudioFormat.CHANNEL_OUT_STEREO,
                deviceChannels = 2,
                mixedByVelvet = true,
            )
        val bySystem =
            audio(MimeTypes.AUDIO_AAC, 6, C.ENCODING_PCM_16BIT, mask = AudioFormat.CHANNEL_OUT_5POINT1, device = 2)
        val whole =
            audio(MimeTypes.AUDIO_AAC, 6, C.ENCODING_PCM_16BIT, mask = AudioFormat.CHANNEL_OUT_5POINT1, device = 8)

        assertEquals(Downmixer.VELVET, byVelvet.mixedDownBy)
        assertEquals(2, byVelvet.outputChannels)
        assertEquals(Downmixer.SYSTEM, bySystem.mixedDownBy)
        assertNull(whole.mixedDownBy)
    }

    @Test
    fun `the stream's codec is named as engineers name it`() {
        assertEquals("AC-3", audio(MimeTypes.AUDIO_AC3, 6, null).codec)
        assertEquals("E-AC-3", audio(MimeTypes.AUDIO_E_AC3, 6, null).codec)
        assertEquals("TrueHD", audio(MimeTypes.AUDIO_TRUEHD, 8, null).codec)
        assertEquals("DTS-HD", audio(MimeTypes.AUDIO_DTS_HD, 8, null).codec)
        assertEquals("AAC", audio(MimeTypes.AUDIO_AAC, 2, null).codec)
    }

    @Test
    fun `FFmpeg is told apart from the device's decoders by the name Media3 gives it`() {
        val ffmpeg = audio(MimeTypes.AUDIO_E_AC3, 6, C.ENCODING_PCM_16BIT, decoder = "ffmpegLavc60.31.102-eac3")
        val device = audio(MimeTypes.AUDIO_AAC, 2, C.ENCODING_PCM_16BIT, decoder = "c2.android.aac.decoder")

        assertTrue(ffmpeg.isFfmpeg)
        assertFalse(device.isFfmpeg)
        assertFalse(audio(MimeTypes.AUDIO_E_AC3, 6, C.ENCODING_E_AC3).isFfmpeg)
    }

    @Test
    fun `decoded sound counts the output's channels, passed-through sound has none to count`() {
        val decoded = audio(MimeTypes.AUDIO_E_AC3, 6, C.ENCODING_PCM_16BIT, mask = AudioFormat.CHANNEL_OUT_5POINT1)
        val stereo = audio(MimeTypes.AUDIO_AAC, 2, C.ENCODING_PCM_FLOAT, mask = AudioFormat.CHANNEL_OUT_STEREO)
        val passthrough = audio(MimeTypes.AUDIO_E_AC3, 6, C.ENCODING_E_AC3, mask = AudioFormat.CHANNEL_OUT_5POINT1)

        assertEquals(6, decoded.outputChannels)
        assertEquals(2, stereo.outputChannels)
        assertNull(passthrough.outputChannels)
        assertNull(audio(MimeTypes.AUDIO_AAC, 2, null).outputChannels)
    }

    @Test
    fun `a bitstream output encoding is passthrough`() {
        val result = audio(MimeTypes.AUDIO_E_AC3_JOC, 6, C.ENCODING_E_AC3_JOC)
        assertTrue(result.isPassthrough)
        assertEquals("E-AC-3 JOC", result.outputEncoding)
        assertEquals("E-AC-3 JOC", result.codec)
        assertEquals(6, result.channels)
        assertEquals(48_000, result.sampleRateHz)
        assertNull(result.decoderName)
    }

    @Test
    fun `every passthrough encoding has a name`() {
        assertEquals("AC-3", audio(MimeTypes.AUDIO_AC3, 6, C.ENCODING_AC3).outputEncoding)
        assertEquals("E-AC-3", audio(MimeTypes.AUDIO_E_AC3, 6, C.ENCODING_E_AC3).outputEncoding)
        assertEquals("TrueHD", audio(MimeTypes.AUDIO_TRUEHD, 8, C.ENCODING_DOLBY_TRUEHD).outputEncoding)
        assertEquals("DTS", audio(MimeTypes.AUDIO_DTS, 6, C.ENCODING_DTS).outputEncoding)
        assertEquals("DTS-HD", audio(MimeTypes.AUDIO_DTS_HD, 8, C.ENCODING_DTS_HD).outputEncoding)
        assertEquals("DTS:X", audio(MimeTypes.AUDIO_DTS_UHD_P2, 8, C.ENCODING_DTS_UHD_P2).outputEncoding)
    }

    @Test
    fun `PCM output is decoded, not passed through`() {
        val result = audio(MimeTypes.AUDIO_AC3, 6, C.ENCODING_PCM_16BIT, decoder = "c2.android.ac3.decoder")
        assertFalse(result.isPassthrough)
        assertEquals("PCM 16-bit", result.outputEncoding)
        assertEquals("c2.android.ac3.decoder", result.decoderName)
        assertEquals("PCM float", audio(MimeTypes.AUDIO_AAC, 2, C.ENCODING_PCM_FLOAT).outputEncoding)
    }

    @Test
    fun `before the output opens there is no output encoding and nothing is passed through`() {
        val result = audio(MimeTypes.AUDIO_AC3, 6, null)
        assertFalse(result.isPassthrough)
        assertNull(result.outputEncoding)
    }

    private fun dolbyVisionOn(decoder: String?, dolbyVisionDecoders: Set<String>) =
        DiagnosticsMapping.video(
            Format.Builder().setSampleMimeType(MimeTypes.VIDEO_DOLBY_VISION).setCodecs("dvhe.07.06").build(),
            decoder,
            dolbyVisionDecoders,
        )

    @Test
    fun `a Dolby Vision stream on a decoder that is not a Dolby Vision one plays its base layer`() {
        val result = dolbyVisionOn("c2.qti.hevc.decoder", setOf("c2.dolby.decoder.hevc"))
        assertTrue(result.baseLayerOnly)
        assertEquals("7", result.dolbyVisionProfile)
    }

    @Test
    fun `a Dolby Vision stream on a Dolby Vision decoder plays as Dolby Vision`() {
        assertFalse(dolbyVisionOn("c2.dolby.decoder.hevc", setOf("c2.dolby.decoder.hevc")).baseLayerOnly)
    }

    @Test
    fun `before a decoder starts nothing is said about the base layer, and a plain stream has none`() {
        assertFalse(dolbyVisionOn(null, emptySet()).baseLayerOnly)
        assertFalse(video(MimeTypes.VIDEO_H265, colorInfo = pq()).baseLayerOnly)
        assertNull(dolbyVisionOn(null, emptySet()).dolbyVisionConversion)
    }

    @Test
    fun `a profile 7 stream converted for a Dolby Vision decoder is profile 7 played as 8_1 by libdovi`() {
        val converted =
            Profile7Conversion.asProfile81(
                DolbyVisionFormats.profile7.buildUpon().setColorInfo(pq()).build(),
                "libdovi 3.4.0",
            )

        val result = DiagnosticsMapping.video(converted, "c2.dolby.decoder.hevc", setOf("c2.dolby.decoder.hevc"))

        assertEquals("HEVC", result.codec)
        assertEquals(HdrFormat.DOLBY_VISION, result.hdr)
        assertEquals("7", result.dolbyVisionProfile)
        assertEquals(
            DolbyVisionConversion(toProfile = "8.1", converter = "libdovi 3.4.0"),
            result.dolbyVisionConversion,
        )
        assertFalse(result.baseLayerOnly)
    }
}
