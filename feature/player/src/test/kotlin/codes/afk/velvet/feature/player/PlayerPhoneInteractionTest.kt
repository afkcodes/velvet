package codes.afk.velvet.feature.player

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.down
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.up
import codes.afk.velvet.feature.player.preview.PhoneSamples
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The player on the phone, by touch: its controls, gestures, lock, panels and popovers. */
class PlayerPhoneInteractionTest : PhonePlayerTouchTest() {
    @Test
    fun theButtonsOfTheControlsDoWhatTheySay() {
        show(PhoneSamples.playing)

        listOf(
                "player:play-pause",
                "player:seek-back",
                "player:seek-forward",
                "player:pip",
                "player:lock",
                "player:open-episodes",
                "player:open-subtitles",
                "player:open-audio",
                "player:open-speed",
                "player:open-fit",
                "player:next",
                "player:open-menu",
                "player:back",
            )
            .forEach { tap(it) }

        assertEquals(
            listOf(
                "togglePlayPause",
                "seekBy(-10000)",
                "seekBy(10000)",
                "enterPictureInPicture",
                "lock",
                "open(Episodes)",
                "open(Subtitles)",
                "open(Audio)",
                "open(Speed)",
                "open(Fit)",
                "playEpisode(tt11280740:2:4)",
                "open(Menu)",
                "back",
            ),
            recorder.calls,
        )
    }

    @Test
    fun everyButtonOfTheControlsAnswersAThumbIn48DpAndItsDrawingStandsWhereTheMockPutsIt() {
        show(PhoneSamples.playing)
        val tags =
            listOf(
                "player:back",
                "player:pip",
                "player:lock",
                "player:seek-back",
                "player:play-pause",
                "player:seek-forward",
                "player:open-episodes",
                "player:open-subtitles",
                "player:open-audio",
                "player:open-speed",
                "player:open-fit",
                "player:next",
                "player:open-menu",
            )
        tags.forEach { tag ->
            val bounds = compose.onNodeWithTag(tag).getBoundsInRoot()
            assertTrue("$tag is ${bounds.right - bounds.left} wide", (bounds.right - bounds.left).value >= 47.9f)
            assertTrue("$tag is ${bounds.bottom - bounds.top} tall", (bounds.bottom - bounds.top).value >= 47.9f)
        }

        // The 40 dp Back is drawn 44 from the left and 18 from the top (`.ptop`), in its 48 dp target.
        val back = compose.onNodeWithTag("player:back").getBoundsInRoot()
        assertEquals(44f, back.left.value + 4f, 0.3f)
        assertEquals(18f, back.top.value + 4f, 0.3f)
        // The lock is drawn 32 from the right; the picture-in-picture beside it 10 before it.
        val lock = compose.onNodeWithTag("player:lock").getBoundsInRoot()
        val pip = compose.onNodeWithTag("player:pip").getBoundsInRoot()
        assertEquals(32f, (compose.onRoot().getBoundsInRoot().right - lock.right).value + 4f, 0.3f)
        assertEquals(10f, (lock.left - pip.right).value + 8f, 0.3f)
        // The options bar's buttons take the bar's whole height, and the last takes 4 dp of its end.
        val bar = compose.onNodeWithTag("player:options").getBoundsInRoot()
        val more = compose.onNodeWithTag("player:open-menu").getBoundsInRoot()
        assertEquals(bar.top.value, more.top.value, 0.1f)
        assertEquals(bar.bottom.value, more.bottom.value, 0.1f)
        assertEquals(bar.right.value, more.right.value, 0.1f)
    }

    @Test
    fun aFilmHasNoEpisodesAndNoNext() {
        show(PhoneSamples.playing.copy(episode = null, nextEpisode = null))

        compose.onNodeWithTag("player:open-episodes").assertDoesNotExist()
        compose.onNodeWithTag("player:next").assertDoesNotExist()
        compose.onNodeWithTag("player:open-subtitles").assertExists()
    }

    @Test
    fun whileAPopoverIsOpenTheTransportStepsAside() {
        show(PhoneSamples.speed)

        compose.onNodeWithTag("player:play-pause").assertDoesNotExist()
        compose.onNodeWithTag("player:popover").assertExists()
    }

