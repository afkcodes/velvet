package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.test.utils.robolectric.TestPlayerRunHelper
import codes.afk.velvet.core.model.PickedSubtitles
import codes.afk.velvet.core.model.PlaybackRequest
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLooper

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class ControllerTracksTest {
    private val tracks =
        listOf(
            TestFormats.video, // group 0
            TestFormats.audio("eng", roles = C.ROLE_FLAG_COMMENTARY), // group 1
            TestFormats.audio("eng"), // group 2
            TestFormats.audio("jpn", MimeTypes.AUDIO_E_AC3_JOC, label = "Japanese"), // group 3
            TestFormats.subtitle("eng"), // group 4
            TestFormats.subtitle("fra"), // group 5
            TestFormats.subtitle("eng", selectionFlags = C.SELECTION_FLAG_FORCED), // group 6
        )

    private val engCommentary = TrackId(1, 0)
    private val engAudio = TrackId(2, 0)
    private val jpnAudio = TrackId(3, 0)
    private val engSubtitle = TrackId(4, 0)
    private val fraSubtitle = TrackId(5, 0)

    private fun TestScope.prepared(
        audioLanguages: List<String> = emptyList(),
        subtitleLanguages: List<String> = emptyList(),
        picked: PickedSubtitles? = null,
    ): ControllerHarness {
        val harness = ControllerHarness(backgroundScope, tracks = tracks)
        harness.controller.prepare(
            PlaybackRequest(
                url = "https://cdn.example/movie.mkv",
                title = "t",
                preferredAudioLanguages = audioLanguages,
                preferredSubtitleLanguages = subtitleLanguages,
                pickedSubtitles = picked,
            )
        )
        harness.untilReady()
        return harness
    }

    // The controller reacts to a tracks change with a command of its own, so one round isn't enough to settle.
    private fun ControllerHarness.settle() {
        repeat(3) {
            TestPlayerRunHelper.runUntilPendingCommandsAreFullyHandled(player)
            ShadowLooper.idleMainLooper()
        }
    }

    private fun ControllerHarness.untilReady() {
        TestPlayerRunHelper.runUntilPlaybackState(player, Player.STATE_READY)
        settle()
    }

    private val ControllerHarness.selectedAudio
        get() = controller.state.value.audioTracks.singleOrNull { it.isSelected }?.id

    private val ControllerHarness.selectedSubtitle
        get() = controller.state.value.subtitleTracks.singleOrNull { it.isSelected }?.id

    @Test
    fun `audio tracks are labelled, with commentary last`() = runTest {
        val labels = prepared().controller.state.value.audioTracks.map { it.label }
        assertEquals(
            listOf(
                "English · Dolby Digital 5.1",
                "Japanese · Dolby Digital Plus 5.1 · Atmos",
                "English · Dolby Digital 5.1 · Commentary",
            ),
            labels,
        )
    }

    @Test
    fun `subtitle tracks are labelled`() = runTest {
        val labels = prepared().controller.state.value.subtitleTracks.map { it.label }
        assertEquals(listOf("English · SRT", "French · SRT", "English · Forced · SRT"), labels)
    }

    @Test
    fun `without preferences the engine's own audio choice stays and only the forced subtitles of its language show`() =
        runTest {
            val h = prepared()
            assertNotNull(h.selectedAudio)
            assertEquals(TrackId(6, 0), h.selectedSubtitle)
        }

    @Test
    fun `the preferred audio language wins over the file's order, and commentary never does`() = runTest {
        assertEquals(engAudio, prepared(audioLanguages = listOf("en")).selectedAudio)
        assertEquals(jpnAudio, prepared(audioLanguages = listOf("ja", "en")).selectedAudio)
    }

    @Test
    fun `foreign audio brings up subtitles in the preferred language`() = runTest {
        val h = prepared(audioLanguages = listOf("jpn"), subtitleLanguages = listOf("eng"))
        assertEquals(jpnAudio, h.selectedAudio)
        assertEquals(engSubtitle, h.selectedSubtitle)
    }

    @Test
    fun `audio in the preferred language shows only forced subtitles`() = runTest {
        val h = prepared(audioLanguages = listOf("eng"), subtitleLanguages = listOf("eng"))
        assertEquals(engAudio, h.selectedAudio)
        assertEquals(TrackId(6, 0), h.selectedSubtitle)
    }

    @Test
    fun `the subtitles picked for the title come up in their language, over English audio in a preferred language`() =
        runTest {
            val h =
                prepared(
                    audioLanguages = listOf("eng"),
                    subtitleLanguages = listOf("eng"),
                    PickedSubtitles.InLanguage("fra"),
                )
            assertEquals(engAudio, h.selectedAudio)
            assertEquals(fraSubtitle, h.selectedSubtitle)
        }

    @Test
    fun `subtitles picked off for the title stay off for foreign audio, the forced ones of its language aside`() =
        runTest {
            val foreign =
                prepared(audioLanguages = listOf("jpn"), subtitleLanguages = listOf("eng"), PickedSubtitles.Off)
            assertEquals(jpnAudio, foreign.selectedAudio)
            assertNull(foreign.selectedSubtitle)

            val english =
                prepared(audioLanguages = listOf("eng"), subtitleLanguages = listOf("eng"), PickedSubtitles.Off)
            assertEquals(TrackId(6, 0), english.selectedSubtitle)
        }

    @Test
    fun `choosing audio brings up subtitles for foreign audio until the viewer chose subtitles`() = runTest {
        val h = prepared(audioLanguages = listOf("eng"), subtitleLanguages = listOf("fra"))
        assertEquals(TrackId(6, 0), h.selectedSubtitle) // the forced English track, for English audio
        h.controller.selectAudioTrack(jpnAudio)
        h.settle()
        assertEquals(jpnAudio, h.selectedAudio)
        assertEquals(fraSubtitle, h.selectedSubtitle) // Japanese audio, French preferred
    }

    @Test
    fun `the viewer's subtitle choice stands when the audio changes`() = runTest {
        val h = prepared(audioLanguages = listOf("eng"), subtitleLanguages = listOf("fra"))
        h.controller.selectSubtitleTrack(null)
        h.settle()
        assertNull(h.selectedSubtitle)
        h.controller.selectAudioTrack(jpnAudio)
        h.settle()
        assertNull(h.selectedSubtitle)
    }

    @Test
    fun `the viewer can pick any subtitle and turn them off`() = runTest {
        val h = prepared()
        h.controller.selectSubtitleTrack(fraSubtitle)
        h.settle()
        assertEquals(fraSubtitle, h.selectedSubtitle)
        h.controller.selectSubtitleTrack(null)
        h.settle()
        assertNull(h.selectedSubtitle)
    }

    @Test
    fun `the viewer's audio choice stands over the preferred language`() = runTest {
        val h = prepared(audioLanguages = listOf("eng"))
        h.controller.selectAudioTrack(engCommentary)
        h.settle()
        assertEquals(engCommentary, h.selectedAudio)
    }

    @Test
    fun `selecting a track that does not exist changes nothing`() = runTest {
        val h = prepared()
        val before = h.controller.state.value
        h.controller.selectAudioTrack(TrackId(40, 0))
        h.controller.selectAudioTrack(TrackId(2, 9))
        h.controller.selectSubtitleTrack(TrackId(-1, 0))
        h.settle()
        assertEquals(before.audioTracks, h.controller.state.value.audioTracks)
        assertEquals(before.subtitleTracks, h.controller.state.value.subtitleTracks)
    }

    @Test
    fun `tracks reset when new media is prepared`() = runTest {
        val h = prepared(audioLanguages = listOf("jpn"))
        h.controller.selectAudioTrack(engAudio)
        h.settle()
        h.controller.prepare(
            PlaybackRequest("https://cdn.example/next.mkv", "t2", preferredAudioLanguages = listOf("jpn"))
        )
        h.untilReady()
        assertEquals(jpnAudio, h.selectedAudio)
    }
}
