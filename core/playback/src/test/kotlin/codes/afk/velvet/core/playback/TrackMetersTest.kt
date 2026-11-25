package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/** The bitrate of a track, measured from its samples' sizes and media times. */
@OptIn(UnstableApi::class)
class TrackMetersTest {
    private val meter = TrackMeter(C.TRACK_TYPE_VIDEO)

    /** Writes [perSecond] bytes in each second from [from] to [to] (inclusive), in 24 samples a second. */
    private fun play(from: Int, to: Int, perSecond: (Int) -> Int) {
        for (second in from..to) {
            val size = perSecond(second) / FRAMES
            repeat(FRAMES) { frame -> meter.add(second * SECOND + frame * SECOND / FRAMES, size) }
        }
    }

    @Test
    fun `nothing is known until a whole second has been read`() {
        assertNull(meter.read())
        play(0, 0) { 2_400_000 }

        assertNull(meter.read())
    }

    @Test
    fun `the recent rate is the bytes of the last whole seconds over their length`() {
        play(0, 3) { 2_400_000 }

        // Seconds 1 and 2 are whole: 0 is where the run began and 3 is still being read.
        assertEquals(19_200_000L, meter.read()?.recentBps)
    }

    @Test
    fun `the recent window is the last ten whole seconds, so it follows the media`() {
        play(0, 20) { second -> if (second <= 10) 1_200_000 else 3_600_000 }

        val read = meter.read()!!
        // Seconds 10 to 19: one of 1.2 MB and nine of 3.6 MB.
        assertEquals((1_200_000L + 9 * 3_600_000L) * 8 / 10, read.recentBps)
        assertEquals(28_800_000L, read.peakBps)
    }

    @Test
    fun `the average is every byte over all the media time read`() {
        play(0, 4) { 1_200_000 }

        // 6 MB over 4 s and 23/24 of a second, from the first sample to the last.
        assertEquals(6_000_000L * 8 * SECOND / (4 * SECOND + 23 * SECOND / FRAMES), meter.read()?.averageBps)
    }

    @Test
    fun `the peak is the fullest whole second, even after it has left the window`() {
        play(0, 30) { second -> if (second == 5) 6_000_000 else 1_200_000 }

        assertEquals(48_000_000L, meter.read()?.peakBps)
        assertEquals(9_600_000L, meter.read()?.recentBps)
    }

    @Test
    fun `samples out of order land in their own second`() {
        meter.add(0, 100)
        meter.add(2 * SECOND, 500)
        meter.add(SECOND + 1, 300) // a B-frame shown before the frame written ahead of it
        meter.add(SECOND + 2, 200)
        meter.add(3 * SECOND, 1)

        assertEquals(4_000L, meter.read()?.peakBps) // second 2: 500 bytes
        assertEquals((500L + 500L) * 8 / 2, meter.read()?.recentBps)
    }

    @Test
    fun `a seek starts a new run, the window empties and the average and peak go on`() {
        play(0, 5) { 2_400_000 }
        val before = meter.read()!!

        meter.seek()
        play(100, 100) { 1_200_000 }

        val after = meter.read()!!
        assertNull(after.recentBps)
        assertEquals(before.peakBps, after.peakBps)
        // Nothing read twice: the new run's bytes and time add to the old.
        val spanned = 5 * SECOND + 23 * SECOND / FRAMES + 23 * SECOND / FRAMES
        assertEquals((6 * 2_400_000L + 1_200_000L) * 8 * SECOND / spanned, after.averageBps)
    }

    @Test
    fun `samples with no time or no bytes are not counted`() {
        meter.add(C.TIME_UNSET, 1_000)
        meter.add(-1, 1_000)
        meter.add(SECOND, 0)

        assertNull(meter.read())
    }

    @Test
    fun `the meters find a track by its format's id, else the only one of its kind`() {
        val meters = TrackMeters()
        val english = Format.Builder().setId("2").setSampleMimeType(MimeTypes.AUDIO_AC3).build()
        val french = english.buildUpon().setId("3").build()
        val first = meters.register(C.TRACK_TYPE_AUDIO).also { it.format = english }
        val second = meters.register(C.TRACK_TYPE_AUDIO).also { it.format = french }
        val video = meters.register(C.TRACK_TYPE_VIDEO).also { it.format = Format.Builder().build() }

        assertSame(first, meters.of(english, C.TRACK_TYPE_AUDIO))
        assertSame(second, meters.of(french, C.TRACK_TYPE_AUDIO))
        assertNull(meters.of(Format.Builder().build(), C.TRACK_TYPE_AUDIO))
        assertSame(video, meters.of(Format.Builder().setId("1").build(), C.TRACK_TYPE_VIDEO))

        meters.clear()
        assertNull(meters.of(english, C.TRACK_TYPE_AUDIO))
    }

    private companion object {
        const val SECOND = 1_000_000L
        const val FRAMES = 24
    }
}
