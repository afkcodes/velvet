package codes.afk.velvet.feature.player

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.playback.TrackId
import codes.afk.velvet.core.testing.PhoneLandscapeScreenshotTest
import codes.afk.velvet.feature.player.preview.PlayerSamples
import codes.afk.velvet.feature.player.preview.PreviewLive
import codes.afk.velvet.feature.player.ui.phone.Level
import codes.afk.velvet.feature.player.ui.phone.LevelControls
import codes.afk.velvet.feature.player.ui.phone.PlayerPhoneScreen
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Records what the viewer did on the player, in order. */
internal class RecordingActions {
    val calls = mutableListOf<String>()

    private fun note(call: String) {
        calls += call
    }

    val actions =
        PlayerActions(
            controls =
                object : ControlsActions {
                    override fun onToggleControls() = note("toggleControls")

                    override fun onInteraction() = note("interaction")

                    override fun onOpenPanel(panel: PlayerPanel) = note("open(${panel.name})")

                    override fun onClosePanel() = note("closePanel")

                    override fun onToggleStats() = note("stats")

                    override fun onLock() = note("lock")

                    override fun onUnlock() = note("unlock")
                },
            transport =
                object : TransportActions {
                    override fun onTogglePlayPause() = note("togglePlayPause")

                    override fun onSeekBy(deltaMs: Long) = note("seekBy($deltaMs)")

                    override fun onScrubStart() = note("scrubStart")

                    override fun onScrubEnd(positionMs: Long) = note("scrubEnd($positionMs)")

                    override fun onStartOver() = note("startOver")

                    override fun onRetry() = note("retry")

                    override fun onSelectAudio(id: TrackId) = note("audio(${id.groupIndex}, ${id.trackIndex})")

                    override fun onSelectSubtitle(id: TrackId?) =
                        note("subtitle(${id?.let { "${it.groupIndex}, ${it.trackIndex}" }})")
                },
            leave =
                object : LeaveActions {
                    override fun onChooseAnother() = note("another")

                    override fun onBack() = note("back")
                },
        )
}

/** The player on the phone, by touch. */
class PlayerPhoneInteractionTest : PhoneLandscapeScreenshotTest() {
    private val recorder = RecordingActions()
    private var brightness = 0.5f
    private var volume = 0.5f
    private val levels = LevelControls(Level({ brightness }, { brightness = it }), Level({ volume }, { volume = it }))

    private fun show(state: PlayerUiState) {
        compose.setContent {
            VelvetTheme(FormFactor.Phone) { PlayerPhoneScreen(state, PreviewLive(), recorder.actions, levels) }
        }
        compose.waitForIdle()
    }

    @Test
    fun theButtonsOfTheControlsDoWhatTheySay() {
        show(PlayerSamples.playing)

        compose.onNodeWithTag("player:play-pause").performClick()
        compose.onNodeWithTag("player:seek-back").performClick()
        compose.onNodeWithTag("player:seek-forward").performClick()
        compose.onNodeWithTag("player:lock").performClick()
        compose.onNodeWithTag("player:open-subtitles").performClick()
        compose.onNodeWithTag("player:open-audio").performClick()
        compose.onNodeWithTag("player:open-menu").performClick()
        compose.onNodeWithTag("player:back").performClick()

        assertEquals(
            listOf(
                "togglePlayPause",
                "seekBy(-10000)",
                "seekBy(10000)",
                "lock",
                "open(Subtitles)",
                "open(Audio)",
                "open(Menu)",
                "back",
            ),
            recorder.calls,
        )
    }

    @Test
    fun aTapOnThePictureShowsOrHidesTheControls() {
        show(PlayerSamples.withSubtitles)

        compose.onNodeWithTag("screen:player").performTouchInput { click(center) }
        compose.mainClock.advanceTimeBy(DOUBLE_TAP_WAIT_MS)

        assertEquals(listOf("toggleControls"), recorder.calls)
    }

    @Test
    fun aDoubleTapSeeksTenSecondsOnTheSideItLandsOn() {
        show(PlayerSamples.withSubtitles)

        compose.onNodeWithTag("screen:player").performTouchInput { doubleClick(Offset(width * 0.8f, height / 2f)) }
        compose.onNodeWithTag("screen:player").performTouchInput { doubleClick(Offset(width * 0.2f, height / 2f)) }

        assertEquals(listOf("seekBy(10000)", "seekBy(-10000)"), recorder.calls)
    }