    @Test
    fun aTapOnThePictureShowsOrHidesTheControls() {
        show(PhoneSamples.playing.copy(controlsVisible = false))

        compose.onNodeWithTag("screen:player").performTouchInput { click(Offset(width * 0.7f, height / 2f)) }
        compose.mainClock.advanceTimeBy(DOUBLE_TAP_WAIT_MS)

        assertEquals(listOf("tap(Right)"), recorder.calls)
    }

    @Test
    fun aDoubleTapIsReportedWithTheSideItLandsOn() {
        show(PhoneSamples.playing.copy(controlsVisible = false))

        compose.onNodeWithTag("screen:player").performTouchInput { doubleClick(Offset(width * 0.8f, height / 2f)) }
        compose.onNodeWithTag("screen:player").performTouchInput { doubleClick(Offset(width * 0.2f, height / 2f)) }

        assertEquals(listOf("doubleTap(Right)", "doubleTap(Left)"), recorder.calls)
    }

    @Test
    fun theJumpThatSaysHowFarIsDrawnFromTheState() {
        show(PhoneSamples.jump)

        compose.onNodeWithTag("player:seek-hint").assertExists()
        compose.onNodeWithTag("player:level-hud").assertDoesNotExist()
    }

    @Test
    fun swipingUpAlongTheLeftEdgeRaisesTheBrightness() {
        show(PhoneSamples.playing.copy(controlsVisible = false))

        compose.onNodeWithTag("screen:player").performTouchInput {
            swipe(Offset(width * 0.25f, height * 0.8f), Offset(width * 0.25f, height * 0.4f), durationMillis = 200)
        }

        assertTrue("brightness $brightness", brightness > 0.5f)
        assertEquals(0.5f, volume, 0f)
        assertEquals("level(Brightness)", recorder.calls.last())
    }

    @Test
    fun swipingDownAlongTheRightEdgeLowersTheVolume() {
        show(PhoneSamples.playing.copy(controlsVisible = false))

        compose.onNodeWithTag("screen:player").performTouchInput {
            swipe(Offset(width * 0.75f, height * 0.3f), Offset(width * 0.75f, height * 0.7f), durationMillis = 200)
        }

        assertTrue("volume $volume", volume < 0.5f)
        assertEquals(0.5f, brightness, 0f)
    }

    @Test
    fun swipingAcrossTheMiddleChangesNoLevel() {
        show(PhoneSamples.playing.copy(controlsVisible = false))

        compose.onNodeWithTag("screen:player").performTouchInput {
            swipe(Offset(width * 0.5f, height * 0.8f), Offset(width * 0.5f, height * 0.4f), durationMillis = 200)
        }

        assertEquals(0.5f, brightness, 0f)
        assertEquals(0.5f, volume, 0f)
        assertTrue(recorder.calls.none { it.startsWith("level") })
    }

    @Test
    fun aSwipeInwardFromTheEdgeLikeAndroidsBackChangesNoLevel() {
        show(PhoneSamples.playing.copy(controlsVisible = false))

        // Android's back gesture: inward from the right edge, drifting a little down as a thumb does.
        compose.onNodeWithTag("screen:player").performTouchInput {
            swipe(Offset(width - 2f, height * 0.4f), Offset(width * 0.7f, height * 0.5f), durationMillis = 200)
        }

        assertEquals(0.5f, volume, 0f)
        assertTrue(recorder.calls.none { it.startsWith("level") })
    }

    @Test
    fun tappingTheScrubBarSeeksThere() {
        show(PhoneSamples.playing)

        compose.onNodeWithTag("player:scrub").performTouchInput { click(Offset(width / 2f, height / 2f)) }

        val positionMs = recorder.calls.single { it.startsWith("scrubEnd") }.substringAfter('(').trimEnd(')').toLong()
        assertTrue("seeked to $positionMs", abs(positionMs - (49 * 60_000L + 16_000) / 2) < 1_500)
    }

