package codes.afk.velvet.feature.player

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.feature.player.preview.PhoneSamples
import codes.afk.velvet.feature.player.preview.PlayerSamples
import codes.afk.velvet.feature.player.preview.PreviewLive
import codes.afk.velvet.feature.player.ui.tv.PlayerTvScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

/** How far a scrollable node is scrolled, in pixels. */
private fun androidx.compose.ui.test.SemanticsNodeInteraction.scrolled(): Float =
    fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()

/** The stats on the phone, by touch: a card that scrolls inside itself and keeps the film's gestures out of it. */
class PlayerStatsPhoneTest : PhonePlayerTouchTest() {
    private val card
        get() = compose.onNodeWithTag("player:stats")

    @Test
    fun theCardIs400WideFrom40AndReachesDownTo24AboveTheFootAndHoldsMoreThanItShows() {
        show(PhoneSamples.stats)

        val bounds = card.getBoundsInRoot()
        assertEquals(70f, bounds.top.value, 0.5f)
        assertEquals(393f - 24f, bounds.bottom.value, 0.5f)
        // As far in as the controls (`.pp`: 40).
        assertEquals(40f, bounds.left.value, 0.5f)
        assertEquals(400f, (bounds.right - bounds.left).value, 0.5f)
        assertTrue(card.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].maxValue() > 0f)
    }

    @Test
    @Config(qualifiers = "w700dp-h393dp-land-440dpi")
    fun inANarrowerWindowTheCardTakesAtMostHalfTheRoomRightOfItsMargin() {
        show(PhoneSamples.stats)

        val bounds = card.getBoundsInRoot()
        assertEquals(40f, bounds.left.value, 0.5f)
        assertEquals((700f - 40f) / 2f, (bounds.right - bounds.left).value, 0.5f)
    }

    @Test
    fun aDragInsideTheCardScrollsItAndChangesNoLevelAndSeeksNothing() {
        show(PhoneSamples.stats)

        // The card stands over the left edge, where a drag on the film would change the brightness.
        card.performTouchInput { swipeUp(startY = bottom - 8.dp.toPx(), endY = top + 8.dp.toPx()) }
        compose.waitForIdle()

        assertTrue(card.scrolled() > 0f)
        assertEquals(0.5f, brightness, 0f)
        assertEquals(0.5f, volume, 0f)
        assertTrue(
            recorder.calls.none { it.startsWith("level") || it.startsWith("doubleTap") || it.startsWith("seek") }
        )
    }

    @Test
    fun aTapOnTheCardIsTheFilmsAndBringsTheControls() {
        show(PhoneSamples.stats)

        card.performClick()

        assertEquals(listOf("toggleControls"), recorder.calls)
    }
}

/** The stats on TV, with the remote: reached from the buttons, scrolled with Up and Down, never a trap. */
@OptIn(ExperimentalTestApi::class)
class PlayerStatsTvTest : TvScreenshotTest() {
    private val recorder = RecordingActions()

    private val panel
        get() = compose.onNodeWithTag("player:stats")

    private fun press(key: Key) {
        compose.onRoot().performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }

    @Test
    fun upFromTheButtonsOverTheSeekBarReachesTheStatsAndDownScrollsThem() {
        compose.setContent {
            VelvetTheme(FormFactor.Tv) {
                PlayerTvScreen(PlayerSamples.statsWithControls, PreviewLive(), recorder.actions)
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("player:play-pause").assertIsFocused()

        press(Key.DirectionUp)
        compose.onNodeWithTag("player:scrub").assertIsFocused()
        press(Key.DirectionUp)
        panel.assertIsFocused()
        press(Key.DirectionDown)

        assertTrue(panel.scrolled() > 0f)
        panel.assertIsFocused()
    }

    @Test
    fun downPastTheEndOfTheStatsGoesBackToTheSeekBarAndTheButtons() {
        compose.setContent {
            VelvetTheme(FormFactor.Tv) {
                PlayerTvScreen(PlayerSamples.statsWithControls, PreviewLive(), recorder.actions)
            }
        }
        compose.waitForIdle()
        press(Key.DirectionUp)
        press(Key.DirectionUp)
        panel.assertIsFocused()

        repeat(MORE_PRESSES_THAN_THE_STATS_TAKE) { press(Key.DirectionDown) }

        panel.assertIsNotFocused()
        compose.onNodeWithTag("player:play-pause").assertIsFocused()
    }

    private companion object {
        const val MORE_PRESSES_THAN_THE_STATS_TAKE = 30
    }
}
