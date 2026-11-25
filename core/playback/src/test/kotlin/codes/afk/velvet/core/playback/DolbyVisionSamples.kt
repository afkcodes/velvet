package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.DataReader
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi

/** H.265 NAL units and access units in Annex B form, as Media3's extractors hand them to a track output. */
internal object AnnexB {
    val FOUR = byteArrayOf(0, 0, 0, 1)
    val THREE = byteArrayOf(0, 0, 1)

    const val VPS = 32
    const val SPS = 33
    const val PPS = 34
    const val PREFIX_SEI = 39
    const val IDR = 19
    const val TRAIL = 1
    const val RPU = 62
    const val ENHANCEMENT = 63

    /** A NAL unit: its two-byte header (temporal id 0), then [payload]. */
    fun nal(type: Int, payload: ByteArray = byteArrayOf(0x11, 0x22, 0x33), layer: Int = 0): ByteArray =
        byteArrayOf(((type shl 1) or (layer shr 5)).toByte(), (((layer and 0x1F) shl 3) or 1).toByte()) + payload

    /** The NAL units, each after [startCode]. */
    fun unit(vararg nals: ByteArray, startCode: ByteArray = FOUR): ByteArray =
        nals.fold(ByteArray(0)) { bytes, nal -> bytes + startCode + nal }

    /** A slice of [size] bytes with no start code in it: what most of a 4K frame is. */
    fun slice(type: Int, size: Int, seed: Int = 0): ByteArray =
        nal(type, ByteArray(size - 2) { ((it + seed) % 251 + 2).toByte() })

    /** An enhancement layer NAL unit wrapped as profile 7 in a single track carries it: UNSPEC63, then the EL unit. */
    fun enhancement(size: Int = 12): ByteArray = nal(ENHANCEMENT, nal(TRAIL, ByteArray(size) { 0x44 }, layer = 1))

    /** A profile 7 RPU (its bytes don't matter to the rewriting; the fake converter reads none of them). */
    val rpu: ByteArray = nal(RPU, byteArrayOf(0x19, 0x08, 0x09, 0x0A, 0x00, 0x00, 0x03, 0x01, 0x80.toByte()))

    /** What [FakeRpuConverter] makes of any RPU. */
    val convertedRpu: ByteArray = nal(RPU, byteArrayOf(0x19, 0x08, 0x09, 0x81.toByte()))
}

/**
 * A converter that turns every RPU into [AnnexB.convertedRpu], or fails while [fails] says so; it keeps what it saw.
 */
internal class FakeRpuConverter(var fails: Boolean = false) : RpuConverter {
    override val library = "libdovi 3.4.0"
    val seen = mutableListOf<ByteArray>()

    override fun toProfile81(nal: ByteArray, offset: Int, length: Int): ByteArray? {
        seen += nal.copyOfRange(offset, offset + length)
        return if (fails) null else AnnexB.convertedRpu
    }
}

/** Hands its bytes out in pieces of at most [chunk], as a network read does. */
internal class ChunkedReader(private val bytes: ByteArray, private val chunk: Int) : DataReader {
    private var position = 0

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (position == bytes.size) return C.RESULT_END_OF_INPUT
        val count = minOf(length, chunk, bytes.size - position)
        bytes.copyInto(buffer, offset, position, position + count)
        position += count
        return count
    }
}

/** Formats a Dolby Vision track can have. */
@OptIn(UnstableApi::class)
internal object DolbyVisionFormats {
    fun of(codecs: String): Format =
        Format.Builder()
            .setSampleMimeType(MimeTypes.VIDEO_DOLBY_VISION)
            .setCodecs(codecs)
            .setWidth(3840)
            .setHeight(2160)
            .setFrameRate(23.976f)
            .build()

    val profile7: Format = of("dvhe.07.06")

    // The Snapdragon 870's Dolby Vision decoder: profiles 4, 5, 8 and 9 up to level 9, not profile 7.
    val phoneDecoders =
        listOf(
            DolbyVisionDecoder(
                "c2.dolby.decoder.hevc",
                listOf(4, 5, 8, 9).map { DolbyVisionSupport(profile = it, level = 9) },
            )
        )

    /** A conversion as a phone like the POCO F4 would do it, with fakes for what the device would say. */
    fun conversion(
        converter: RpuConverter? = FakeRpuConverter(),
        decoders: List<DolbyVisionDecoder> = phoneDecoders,
        screenShowsDolbyVision: Boolean = true,
        logger: RecordingLogger = RecordingLogger(),
    ): Profile7Conversion = Profile7Conversion({ decoders }, { screenShowsDolbyVision }, { converter }, logger)
}