    @Test
    fun whileLockedATapOnlyShowsTheHint() {
        show(PhoneSamples.locked.copy(lock = LockUi(locked = true)))

        compose.onNodeWithTag("player:lock").assertDoesNotExist()
        compose.onNodeWithTag("player:unlock").assertDoesNotExist()

        compose.onNodeWithTag("player:locked").performClick()
        assertEquals(listOf("toggleControls"), recorder.calls)
    }

    @Test
    fun holdingTheHintPressesAndReleasesTheLock() {
        show(PhoneSamples.locked)

        compose.onNodeWithTag("player:unlock").performTouchInput {
            down(center)
            up()
        }

        assertEquals(listOf("unlockPressed", "unlockReleased"), recorder.calls)
    }

    @Test
    fun aTrackIsChosenFromThePanelAndOffToo() {
        show(PhoneSamples.tracksPanel)

        tap("panel:2-2")
        tap("panel:off")
        tap("panel:1-2")

        assertEquals(listOf("subtitle(2, 2)", "subtitle(null)", "audio(1, 2)"), recorder.calls)
    }

    @Test
    fun thePanelsLinksOpenTheDelays() {
        show(PhoneSamples.tracksPanel)

        compose.onNodeWithText("Subtitle delay").performClick()
        compose.onNodeWithText("Audio delay").performClick()

        assertEquals(listOf("open(SubtitleDelay)", "open(AudioDelay)"), recorder.calls)
    }

    @Test
    fun aTapBesideAPanelOrItsCloseButtonClosesIt() {
        show(PhoneSamples.tracksPanel)

        compose.onNodeWithTag("player:panel-scrim").performTouchInput { click(Offset(10f, 10f)) }
        tap("player:close-panel")

        assertEquals(listOf("closePanel", "closePanel"), recorder.calls)
    }

    @Test
    fun anEpisodeOrASeasonIsChosenFromItsPanel() {
        show(PhoneSamples.episodesPanel)

        tap("player:episode-tt11280740:2:4")
        tap("segment:1")

        assertEquals(listOf("playEpisode(tt11280740:2:4)", "season(1)"), recorder.calls)
    }

    @Test
    fun aSpeedIsChosenAndThePopoverGoes() {
        show(PhoneSamples.speed)

        tap("player:speed-1.5")

        assertEquals(listOf("speed(1.5)", "closePanel"), recorder.calls)
    }

    @Test
    fun aPictureFitIsChosenAndThePopoverGoes() {
        show(PhoneSamples.fit)

        tap("player:fit-Fill")

        assertEquals(listOf("fit(Fill)", "closePanel"), recorder.calls)
    }

    @Test
    fun aSleepTimeIsChosenAndThePopoverGoes() {
        show(PhoneSamples.sleep)

        tap("player:sleep-Minutes30")

        assertEquals(listOf("sleep(Minutes30)", "closePanel"), recorder.calls)
    }

    @Test
    fun moreOpensWhatItLists() {
        show(PhoneSamples.more)

        tap("player:more-sleep")
        tap("player:more-audio-delay")
        tap("player:more-subtitle-delay")
        tap("player:more-stats")
        tap("player:more-about")

        assertEquals(
            listOf("open(Sleep)", "open(AudioDelay)", "open(SubtitleDelay)", "stats", "toggleControls", "open(About)"),
            recorder.calls,
        )
    }

    @Test
    fun aDelayMovesTenMillisecondsATapAndAHundredALongPress() {
        show(PhoneSamples.audioDelay)

        tap("player:delay-Later")
        compose.onNodeWithTag("player:delay-Earlier").performTouchInput { longClick() }

        assertEquals(listOf("audioDelay(1)", "audioDelay(-10)"), recorder.calls)
    }

    @Test
    fun aboutThisReleaseNamesItAndOffersAnother() {
        show(PhoneSamples.about)

        compose.onNodeWithText("Severance.S02E03.2160p.ATVP.WEB-DL.DV.HDR.DDP5.1.Atmos.H.265").assertExists()
        compose.onNodeWithText("AIOStreams").assertExists()
        tap("player:another")

        assertEquals(listOf("another"), recorder.calls)
    }

    private companion object {
        /** Longer than the time a tap waits to see whether a second one follows. */
        const val DOUBLE_TAP_WAIT_MS = 400L
    }
}