    @Test
    fun aDoubleTapShowsARippleThatSaysHowFar() {
        show(PlayerSamples.withSubtitles)

        compose.onNodeWithTag("screen:player").performTouchInput { doubleClick(Offset(width * 0.8f, height / 2f)) }

        compose.onNodeWithTag("player:seek-hint").assertExists()
    }

    @Test
    fun swipingUpOnTheLeftHalfRaisesTheBrightness() {
        show(PlayerSamples.withSubtitles)

        compose.onNodeWithTag("screen:player").performTouchInput {
            swipe(Offset(width * 0.25f, height * 0.8f), Offset(width * 0.25f, height * 0.4f), durationMillis = 200)
        }

        assertTrue("brightness $brightness", brightness > 0.5f)
        assertEquals(0.5f, volume, 0f)
    }

    @Test
    fun swipingDownOnTheRightHalfLowersTheVolume() {
        show(PlayerSamples.withSubtitles)

        compose.onNodeWithTag("screen:player").performTouchInput {
            swipe(Offset(width * 0.75f, height * 0.3f), Offset(width * 0.75f, height * 0.7f), durationMillis = 200)
        }

        assertTrue("volume $volume", volume < 0.5f)
        assertEquals(0.5f, brightness, 0f)
    }

    @Test
    fun tappingTheScrubBarSeeksThere() {
        show(PlayerSamples.playing)

        compose.onNodeWithTag("player:scrub").performTouchInput { click(Offset(width / 2f, height / 2f)) }

        val positionMs = recorder.calls.single { it.startsWith("scrubEnd") }.substringAfter('(').trimEnd(')').toLong()
        assertTrue("seeked to $positionMs", abs(positionMs - (46 * 60_000L + 12_000) / 2) < 1_500)
    }

    @Test
    fun whileLockedOnlyTheUnlockButtonDoesAnything() {
        show(PlayerSamples.locked)

        compose.onNodeWithTag("player:lock").assertDoesNotExist()
        compose.onNodeWithTag("player:unlock").assertDoesNotExist()

        compose.onNodeWithTag("player:locked").performClick()
        compose.onNodeWithTag("player:unlock").performClick()

        assertEquals(listOf("unlock"), recorder.calls)
    }

    @Test
    fun aTrackIsChosenFromItsPanel() {
        show(PlayerSamples.subtitlesPanel)

        compose.onNodeWithTag("panel:2-1").performClick()

        assertEquals(listOf("subtitle(2, 1)"), recorder.calls)
    }

    @Test
    fun offIsChosenFromThePanelToo() {
        show(PlayerSamples.subtitlesPanel)

        compose.onNodeWithTag("panel:off").performClick()

        assertEquals(listOf("subtitle(null)"), recorder.calls)
    }

    @Test
    fun anAudioTrackIsChosenFromItsPanel() {
        show(PlayerSamples.audioPanel)

        compose.onNodeWithTag("panel:1-2").performClick()

        assertEquals(listOf("audio(1, 2)"), recorder.calls)
    }

    @Test
    fun theMenuTurnsTheStatsOnAndOffersAnotherRelease() {
        show(PlayerSamples.menuPanel)

        compose.onNodeWithTag("panel:stats").performClick()
        compose.onNodeWithTag("panel:another").performClick()

        assertEquals(listOf("stats", "another"), recorder.calls)
    }

    @Test
    fun aTapOutsideAPanelClosesIt() {
        show(PlayerSamples.audioPanel)

        compose.onNodeWithTag("player:panel-scrim").performTouchInput { click(Offset(10f, 10f)) }

        assertEquals(listOf("closePanel"), recorder.calls)
    }

    @Test
    fun anErrorOffersTryAgainAndAnotherRelease() {
        show(PlayerSamples.network)

        compose.onNodeWithTag("player:retry").performClick()
        compose.onNodeWithTag("player:another").performClick()

        assertEquals(listOf("retry", "another"), recorder.calls)
    }

    @Test
    fun aLinkThatIsGoneOffersNoRetry() {
        show(PlayerSamples.sourceGone)

        compose.onNodeWithTag("player:retry").assertDoesNotExist()
        compose.onNodeWithTag("player:another").performClick()

        assertEquals(listOf("another"), recorder.calls)
    }

    @Test
    fun theResumeOfferStartsOver() {
        show(PlayerSamples.resumed)

        compose.onNodeWithTag("player:start-over").performClick()

        assertEquals(listOf("startOver"), recorder.calls)
    }

    private companion object {
        /** Longer than the time a tap waits to see whether a second one follows. */
        const val DOUBLE_TAP_WAIT_MS = 400L
    }
}
