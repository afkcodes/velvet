package codes.afk.velvet.feature.player

import codes.afk.velvet.core.testing.watchedTitle
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Resume asks once: a player opened by a tap that said Resume plays from the saved place without a second question,
 * though "Ask before resuming" is on (its default). The starts that still ask are in [PlayerPlaybackTest]'s resume
 * part.
 */
@OptIn(ExperimentalCoroutinesApi::class) // UnconfinedTestDispatcher: every emission is seen
internal class PlayerResumeOnceTest : PlayerViewModelTestBase() {
    @Test
    fun `a Resume tapped before the player opened plays from the saved place at once, asking nothing more`() =
        runPlayerTest {
            // "Ask before resuming" is on (the default): the tap on Resume was the answer.
            progress.record("tt1", watchedTitle("tt1"), position = 10.minutes + 31.seconds, duration = 100.minutes)
            choose()

            viewModel(request.copy(resume = true)).state.observe {
                val state = expectMostRecentItem()
                assertEquals((10 * 60 + 31) * 1_000L, controller.prepared.single().startPositionMs)
                assertEquals(listOf("prepare", "play"), controller.commands)
                assertNull(state.resume)
            }
        }

    @Test
    fun `a Resume tapped for a video with no saved place starts at 0 and plays`() = runPlayerTest {
        choose()

        viewModel(request.copy(resume = true)).state.observe {
            assertNull(expectMostRecentItem().resume)
            assertEquals(0L, controller.prepared.single().startPositionMs)
            assertEquals(listOf("prepare", "play"), controller.commands)
        }
    }
}
