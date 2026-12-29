package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.PositionHolder
import androidx.media3.test.utils.FakeExtractorInput
import androidx.media3.test.utils.FakeExtractorOutput
import java.nio.ByteBuffer

/**
 * EBML as a Matroska file writes it, small enough to write by hand: every size takes eight bytes and every integer and
 * float eight more, so an element's length never depends on its value.
 */
internal object Ebml {
    fun element(id: Int, vararg children: ByteArray): ByteArray {
        val content = children.fold(ByteArray(0), ByteArray::plus)
        return idBytes(id) +
            byteArrayOf(SIZE_MARKER) +
            bigEndian(content.size.toLong()).copyOfRange(1, Long.SIZE_BYTES) +
            content
    }

    fun uint(id: Int, value: Long): ByteArray = element(id, bigEndian(value))

    fun float(id: Int, value: Double): ByteArray =
        element(id, ByteBuffer.allocate(Long.SIZE_BYTES).putDouble(value).array())

    fun string(id: Int, value: String): ByteArray = element(id, value.toByteArray(Charsets.UTF_8))

    private fun bigEndian(value: Long): ByteArray = ByteBuffer.allocate(Long.SIZE_BYTES).putLong(value).array()

    // An element's ID carries its own length in its first byte, so it is written as the bytes of the number.
    private fun idBytes(id: Int): ByteArray {
        val length = (Int.SIZE_BYTES - Integer.numberOfLeadingZeros(id) / Byte.SIZE_BITS).coerceAtLeast(1)
        return ByteArray(length) { (id ushr (Byte.SIZE_BITS * (length - 1 - it))).toByte() }
    }

    /** The first byte of an eight-byte size. */
    private const val SIZE_MARKER: Byte = 0x01
}

/** Matroska files laid out as mkvmerge writes them: the seek head, info, tracks, chapters, a cluster, the cues. */
@OptIn(UnstableApi::class)
internal object MatroskaFiles {
    private const val EBML = 0x1A45DFA3
    private const val DOC_TYPE = 0x4282
    private const val SEGMENT = 0x18538067
    private const val SEEK_HEAD = 0x114D9B74
    private const val SEEK = 0x4DBB
    private const val SEEK_ID = 0x53AB
    private const val SEEK_POSITION = 0x53AC
    private const val INFO = 0x1549A966
    private const val TIMECODE_SCALE = 0x2AD7B1
    private const val DURATION = 0x4489
    private const val TRACKS = 0x1654AE6B
    private const val TRACK_ENTRY = 0xAE
    private const val TRACK_NUMBER = 0xD7
    private const val TRACK_UID = 0x73C5
    private const val TRACK_TYPE = 0x83
    private const val CODEC_ID = 0x86
    private const val CODEC_PRIVATE = 0x63A2
    private const val AUDIO = 0xE1
    private const val CHANNELS = 0x9F
    private const val SAMPLING_FREQUENCY = 0xB5
    private const val VIDEO = 0xE0
    private const val PIXEL_WIDTH = 0xB0
    private const val PIXEL_HEIGHT = 0xBA
    private const val BLOCK_ADDITION_MAPPING = 0x41E4
    private const val BLOCK_ADD_ID_TYPE = 0x41E7
    private const val BLOCK_ADD_ID_EXTRA_DATA = 0x41ED
    private const val CLUSTER = 0x1F43B675
    private const val TIME_CODE = 0xE7
    private const val SIMPLE_BLOCK = 0xA3
    private const val CUES = 0x1C53BB6B
    private const val CUE_POINT = 0xBB
    private const val CUE_TIME = 0xB3
    private const val CUE_TRACK_POSITIONS = 0xB7
    private const val CUE_TRACK = 0xF7
    private const val CUE_CLUSTER_POSITION = 0xF1
    private const val DOLBY_VISION_CONFIG = 0x64766343L
    private const val TIMECODE_SCALE_NS = 1_000_000L
    private const val TRACK_TYPE_VIDEO = 1L
    private const val TRACK_TYPE_AUDIO = 2L
    private const val TRACK_TYPE_SUBTITLE = 17L
    private const val SAMPLE_RATE = 48_000.0
    private const val WIDTH = 3840L
    private const val HEIGHT = 2160L
    const val DURATION_MS = 3_600_000.0

