package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.TrackGroup
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.test.utils.robolectric.TestPlayerRunHelper
import codes.afk.velvet.core.model.PlaybackRequest
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLooper

/** A release whose sound no decoder here can play is never left to play silent without saying so. */
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class AudioSupportTest {
    private val dtsX = TestFormats.audio("eng", MimeTypes.AUDIO_DTS_UHD_P2, channels = 8)
    private val ac4 = TestFormats.audio("fra", MimeTypes.AUDIO_AC4)
    private val eac3 = TestFormats.audio("eng", MimeTypes.AUDIO_E_AC3)

    private fun group(format: Format, support: Int): Tracks.Group =
        Tracks.Group(TrackGroup(format), false, intArrayOf(support), booleanArrayOf(false))

    @Test
    fun `audio is unplayable only when no audio track can play`() {
        val none = Tracks(listOf(group(dtsX, C.FORMAT_UNSUPPORTED_SUBTYPE), group(ac4, C.FORMAT_UNSUPPORTED_TYPE)))
        val one = Tracks(listOf(group(dtsX, C.FORMAT_UNSUPPORTED_SUBTYPE), group(eac3, C.FORMAT_HANDLED)))

        assertEquals(listOf("DTS:X", "Dolby AC-4"), none.unplayableAudio())
        assertEquals(emptyList<String>(), one.unplayableAudio())
    }

    @Test
    fun `a track beyond its decoder's stated limits still plays, as the track selector plays it`() {
        assertEquals(emptyList<String>(), Tracks(listOf(group(eac3, C.FORMAT_EXCEEDS_CAPABILITIES))).unplayableAudio())
    }

    @Test
    fun `media without audio, or with one format twice, is named once or not at all`() {
        val video = group(TestFormats.video, C.FORMAT_HANDLED)
        val twice = Tracks(listOf(group(dtsX, C.FORMAT_UNSUPPORTED_SUBTYPE), group(dtsX, C.FORMAT_UNSUPPORTED_SUBTYPE)))

        assertEquals(emptyList<String>(), Tracks(listOf(video)).unplayableAudio())
        assertEquals(listOf("DTS:X"), twice.unplayableAudio())
    }

    @Test
    fun `the controller's state names the audio that can't play, and the picture plays on`() = runTest {
        val harness =
            ControllerHarness(
                backgroundScope,
                tracks = listOf(TestFormats.video, dtsX),
                unsupportedAudio = setOf(MimeTypes.AUDIO_DTS_UHD_P2),
            )
        harness.controller.prepare(PlaybackRequest(url = "https://cdn.example/movie.mkv", title = "t"))
        TestPlayerRunHelper.runUntilPlaybackState(harness.player, Player.STATE_READY)
        ShadowLooper.idleMainLooper()

        val state = harness.controller.state.value
        assertEquals(listOf("DTS:X"), state.unplayableAudio)
        assertEquals(PlaybackStatus.Ready, state.status)
        assertTrue(harness.logger.lines.any { it.endsWith("no audio track can play here: DTS:X") })
    }

    @Test
    fun `audio that can play raises nothing`() = runTest {
        val harness =
            ControllerHarness(
                backgroundScope,
                tracks = listOf(TestFormats.video, eac3),
                unsupportedAudio = setOf(MimeTypes.AUDIO_DTS_UHD_P2),
            )
        harness.controller.prepare(PlaybackRequest(url = "https://cdn.example/movie.mkv", title = "t"))
        TestPlayerRunHelper.runUntilPlaybackState(harness.player, Player.STATE_READY)
        ShadowLooper.idleMainLooper()

        assertEquals(emptyList<String>(), harness.controller.state.value.unplayableAudio)
    }
}
