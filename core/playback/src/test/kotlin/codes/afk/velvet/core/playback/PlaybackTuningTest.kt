package codes.afk.velvet.core.playback

import androidx.media3.common.Format
import androidx.media3.common.Label
import androidx.media3.common.Metadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.TrackGroup
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.extractor.metadata.Chapter as ContainerChapter
import java.lang.reflect.Proxy
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PlaybackTuningTest {
    private fun sinkAt(positionUs: Long): AudioSink =
        Proxy.newProxyInstance(javaClass.classLoader, arrayOf(AudioSink::class.java)) { _, method, _ ->
            if (method.name == "getCurrentPositionUs") positionUs else null
        } as AudioSink

    @Test
    fun `a delayed sound reports the clock ahead by the delay, so the picture comes earlier than it`() {
        val tuning = PlaybackTuning().also { it.setAudioDelayMs(120) }

        assertEquals(1_120_000L, DelayedAudioSink(sinkAt(1_000_000), tuning).getCurrentPositionUs(false))

        tuning.setAudioDelayMs(-40)
        assertEquals(960_000L, DelayedAudioSink(sinkAt(1_000_000), tuning).getCurrentPositionUs(false))
    }

    @Test
    fun `an unset position stays unset`() {
        val tuning = PlaybackTuning().also { it.setAudioDelayMs(120) }

        assertEquals(
            AudioSink.CURRENT_POSITION_NOT_SET,
            DelayedAudioSink(sinkAt(AudioSink.CURRENT_POSITION_NOT_SET), tuning).getCurrentPositionUs(false),
        )
    }

    @Test
    fun `milliseconds become microseconds`() {
        val tuning = PlaybackTuning().also { it.setSubtitleDelayMs(500) }

        assertEquals(500_000L, tuning.subtitleDelayUs)
    }

    // --- chapters -------------------------------------------------------------------------------------------------

    private fun chapter(title: String, startMs: Long, hidden: Boolean = false): ContainerChapter =
        ContainerChapter.Builder().setStartTimeMs(startMs).setTitle(Label("eng", title)).setHidden(hidden).build()

    @Test
    fun `chapters are read from the tracks' metadata, in time order, without hidden ones`() {
        val format =
            Format.Builder()
                .setSampleMimeType(MimeTypes.VIDEO_H265)
                .setMetadata(
                    Metadata(
                        chapter("End Credits", 2_800_000),
                        chapter("Intro", 0),
                        chapter("Secret", 5, hidden = true),
                    )
                )
                .build()
        val tracks = Tracks(listOf(Tracks.Group(TrackGroup(format), false, intArrayOf(1), booleanArrayOf(false))))

        assertEquals(
            listOf(Chapter(0, "Intro"), Chapter(2_800_000, "End Credits")),
            chaptersOf(tracks, durationMs = null),
        )
    }

    // --- HDR on this screen ---------------------------------------------------------------------------------------

    private val hdr10Screen = setOf(HdrFormat.HDR10)

    @Test
    fun `a format the screen accepts is shown as it is`() {
        assertEquals(HdrFormat.DOLBY_VISION, hdrShownOn(HdrFormat.DOLBY_VISION, "8.1", setOf(HdrFormat.DOLBY_VISION)))
        assertEquals(HdrFormat.HDR10, hdrShownOn(HdrFormat.HDR10, null, hdr10Screen))
    }

    @Test
    fun `Dolby Vision falls back to its base layer when the screen takes that`() {
        assertEquals(HdrFormat.HDR10, hdrShownOn(HdrFormat.DOLBY_VISION, "8.1", hdr10Screen))
        assertEquals(HdrFormat.HDR10, hdrShownOn(HdrFormat.DOLBY_VISION, "7", hdr10Screen))
        assertEquals(HdrFormat.HLG, hdrShownOn(HdrFormat.DOLBY_VISION, "8.4", setOf(HdrFormat.HLG)))
    }

    @Test
    fun `without a usable base layer, or a screen that takes none, the picture is SDR`() {
        assertEquals(null, hdrShownOn(HdrFormat.DOLBY_VISION, "5", hdr10Screen))
        assertEquals(null, hdrShownOn(HdrFormat.DOLBY_VISION, "8.2", hdr10Screen))
        assertEquals(null, hdrShownOn(HdrFormat.DOLBY_VISION, "8.1", emptySet()))
        assertEquals(null, hdrShownOn(HdrFormat.HLG, null, hdr10Screen))
        assertEquals(null, hdrShownOn(null, null, hdr10Screen))
    }

    @Test
    fun `HDR10 plus falls back to HDR10`() {
        assertEquals(HdrFormat.HDR10, hdrShownOn(HdrFormat.HDR10_PLUS, null, hdr10Screen))
    }

    @Test
    fun `a Dolby Vision stream on its base layer is never shown as Dolby Vision, even on a Dolby Vision screen`() {
        val screen = setOf(HdrFormat.DOLBY_VISION, HdrFormat.HDR10)
        assertEquals(HdrFormat.HDR10, hdrShownOn(HdrFormat.DOLBY_VISION, "7", screen, baseLayerOnly = true))
        assertEquals(HdrFormat.DOLBY_VISION, hdrShownOn(HdrFormat.DOLBY_VISION, "7", screen))
    }

    @Test
    fun `profile 7 converted for a Dolby Vision decoder is Dolby Vision where the screen takes it`() {
        assertEquals(HdrFormat.DOLBY_VISION, hdrShownOn(HdrFormat.DOLBY_VISION, "7", setOf(HdrFormat.DOLBY_VISION)))
        assertEquals(HdrFormat.HDR10, hdrShownOn(HdrFormat.DOLBY_VISION, "7", hdr10Screen))
    }

    @Test
    fun `a base layer the screen does not take, or that is SDR, is shown as SDR`() {
        assertEquals(null, hdrShownOn(HdrFormat.DOLBY_VISION, "7", setOf(HdrFormat.DOLBY_VISION), baseLayerOnly = true))
        assertEquals(null, hdrShownOn(HdrFormat.DOLBY_VISION, "8.2", hdr10Screen, baseLayerOnly = true))
        assertEquals(null, hdrShownOn(HdrFormat.DOLBY_VISION, "5", hdr10Screen, baseLayerOnly = true))
    }
}