    /** A stereo AC-3 track, track 1, and one frame of it. */
    val ac3: ByteArray =
        Ebml.element(
            TRACK_ENTRY,
            Ebml.uint(TRACK_NUMBER, 1),
            Ebml.uint(TRACK_UID, 1),
            Ebml.uint(TRACK_TYPE, TRACK_TYPE_AUDIO),
            Ebml.string(CODEC_ID, "A_AC3"),
            Ebml.element(AUDIO, Ebml.uint(CHANNELS, 2), Ebml.float(SAMPLING_FREQUENCY, SAMPLE_RATE)),
        )
    val ac3Frame = ByteArray(64) { 0x5A }

    /** A SubRip subtitle track, track 1. */
    val subrip: ByteArray =
        Ebml.element(
            TRACK_ENTRY,
            Ebml.uint(TRACK_NUMBER, 1),
            Ebml.uint(TRACK_UID, 1),
            Ebml.uint(TRACK_TYPE, TRACK_TYPE_SUBTITLE),
            Ebml.string(CODEC_ID, "S_TEXT/UTF8"),
        )

    /**
     * A 4K HEVC track, track 1, with a Dolby Vision profile 7 configuration at level 6 (`dvhe.07.06`): an hvcC with no
     * parameter sets and four-byte NAL lengths, and a dvcC of version 1.0 with the base layer, an enhancement layer and
     * RPUs.
     */
    val dolbyVision7: ByteArray =
        Ebml.element(
            TRACK_ENTRY,
            Ebml.uint(TRACK_NUMBER, 1),
            Ebml.uint(TRACK_UID, 1),
            Ebml.uint(TRACK_TYPE, TRACK_TYPE_VIDEO),
            Ebml.string(CODEC_ID, "V_MPEGH/ISO/HEVC"),
            Ebml.element(CODEC_PRIVATE, ByteArray(21) + byteArrayOf(0x03, 0x00)),
            Ebml.element(VIDEO, Ebml.uint(PIXEL_WIDTH, WIDTH), Ebml.uint(PIXEL_HEIGHT, HEIGHT)),
            Ebml.element(
                BLOCK_ADDITION_MAPPING,
                Ebml.uint(BLOCK_ADD_ID_TYPE, DOLBY_VISION_CONFIG),
                Ebml.element(
                    BLOCK_ADD_ID_EXTRA_DATA,
                    byteArrayOf(1, 0, (7 shl 1).toByte(), (6 shl 3 or 0x07).toByte()),
                ),
            ),
        )

    /** An H.265 access unit as Matroska stores it: each of [nals] after its length in four bytes. */
    fun lengthPrefixed(vararg nals: ByteArray): ByteArray =
        nals.fold(ByteArray(0)) { bytes, nal ->
            bytes + ByteBuffer.allocate(Int.SIZE_BYTES).putInt(nal.size).array() + nal
        }

    /**
     * A file of one track ([trackEntry]) whose first and only cluster holds [frame], a key frame at 0, with [chapters]
     * (a Chapters element, or nothing) where mkvmerge writes them: after the tracks, before the clusters. Its cues come
     * last, so the extractor sends the tracks' formats once it has read them, after the chapters.
     */
    fun file(trackEntry: ByteArray, frame: ByteArray, chapters: ByteArray? = null): ByteArray {
        val info = Ebml.element(INFO, Ebml.uint(TIMECODE_SCALE, TIMECODE_SCALE_NS), Ebml.float(DURATION, DURATION_MS))
        val tracks = Ebml.element(TRACKS, trackEntry)
        val cluster =
            Ebml.element(CLUSTER, Ebml.uint(TIME_CODE, 0), Ebml.element(SIMPLE_BLOCK, KEY_FRAME_OF_TRACK_1 + frame))
        val before = info + tracks + (chapters ?: ByteArray(0))
        val clusterAt = seekHead(cuesAt = 0).size + before.size.toLong()
        val cuesAt = clusterAt + cluster.size
        val cues =
            Ebml.element(
                CUES,
                Ebml.element(
                    CUE_POINT,
                    Ebml.uint(CUE_TIME, 0),
                    Ebml.element(
                        CUE_TRACK_POSITIONS,
                        Ebml.uint(CUE_TRACK, 1),
                        Ebml.uint(CUE_CLUSTER_POSITION, clusterAt),
                    ),
                ),
            )
        val segment = Ebml.element(SEGMENT, seekHead(cuesAt), before, cluster, cues)
        return Ebml.element(EBML, Ebml.string(DOC_TYPE, "matroska")) + segment
    }

