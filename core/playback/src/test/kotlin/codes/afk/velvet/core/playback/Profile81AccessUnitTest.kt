package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.test.utils.FakeTrackOutput
import codes.afk.velvet.core.playback.AnnexB.FOUR
import codes.afk.velvet.core.playback.AnnexB.IDR
import codes.afk.velvet.core.playback.AnnexB.PPS
import codes.afk.velvet.core.playback.AnnexB.PREFIX_SEI
import codes.afk.velvet.core.playback.AnnexB.SPS
import codes.afk.velvet.core.playback.AnnexB.THREE
import codes.afk.velvet.core.playback.AnnexB.TRAIL
import codes.afk.velvet.core.playback.AnnexB.VPS
import codes.afk.velvet.core.playback.AnnexB.convertedRpu
import codes.afk.velvet.core.playback.AnnexB.enhancement
import codes.afk.velvet.core.playback.AnnexB.nal
import codes.afk.velvet.core.playback.AnnexB.rpu
import codes.afk.velvet.core.playback.AnnexB.slice
import codes.afk.velvet.core.playback.AnnexB.unit
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** One access unit of a profile 7 stream made into a profile 8.1 one, NAL unit by NAL unit. */
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class Profile81AccessUnitTest {
    private val converter = FakeRpuConverter()
    private val accessUnit = Profile81AccessUnit(converter)

    /** The unit as [Profile81AccessUnit] writes it, checked to be as long as its plan said. */
    private fun rewritten(data: ByteArray, start: Int = 0, end: Int = data.size): ByteArray {
        val size = accessUnit.plan(data, start, end)
        val output = FakeTrackOutput(C.TRACK_TYPE_VIDEO, false).also { it.format(DolbyVisionFormats.profile7) }
        accessUnit.write(data, output)
        output.sampleMetadata(0, 0, size, 0, null)
        return output.getSampleData(0).also { assertEquals(size, it.size) }
    }

    private val parameterSets = arrayOf(nal(VPS), nal(SPS), nal(PPS), nal(PREFIX_SEI))

    @Test
    fun `the enhancement layer is left out, the RPU converted and every other byte kept`() {
        val frame = unit(*parameterSets, slice(IDR, 300), slice(IDR, 200, seed = 7), enhancement(), enhancement(), rpu)

        val result = rewritten(frame)

        assertArrayEquals(unit(*parameterSets, slice(IDR, 300), slice(IDR, 200, seed = 7), convertedRpu), result)
        assertEquals(RpuOutcome.CONVERTED, accessUnit.rpu)
        assertArrayEquals("the RPU from its header on", rpu, converter.seen.single())
    }

    @Test
    fun `three-byte start codes are found as well as four-byte ones, and each kept as it was`() {
        val frame = THREE + nal(SPS) + FOUR + slice(TRAIL, 64) + THREE + enhancement() + THREE + rpu

        val result = rewritten(frame)

        assertArrayEquals(THREE + nal(SPS) + FOUR + slice(TRAIL, 64) + FOUR + convertedRpu, result)
        assertArrayEquals(rpu, converter.seen.single())
    }

    @Test
    fun `any NAL unit on a layer above the base is left out`() {
        val frame = unit(slice(TRAIL, 40), nal(TRAIL, layer = 1), nal(PREFIX_SEI, layer = 2), rpu)

        assertArrayEquals(unit(slice(TRAIL, 40), convertedRpu), rewritten(frame))
    }

    @Test
    fun `a unit without an RPU loses only its enhancement layer`() {
        val frame = unit(slice(TRAIL, 80), enhancement())

        assertArrayEquals(unit(slice(TRAIL, 80)), rewritten(frame))
        assertEquals(RpuOutcome.NONE, accessUnit.rpu)
    }

    @Test
    fun `a unit with neither is written as it came`() {
        val frame = unit(*parameterSets, slice(IDR, 120))

        assertArrayEquals(frame, rewritten(frame))
    }

    @Test
    fun `an RPU that can't be converted is left out and the frame kept`() {
        converter.fails = true
        val frame = unit(slice(TRAIL, 90), enhancement(), rpu)

        assertArrayEquals(unit(slice(TRAIL, 90)), rewritten(frame))
        assertEquals(RpuOutcome.FAILED, accessUnit.rpu)
    }

    @Test
    fun `an RPU anywhere in the unit stays where it was`() {
        val frame = unit(nal(SPS), rpu, enhancement(), slice(TRAIL, 50))

        assertArrayEquals(unit(nal(SPS), convertedRpu, slice(TRAIL, 50)), rewritten(frame))
    }

    @Test
    fun `emulation prevention bytes inside a NAL unit are not taken for a start code`() {
        val sei = nal(PREFIX_SEI, byteArrayOf(0x05, 0x00, 0x00, 0x03, 0x01, 0x00, 0x00, 0x03, 0x00, 0x7F))
        val frame = unit(sei, enhancement(), slice(TRAIL, 30))

        assertArrayEquals(unit(sei, slice(TRAIL, 30)), rewritten(frame))
    }

    @Test
    fun `only the range asked for is read, and a unit of many NAL units is whole`() {
        val slices = Array(40) { slice(TRAIL, 100 + it, seed = it) }
        val frame = unit(*slices.flatMap { listOf(it, enhancement()) }.toTypedArray(), rpu)
        val padded = ByteArray(5) { 0x55 } + frame + ByteArray(7) { 0x66 }

        assertArrayEquals(unit(*slices, convertedRpu), rewritten(padded, start = 5, end = 5 + frame.size))
    }
}
