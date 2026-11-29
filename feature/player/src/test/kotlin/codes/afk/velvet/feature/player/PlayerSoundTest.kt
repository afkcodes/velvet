package codes.afk.velvet.feature.player

import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.PickedSubtitles
import codes.afk.velvet.core.playback.AudioTrackOption
import codes.afk.velvet.core.playback.PlaybackStatus
import codes.afk.velvet.core.playback.PlayerState
import codes.afk.velvet.core.playback.SubtitleTrackOption
import codes.afk.velvet.core.playback.TrackId
import codes.afk.velvet.core.testing.report
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Night mode and dialogue boost (kept for the device), and the languages picked by hand (kept for the title, every
 * episode of a series sharing them).
 */
internal class PlayerSoundTest : PlayerViewModelTestBase() {
    private val series = PlayerRequest(ContentType.Series, "tt5:1:2", "Severance")

    // --- night mode and dialogue boost
    // --------------------------------------------------------------------------------

    @Test
    fun `night mode and dialogue boost kept for the device reach the engine when the player opens`() = runPlayerTest {
        choices.setNightMode(true)
        choices.setDialogueBoost(true)
        choose()

        viewModel().state.observe {
            val sound = expectMostRecentItem().sound
            assertTrue(sound.nightMode && sound.dialogueBoost)
            val told = controller.adjusted.last()
            assertTrue(told.nightMode && told.dialogueBoost)
        }
    }

    @Test
    fun `a switch turned tells the engine at once and is kept for the device`() = runPlayerTest {
        choose()
        val model = viewModel()
        model.state.observe {
            model.tuning.onSetNightMode(true)
            assertTrue(expectMostRecentItem().sound.nightMode)
            assertTrue(controller.adjusted.last().nightMode)

            model.tuning.onSetDialogueBoost(true)
            model.tuning.onSetNightMode(false)
            val sound = expectMostRecentItem().sound
            assertFalse(sound.nightMode)
            assertTrue(sound.dialogueBoost)
            assertEquals(false to true, controller.adjusted.last().let { it.nightMode to it.dialogueBoost })
        }
        val kept = choices.choices.first()
        assertFalse(kept.nightMode)
        assertTrue(kept.dialogueBoost)
        assertTrue(kept.titles.isEmpty())
    }

    @Test
    fun `the switches say when the sound goes to the sound system as it is`() = runPlayerTest {
        choose()
        val model = viewModel()
        model.state.observe {
            controller.report(PlayerState(PlaybackStatus.Playing, 100_000, audioPassthrough = true))
            assertTrue(expectMostRecentItem().sound.passedThrough)

            controller.report(PlayerState(PlaybackStatus.Playing, 100_000))
            assertFalse(expectMostRecentItem().sound.passedThrough)
        }
    }

    // --- the profile build's listening test
    // ---------------------------------------------------------------------------

    private val handoff =
        object : SoundListeningTest {
            override val name = "Listening test: surround to the system"
            override val line = "5.1 and 7.1 go to the device as they are"
        }

    @Test
    fun `a release offers no listening test, and never asks the engine for one`() = runPlayerTest {
        choose()

        viewModel().state.observe {
            assertNull(expectMostRecentItem().sound.listeningTest)
            assertTrue(controller.adjusted.none { it.handMultichannelToSystem })
        }
    }

    @Test
    fun `the profile build's test is offered off, tells the engine when turned, and is never kept`() = runPlayerTest {
        listeningTest = handoff
        choose()
        val model = viewModel()
        model.state.observe {
            assertEquals(ListeningTestUi(handoff.name, handoff.line), expectMostRecentItem().sound.listeningTest)
            assertTrue(controller.adjusted.none { it.handMultichannelToSystem })

            model.tuning.onSetHandToSystem(true)
            assertEquals(true, expectMostRecentItem().sound.listeningTest?.on)
            assertTrue(controller.adjusted.last().handMultichannelToSystem)
            // Night mode turned meanwhile keeps the test as it is.
            model.tuning.onSetNightMode(true)
            assertTrue(controller.adjusted.last().let { it.nightMode && it.handMultichannelToSystem })

            model.tuning.onSetHandToSystem(false)
            assertEquals(false, expectMostRecentItem().sound.listeningTest?.on)
            assertFalse(controller.adjusted.last().handMultichannelToSystem)
        }
        // A new player starts with it off.
        model.tuning.onSetHandToSystem(true)
        viewModel().state.observe { assertEquals(false, expectMostRecentItem().sound.listeningTest?.on) }
    }