    private fun seekHead(cuesAt: Long): ByteArray =
        Ebml.element(
            SEEK_HEAD,
            Ebml.element(SEEK, Ebml.element(SEEK_ID, CUES_ID), Ebml.uint(SEEK_POSITION, cuesAt)),
        )

    private val CUES_ID = byteArrayOf(0x1C, 0x53, 0xBB.toByte(), 0x6B)

    /** A simple block's head: track 1, at the cluster's time, a key frame. */
    private val KEY_FRAME_OF_TRACK_1 = byteArrayOf(0x81.toByte(), 0, 0, 0x80.toByte())

    /** Reads all of [file] with [extractor], following its seeks (to the cues and back), into a fake [output]. */
    fun extract(
        extractor: Extractor,
        file: ByteArray,
        output: FakeExtractorOutput = FakeExtractorOutput(),
    ): FakeExtractorOutput {
        extractor.init(output)
        val input = FakeExtractorInput.Builder().setData(file).build()
        val seek = PositionHolder()
        while (true) {
            when (extractor.read(input, seek)) {
                Extractor.RESULT_SEEK -> input.setPosition(seek.position.toInt())
                Extractor.RESULT_END_OF_INPUT -> return output
            }
        }
    }
}

/** A Matroska chapter list, element by element. */
internal object MatroskaChapterLists {
    private const val SECOND_NS = 1_000_000_000L

    fun chapters(vararg editions: ByteArray): ByteArray = Ebml.element(MatroskaChapterReader.CHAPTERS, *editions)

    fun edition(vararg atoms: ByteArray, default: Boolean = false): ByteArray =
        Ebml.element(
            MatroskaChapterReader.EDITION_ENTRY,
            Ebml.uint(MatroskaChapterReader.EDITION_FLAG_DEFAULT, if (default) 1 else 0),
            *atoms,
        )

    /**
     * A chapter starting [seconds] in, with a display for each of [displays], hidden or disabled as told, and
     * [children] (sub-chapters) inside it.
     */
    fun atom(
        seconds: Long,
        vararg displays: ByteArray,
        hidden: Boolean = false,
        enabled: Boolean = true,
        children: List<ByteArray> = emptyList(),
    ): ByteArray =
        Ebml.element(
            MatroskaChapterReader.CHAPTER_ATOM,
            Ebml.uint(MatroskaChapterReader.CHAPTER_UID, seconds + 1),
            Ebml.uint(MatroskaChapterReader.CHAPTER_TIME_START, seconds * SECOND_NS),
            Ebml.uint(MatroskaChapterReader.CHAPTER_TIME_END, (seconds + 1) * SECOND_NS),
            Ebml.uint(MatroskaChapterReader.CHAPTER_FLAG_HIDDEN, if (hidden) 1 else 0),
            Ebml.uint(MatroskaChapterReader.CHAPTER_FLAG_ENABLED, if (enabled) 1 else 0),
            *displays,
            *children.toTypedArray(),
        )

    /** A chapter's name, in the old three-letter [languages] and the [bcp47] tags, each when given. */
    fun display(title: String, vararg languages: String, bcp47: String? = null): ByteArray =
        Ebml.element(
            MatroskaChapterReader.CHAPTER_DISPLAY,
            Ebml.string(MatroskaChapterReader.CHAP_STRING, title),
            *languages.map { Ebml.string(MatroskaChapterReader.CHAP_LANGUAGE, it) }.toTypedArray(),
            *listOfNotNull(bcp47).map { Ebml.string(MatroskaChapterReader.CHAP_LANGUAGE_BCP47, it) }.toTypedArray(),
        )
}
