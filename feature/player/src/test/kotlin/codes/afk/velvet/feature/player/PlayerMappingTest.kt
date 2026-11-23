package codes.afk.velvet.feature.player

import codes.afk.velvet.core.playback.AudioDiagnostics
import codes.afk.velvet.core.playback.AudioTrackOption
import codes.afk.velvet.core.playback.DisplayModeInfo
import codes.afk.velvet.core.playback.HdrFormat
import codes.afk.velvet.core.playback.PlaybackDiagnostics
import codes.afk.velvet.core.playback.PlaybackError
import codes.afk.velvet.core.playback.PlaybackStatus
import codes.afk.velvet.core.playback.PlayerState
import codes.afk.velvet.core.playback.SubtitleTrackOption
import codes.afk.velvet.core.playback.TrackId
import codes.afk.velvet.core.playback.VideoDiagnostics
import codes.afk.velvet.core.testing.watchProgress
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerMappingTest {
    private fun audio(index: Int, label: String, selected: Boolean = false) =
        AudioTrackOption(TrackId(1, index), label, "eng", isCommentary = false, isAtmos = false, isSelected = selected)

    private fun subtitle(index: Int, label: String, selected: Boolean = false) =
        SubtitleTrackOption(TrackId(2, index), label, "eng", isForced = false, isSdh = false, isSelected = selected)

    @Test
    fun `every status of the engine has a status on screen`() {
        assertEquals(PlaybackUi.Preparing, PlaybackStatus.Idle.toUi())
        assertEquals(PlaybackUi.Buffering(42), PlaybackStatus.Buffering(42).toUi())
        assertEquals(PlaybackUi.Preparing, PlaybackStatus.Ready.toUi())
        assertEquals(PlaybackUi.Playing, PlaybackStatus.Playing.toUi())
        assertEquals(PlaybackUi.Paused, PlaybackStatus.Paused.toUi())
        assertEquals(PlaybackUi.Ended, PlaybackStatus.Ended.toUi())
        assertEquals(
            PlaybackUi.Failed(FailureKind.Network),
            PlaybackStatus.Error(PlaybackError.Network).toUi(),
        )
    }

    @Test
    fun `an error says whether the same release is worth trying again`() {
        assertEquals(FailureKind.Network, PlaybackError.Network.toKind())
        assertEquals(FailureKind.FileMissing, PlaybackError.SourceUnavailable(404).toKind())
        assertEquals(FailureKind.SourceUnavailable, PlaybackError.SourceUnavailable(null).toKind())
        assertEquals(FailureKind.CorruptMedia, PlaybackError.CorruptMedia.toKind())
        assertEquals(FailureKind.UnsupportedFormat, PlaybackError.UnsupportedFormat.toKind())
        assertEquals(FailureKind.DecoderFailure, PlaybackError.DecoderFailure.toKind())
        assertEquals(FailureKind.Unknown, PlaybackError.Unknown.toKind())
        assertTrue(FailureKind.Network.canRetry)
        assertTrue(!FailureKind.SourceUnavailable.canRetry)
    }

    @Test
    fun `the subtitle picker starts with Off, which is selected when no track is`() {
        val picker = trackPickers(PlayerState(subtitleTracks = listOf(subtitle(0, "English"), subtitle(1, "French"))))

        assertEquals(listOf("Off", "English", "French"), picker.subtitles.map { it.label })
        assertEquals(listOf(true, false, false), picker.subtitles.map { it.selected })
        assertNull(picker.subtitles.first().id)
        assertEquals("Off", picker.subtitleLabel)
    }

    @Test
    fun `a selected subtitle track unselects Off and names the chip`() {
        val picker = trackPickers(PlayerState(subtitleTracks = listOf(subtitle(0, "English · SDH", selected = true))))

        assertEquals(listOf(false, true), picker.subtitles.map { it.selected })
        assertEquals("English · SDH", picker.subtitleLabel)
    }

    @Test
    fun `the audio picker lists the tracks as labelled and names the chip after the selected one`() {
        val picker =
            trackPickers(
                PlayerState(audioTracks = listOf(audio(0, "English · DD+ 5.1 · Atmos", true), audio(1, "French")))
            )

        assertEquals(listOf("English · DD+ 5.1 · Atmos", "French"), picker.audio.map { it.label })
        assertEquals(TrackId(1, 1), picker.audio[1].id)
        assertEquals("English · DD+ 5.1 · Atmos", picker.audioLabel)
    }

    @Test
    fun `with no audio tracks known the chip has no label`() {
        assertNull(trackPickers(PlayerState()).audioLabel)
        assertNull(trackPickers(PlayerState()).audioWord)
        assertEquals("Off", trackPickers(PlayerState()).subtitleWord)
    }

    @Test
    fun `a short list shows each track's name and tag, and the options bar a word for each`() {
        val atmos = audio(0, "English · Dolby Digital Plus 5.1 · Atmos", true).copy(name = "English", badge = "Atmos")
        val plain = audio(1, "French · AAC 2.0").copy(name = "French", badge = "Stereo")
        val sdh = subtitle(0, "English · SDH · SRT", true).copy(name = "English", badge = "SDH")
        val picker = trackPickers(PlayerState(audioTracks = listOf(atmos, plain), subtitleTracks = listOf(sdh)))

        assertEquals(listOf("English" to "Atmos", "French" to "Stereo"), picker.audio.map { it.name to it.tag })
        assertEquals(listOf("Off" to null, "English" to "SDH"), picker.subtitles.map { it.name to it.tag })
        assertEquals("Atmos", picker.audioWord)
        assertEquals("English", picker.subtitleWord)
    }

    @Test
    fun `audio with nothing to tell it apart is said by its language`() {
        val picker = trackPickers(PlayerState(audioTracks = listOf(audio(0, "Japanese", true))))

        assertEquals("Japanese", picker.audioWord)
    }

    @Test
    fun `times read minutes and seconds, with hours from an hour up`() {
        assertEquals("0:07", timeLabel(7_000))
        assertEquals("43:22", timeLabel(43 * 60_000L + 22_000))
        assertEquals("1:03:22", timeLabel(3_802_000))
        assertEquals("0:00", timeLabel(-5))
    }

    @Test
    fun `resuming needs a position worth resuming and a video not yet watched`() {
        assertEquals(null, resumePositionMs(null))
        assertEquals(null, resumePositionMs(watchProgress(position = 5.seconds, duration = 100.minutes)))
        assertEquals(null, resumePositionMs(watchProgress(position = 95.minutes, duration = 100.minutes)))
        assertEquals(10 * 60_000L, resumePositionMs(watchProgress(position = 10.minutes, duration = 100.minutes)))
    }

    @Test
    fun `a saved position of a video whose length was not known is resumed`() {
        assertEquals(
            10 * 60_000L,
            resumePositionMs(watchProgress(position = 10.minutes, duration = kotlin.time.Duration.ZERO)),
        )
    }

    @Test
    fun `a video counts as watched from ninety percent`() {
        assertTrue(isWatched(90_000, 100_000))
        assertTrue(!isWatched(89_999, 100_000))
        assertTrue(!isWatched(90_000, null))
    }

    @Test
    fun `the stats say what plays, how it is decoded and what the display does`() {
        val diagnostics =
            PlaybackDiagnostics(
                video =
                    VideoDiagnostics("HEVC", 3840, 2160, 23.976f, HdrFormat.DOLBY_VISION, "8.1", 25_000_000, "c2.hevc"),
                audio = AudioDiagnostics("E-AC-3 JOC", 6, 48_000, true, "E-AC-3 JOC", null),
                currentBitrateBps = 37_400_000,
                averageBitrateBps = 25_000_000,
                bufferedDurationMs = 48_000,
                droppedFrames = 3,
                displayMode = DisplayModeInfo(2, 3840, 2160, 23.976f),
            )

        val rows = statsOf(diagnostics).associate { it.label to it.value }

        assertEquals("HEVC · 3840 × 2160", rows["Video"])
        assertEquals("Dolby Vision 8.1 → SDR", rows["Picture"])
        assertEquals("23.976 · display 23.976 Hz", rows["Frame rate"])
        assertEquals("E-AC-3 JOC 5.1 → sent to the receiver as E-AC-3 JOC", rows["Audio"])
        assertEquals("c2.hevc", rows["Video decoder"])
        assertEquals("37 Mb/s now · 25 Mb/s average", rows["Bitrate"])
        assertEquals("48 s ahead", rows["Buffer"])
        assertEquals("3 frames", rows["Dropped"])
        assertEquals("3840 × 2160 at 23.976 Hz", rows["Display"])
    }

    @Test
    fun `audio that is decoded says so, and a stream with no HDR says SDR`() {
        val diagnostics =
            PlaybackDiagnostics(
                video = VideoDiagnostics("H.264", 1920, 1080, null, null, null, null, null),
                audio = AudioDiagnostics("AAC", 2, 48_000, false, "PCM 16-bit", "c2.aac", outputChannels = 2),
                currentBitrateBps = null,
                averageBitrateBps = null,
                bufferedDurationMs = 0,
                droppedFrames = 0,
                displayMode = null,
            )

        val rows = statsOf(diagnostics).associate { it.label to it.value }

        assertEquals("H.264 · 1920 × 1080", rows["Video"])
        assertEquals("SDR", rows["Picture"])
        assertEquals("AAC stereo → platform decoder → stereo", rows["Audio"])
        assertEquals("c2.aac", rows["Audio decoder"])
        assertNull(rows["Bitrate"])
        assertNull(rows["Display"])
        assertNull(rows["Video decoder"])
    }

    @Test
    fun `before anything plays the stats have no video or audio lines`() {
        val rows =
            statsOf(
                PlaybackDiagnostics(
                    null,
                    null,
                    null,
                    null,
                    bufferedDurationMs = 0,
                    droppedFrames = 0,
                    displayMode = null,
                )
            )

        assertEquals(listOf("Buffer", "Dropped"), rows.map { it.label })
    }

    private fun audioRow(audio: AudioDiagnostics?, unplayable: List<String> = emptyList()): String? =
        statsOf(PlaybackDiagnostics(null, audio, null, null, 0, 0, null), unplayable)
            .associate { it.label to it.value }["Audio"]

    @Test
    fun `sound the device can't decode says FFmpeg decodes it, and into what`() {
        val ffmpeg = AudioDiagnostics("E-AC-3", 6, 48_000, false, "PCM 16-bit", "ffmpegLavc60.31.102-eac3", 2)

        assertEquals("E-AC-3 5.1 → FFmpeg → stereo", audioRow(ffmpeg))
        assertEquals(
            "TrueHD 7.1 → FFmpeg → 7.1",
            audioRow(ffmpeg.copy(codec = "TrueHD", channels = 8, outputChannels = 8)),
        )
    }

    @Test
    fun `the way out is told as far as it is known`() {
        val starting = AudioDiagnostics("DTS", 6, 48_000, false, null, null)

        assertEquals("DTS 5.1", audioRow(starting))
        assertEquals("DTS 5.1 → FFmpeg", audioRow(starting.copy(decoderName = "ffmpegLavc60.31.102-dca")))
        assertEquals(
            "AAC 3 channels → platform decoder",
            audioRow(starting.copy(codec = "AAC", channels = 3, decoderName = "c2.aac")),
        )
    }

    @Test
    fun `audio nothing here can play is shown as no sound`() {
        assertEquals("DTS:X → no decoder here → no sound", audioRow(null, listOf("DTS:X")))
        assertNull(audioRow(null))
    }

    @Test
    fun `audio that can't play here raises the notice, worded as a failure is`() {
        val state =
            uiStateOf("Sintel", Local(), PlayerState(PlaybackStatus.Playing, unplayableAudio = listOf("DTS:X")), null)

        assertEquals("No sound: this release's audio (DTS:X) can't play here.", state.soundNotice?.message)
        assertEquals(
            "No sound: this release's audio (DTS:X, Dolby AC-4) can't play here.",
            soundNoticeOf(listOf("DTS:X", "Dolby AC-4"))?.message,
        )
    }

    @Test
    fun `sound that plays raises no notice, and a failure speaks for itself`() {
        val failed = PlayerState(PlaybackStatus.Error(PlaybackError.Network), unplayableAudio = listOf("DTS:X"))

        assertNull(uiStateOf("Sintel", Local(), PlayerState(PlaybackStatus.Playing), null).soundNotice)
        assertNull(uiStateOf("Sintel", Local(), failed, null).soundNotice)
    }
}
