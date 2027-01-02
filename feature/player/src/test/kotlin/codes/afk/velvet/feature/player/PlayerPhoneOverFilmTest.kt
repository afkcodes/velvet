package codes.afk.velvet.feature.player

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.player.preview.NoActions
import codes.afk.velvet.feature.player.preview.PhoneSamples
import codes.afk.velvet.feature.player.preview.SampleLevels
import codes.afk.velvet.feature.player.preview.phoneLive
import codes.afk.velvet.feature.player.ui.phone.OverFilm
import codes.afk.velvet.feature.player.ui.phone.PlayerPhoneScreen
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * What the phone's player counts as drawn over its film, which the display's mode follows: everything it shows over the
 * picture, until it has gone; never the picture and its subtitles, and never a lock with its hint away.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w873dp-h393dp-land-440dpi")
internal class PlayerPhoneOverFilmTest {
    @get:Rule val compose = createComposeRule()

    private val over = OverFilm()
    private val alone = PhoneSamples.playing.copy(controlsVisible = false)
    private var state by mutableStateOf(alone)

    private fun show() {
        compose.setContent {
            VelvetTheme(FormFactor.Phone) {
                PlayerPhoneScreen(state, phoneLive(), NoActions, SampleLevels, overFilm = over)
            }
        }
        compose.waitForIdle()
    }

    private fun filmAloneWith(shown: PlayerUiState): Boolean {
        state = shown
        compose.waitForIdle()
        return over.filmAlone
    }

    @Test
    fun `the film playing with nothing over it is alone`() {
        show()

        assertTrue(over.filmAlone)
    }

    @Test
    fun `everything shown over the film counts until it has gone`() {
        show()
        val chrome =
            mapOf(
                "the controls" to alone.copy(controlsVisible = true),
                "a menu" to alone.copy(panel = PlayerPanel.Speed),
                "the stats" to alone.copy(stats = persistentListOf(StatSection("Video", persistentListOf()))),
                "a double tap's jump" to alone.copy(gesture = GestureUi.Seek(ScreenSide.Right, JUMP)),
                "a swipe's level" to alone.copy(gesture = GestureUi.Level(LevelKind.Volume, LEVEL)),
                "the lock's hint" to alone.copy(lock = LockUi(locked = true, hintVisible = true)),
                "the buffer's disc" to alone.copy(playback = PlaybackUi.Buffering(LEVEL)),
                "the picture-in-picture window" to alone.copy(pip = true),
            )
        for ((what, shown) in chrome) {
            assertFalse("$what is over the film", filmAloneWith(shown))
            assertTrue("$what has gone", filmAloneWith(alone))
        }
    }

    @Test
    fun `a locked screen with its hint away is the film alone`() {
        show()

        assertTrue(filmAloneWith(alone.copy(lock = LockUi(locked = true))))
    }

    private companion object {
        const val JUMP = 10
        const val LEVEL = 40
    }
}