    // --- the languages picked by hand
    // ---------------------------------------------------------------------------------

    private fun tracks() =
        controller.report(
            PlayerState(
                status = PlaybackStatus.Playing,
                durationMs = 100_000,
                audioTracks =
                    listOf(
                        AudioTrackOption(TrackId(1, 0), "English", "eng", false, false, isSelected = true),
                        AudioTrackOption(TrackId(1, 1), "Hindi", "hin", false, false, isSelected = false),
                        AudioTrackOption(TrackId(1, 2), "Track 3", null, false, false, isSelected = false),
                    ),
                subtitleTracks =
                    listOf(
                        SubtitleTrackOption(TrackId(2, 0), "English", "eng", false, false, isSelected = true),
                        SubtitleTrackOption(TrackId(2, 1), "English · Forced", "eng", true, false, false),
                        SubtitleTrackOption(TrackId(2, 2), "Spanish", "spa", false, false, false),
                    ),
            )
        )

    private suspend fun kept() = choices.choices.first().titles["tt5"]

    @Test
    fun `what the defaults chose is never remembered`() = runPlayerTest {
        choose(series.videoId)
        viewModel(series)

        tracks()

        assertNull(kept())
    }

    @Test
    fun `an audio track picked by hand is remembered by its language for the show, until a later pick`() =
        runPlayerTest {
            choose(series.videoId)
            val model = viewModel(series)
            tracks()

            model.transport.onSelectAudio(TrackId(1, 1))
            assertEquals("hin", kept()?.audioLanguage)
            assertTrue("selectAudioTrack(1, 1)" in controller.commands)

            model.transport.onSelectAudio(TrackId(1, 0))
            assertEquals("eng", kept()?.audioLanguage)

            // A track that names no language leaves nothing to go by.
            model.transport.onSelectAudio(TrackId(1, 2))
            assertNull(kept()?.audioLanguage)
        }

    @Test
    fun `subtitles picked by hand are remembered by their language, Off as off, a forced track as off`() =
        runPlayerTest {
            choose(series.videoId)
            val model = viewModel(series)
            tracks()

            model.transport.onSelectSubtitle(TrackId(2, 2))
            assertEquals(PickedSubtitles.InLanguage("spa"), kept()?.subtitles)

            model.transport.onSelectSubtitle(null)
            assertEquals(PickedSubtitles.Off, kept()?.subtitles)

            model.transport.onSelectSubtitle(TrackId(2, 0))
            model.transport.onSelectSubtitle(TrackId(2, 1))
            assertEquals(PickedSubtitles.Off, kept()?.subtitles)
        }

    @Test
    fun `every episode of the show starts with what was picked, its language ahead of Settings'`() = runPlayerTest {
        choices.setAudioLanguage("tt5", "hin")
        choices.setSubtitles("tt5", PickedSubtitles.Off)
        choose(series.videoId)

        viewModel(series)

        val request = controller.prepared.last()
        assertEquals(listOf("hin", "eng", "en"), request.preferredAudioLanguages)
        assertEquals(PickedSubtitles.Off, request.pickedSubtitles)
    }

    @Test
    fun `a title with nothing picked starts as Settings say`() = runPlayerTest {
        choose()

        viewModel()

        val request = controller.prepared.last()
        assertEquals(listOf("eng", "en"), request.preferredAudioLanguages)
        assertNull(request.pickedSubtitles)
    }
}
