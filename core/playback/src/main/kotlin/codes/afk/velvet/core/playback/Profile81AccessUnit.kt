package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.common.util.UnstableApi
import androidx.media3.container.NalUnitUtil
import androidx.media3.extractor.TrackOutput

/** What became of an access unit's RPU. */
internal enum class RpuOutcome {
    /** The unit had none. */
    NONE,

    /** It was converted to profile 8.1. */
    CONVERTED,

    /** It could not be converted and was left out; the frame plays without it. */
    FAILED,
}

/**
 * One access unit of a Dolby Vision profile 7 stream, made into a profile 8.1 one: the enhancement layer (UNSPEC63 NAL
 * units, and any NAL unit on a layer above 0) is left out, the RPU (UNSPEC62) is converted by [converter], and every
 * other byte stays as it was.
 *
 * Media3's extractors hand a track output H.265 samples in Annex B form: Matroska and MP4 replace each NAL unit's
 * length field, of whatever size the track's hvcC says, with a four-byte start code; MPEG-TS has start codes of three
 * or four bytes. So the NAL units are found by their start codes (Media3's own scan, which skips most bytes).
 *
 * [plan] finds the pieces of the new unit and returns its size, [write] writes them; their arrays are kept for the next
 * unit, so a frame costs no allocation but the converted RPU.
 */
@OptIn(UnstableApi::class)
internal class Profile81AccessUnit(private val converter: RpuConverter) {
    // A piece is a range of the source, or (from == RPU_PIECE) the converted RPU at index `to` of rpus.
    private var pieceFrom = IntArray(INITIAL_PIECES)
    private var pieceTo = IntArray(INITIAL_PIECES)
    private var pieces = 0
    private val rpus = ArrayList<ByteArray>(1)
    private val prefixFlags = BooleanArray(PREFIX_FLAGS)
    private val startCode = ParsableByteArray(NalUnitUtil.NAL_START_CODE)
    private val view = ParsableByteArray()

    /** What became of the RPU of the unit [plan] saw last. */
    var rpu: RpuOutcome = RpuOutcome.NONE
        private set

    /** Splits the Annex B unit in [data] from [start] to [end] into the pieces of its profile 8.1 form; its size. */
    fun plan(data: ByteArray, start: Int, end: Int): Int {
        pieces = 0
        rpus.clear()
        rpu = RpuOutcome.NONE
        var size = 0
        var keptFrom = start
        var unit = nextUnit(data, start, end)
        while (unit < end) {
            val header = unit + startCodeLength(data, unit)
            val next = nextUnit(data, header, end)
            val kind = kindOf(data, header, next)
            if (kind != Kind.KEEP) {
                size += keep(keptFrom, unit)
                if (kind == Kind.RPU) size += convert(data, header, next)
                keptFrom = next
            }
            unit = next
        }
        return size + keep(keptFrom, end)
    }

    /** Writes the pieces [plan] found in [data] to [output]. */
    fun write(data: ByteArray, output: TrackOutput) {
        for (index in 0 until pieces) {
            if (pieceFrom[index] == RPU_PIECE) {
                startCode.position = 0
                output.sampleData(startCode, startCode.limit())
                val converted = rpus[pieceTo[index]]
                output.writeRange(view, converted, 0, converted.size)
            } else {
                output.writeRange(view, data, pieceFrom[index], pieceTo[index])
            }
        }
    }

    private fun keep(from: Int, to: Int): Int {
        if (to > from) add(from, to)
        return to - from
    }

    private fun convert(data: ByteArray, header: Int, end: Int): Int {
        val converted = converter.toProfile81(data, header, end - header)
        if (converted == null) {
            rpu = RpuOutcome.FAILED
            return 0
        }
        if (rpu == RpuOutcome.NONE) rpu = RpuOutcome.CONVERTED
        rpus += converted
        add(RPU_PIECE, rpus.lastIndex)
        return NalUnitUtil.NAL_START_CODE.size + converted.size
    }

    private fun add(from: Int, to: Int) {
        if (pieces == pieceFrom.size) {
            pieceFrom = pieceFrom.copyOf(pieces * 2)
            pieceTo = pieceTo.copyOf(pieces * 2)
        }
        pieceFrom[pieces] = from
        pieceTo[pieces] = to
        pieces++
    }

    /** Where the next start code at or after [from] begins (at its leading zero when it has four bytes), or [end]. */
    private fun nextUnit(data: ByteArray, from: Int, end: Int): Int {
        NalUnitUtil.clearPrefixFlags(prefixFlags)
        val prefix = NalUnitUtil.findNalUnit(data, from, end, prefixFlags)
        return if (prefix < end && prefix > from && data[prefix - 1] == ZERO) prefix - 1 else prefix
    }

    private fun startCodeLength(data: ByteArray, unit: Int): Int =
        if (data[unit + 2] == ZERO) NalUnitUtil.NAL_START_CODE.size else SHORT_START_CODE

    private enum class Kind {
        KEEP,
        DROP,
        RPU,
    }

    private companion object {
        const val INITIAL_PIECES = 16
        const val PREFIX_FLAGS = 3
        const val RPU_PIECE = -1
        const val SHORT_START_CODE = 3
        const val NAL_HEADER_SIZE = 2
        const val ZERO: Byte = 0
        const val UNSPEC62 = 62
        const val UNSPEC63 = 63
        const val TYPE_MASK = 0x3F
        const val BYTE = 0xFF
        const val LAYER_HIGH_BIT = 5
        const val LAYER_LOW_BITS = 3

        // The H.265 NAL unit header: forbidden bit, type (6 bits), layer id (6 bits), temporal id (3 bits).
        fun kindOf(data: ByteArray, header: Int, end: Int): Kind {
            if (end - header < NAL_HEADER_SIZE) return Kind.KEEP
            val first = data[header].toInt() and BYTE
            val type = (first shr 1) and TYPE_MASK
            val layer = ((first and 1) shl LAYER_HIGH_BIT) or ((data[header + 1].toInt() and BYTE) shr LAYER_LOW_BITS)
            return when {
                type == UNSPEC63 || layer > 0 -> Kind.DROP
                type == UNSPEC62 -> Kind.RPU
                else -> Kind.KEEP
            }
        }
    }
}
