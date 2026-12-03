package codes.afk.velvet.feature.player

import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import codes.afk.velvet.feature.player.preview.PhoneSamples
import org.junit.Assert.assertEquals
import org.junit.Test

/** The player on the phone, by touch: its moments (start, resume, failure, still watching, up next, skip). */
class PlayerPhoneMomentsTest : PhonePlayerTouchTest() {
    @Test
    fun aFailedReleaseOffersTheNextOneAndAnother() {
        show(PhoneSamples.failed)

        tap("player:play-alternative")
        tap("player:another")
        tap("player:back")

        assertEquals(listOf("playAlternative", "open(Sources)", "back"), recorder.calls)
    }

    @Test
    fun aDroppedConnectionOffersTryAgainAndAnother() {
        show(PhoneSamples.dropped)

        tap("player:retry")
        tap("player:another")

        assertEquals(listOf("retry", "open(Sources)"), recorder.calls)
    }

    @Test
    fun soundThatCantPlayHereOffersAnotherReleaseOrKeepWatching() {
        show(PhoneSamples.noSound)

        compose.onNodeWithText("No sound").assertExists()
        compose.onNodeWithText("This release's audio (DTS:X) can't play here.").assertExists()
        tap("player:another")
        tap("player:keep-silent")

        assertEquals(listOf("open(Sources)", "keepWatchingSilent"), recorder.calls)
    }

    @Test
    fun aLinkThatIsGoneWithNothingElseOffersOnlyAnother() {
        show(PhoneSamples.dropped.copy(playback = PlaybackUi.Failed(FailureKind.FileMissing), failure = null))

        compose.onNodeWithTag("player:retry").assertDoesNotExist()
        compose.onNodeWithTag("player:play-alternative").assertDoesNotExist()
        tap("player:another")

        assertEquals(listOf("open(Sources)"), recorder.calls)
    }

    @Test
    fun theResumeOfferStartsOverOrResumes() {
        show(PhoneSamples.resume)

        compose.onNodeWithTag("player:controls").assertDoesNotExist()
        tap("player:start-over")
        tap("player:resume-from")

        assertEquals(listOf("startOver", "resume"), recorder.calls)
    }

    @Test
    fun stillWatchingKeepsWatchingOrLeaves() {
        show(PhoneSamples.stillWatching)

        tap("player:keep-watching")
        tap("player:done")

        assertEquals(listOf("keepWatching", "stopWatching", "back"), recorder.calls)
    }

    @Test
    fun upNextPlaysNowOrWatchesTheCredits() {
        show(PhoneSamples.upNext)

        tap("player:play-next")
        tap("player:watch-credits")

        assertEquals(listOf("playNext", "watchCredits"), recorder.calls)
    }

    @Test
    fun theUpNextCardStepsAsideWhileTheControlsAreUp() {
        show(PhoneSamples.upNext.copy(controlsVisible = true))

        compose.onNodeWithTag("player:up-next").assertDoesNotExist()
        compose.onNodeWithTag("player:next").assertExists()
    }

    @Test
    fun skipIntroSkips() {
        show(PhoneSamples.skipIntro)

        compose.onNodeWithText("Skip intro").assertExists()
        tap("player:skip")

        assertEquals(listOf("skip"), recorder.calls)
    }

    @Test
    fun aRecapChapterOffersSkipRecap() {
        show(PhoneSamples.skipRecap)

        compose.onNodeWithText("Skip recap").assertExists()
    }

    @Test
    fun theSkipPillStepsAsideWhileTheControlsAreUp() {
        show(PhoneSamples.skipIntro.copy(controlsVisible = true))

        compose.onNodeWithTag("player:skip").assertDoesNotExist()
        compose.onNodeWithTag("player:play-pause").assertExists()
    }

    @Test
    fun theStartingScreenSaysWhatIsComingAndLeavesByBack() {
        show(PhoneSamples.starting)

        compose.onNodeWithText("S2, E3 · Who Is Alive?").assertExists()
        compose.onNodeWithText("62%").assertExists()
        tap("player:back")

        assertEquals(listOf("back"), recorder.calls)
    }
}
