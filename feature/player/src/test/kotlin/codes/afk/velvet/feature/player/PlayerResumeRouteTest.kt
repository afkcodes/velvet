package codes.afk.velvet.feature.player

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.watchedTitle
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Resume asks once: a title page's Resume (or a continue-watching card) opens the phone's player straight into the film
 * from where the viewer stopped, with no second question, while a start that didn't say "resume" still asks. The screen
 * over its ViewModel, "Ask before resuming" on as it is by default.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w873dp-h393dp-land-440dpi")
internal class PlayerResumeRouteTest : PlayerViewModelTestBase() {
    @get:Rule val compose = createComposeRule()

    @After
    fun leave() {
        store.clear()
    }

    private fun open(opened: PlayerRequest) {
        runBlocking {
            progress.record("tt1", watchedTitle("tt1"), position = 10.minutes + 31.seconds, duration = 100.minutes)
        }
        choose()
        val model = viewModel(opened)
        val navigation = PlayerNavigation(onBack = {}, onChooseAnother = {})
        compose.setContent { VelvetTheme(FormFactor.Phone) { PlayerPhone(opened, navigation, viewModel = model) } }
        compose.waitForIdle()
    }

    @Test
    fun aResumeTappedBeforeThePlayerOpenedPlaysFromTheSavedPlaceWithoutAsking() {
        open(request.copy(resume = true))

        compose.onNodeWithTag("player:resume").assertDoesNotExist()
        assertEquals((10 * 60 + 31) * 1_000L, controller.prepared.single().startPositionMs)
        assertEquals(listOf("prepare", "play"), controller.commands)
    }

    @Test
    fun aStartThatDidNotSayResumeStillAsks() {
        open(request)

        compose.onNodeWithTag("player:resume").assertExists()
        compose.onNodeWithTag("player:resume-from").assertExists()
        assertEquals(listOf("prepare"), controller.commands)
    }
}
