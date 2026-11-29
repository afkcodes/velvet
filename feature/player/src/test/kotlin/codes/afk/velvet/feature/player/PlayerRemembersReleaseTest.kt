package codes.afk.velvet.feature.player

import codes.afk.velvet.core.addons.Release
import codes.afk.velvet.core.addons.releaseOf
import codes.afk.velvet.core.data.playedReleaseOf
import codes.afk.velvet.core.data.toChosen
import codes.afk.velvet.core.model.PlaybackPreferences
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.testing.addon
import codes.afk.velvet.core.testing.stream
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The player keeps the release a video plays on, as its progress is saved, so a Resume plays it again (not Play's pick
 * of the day): the one chosen in the sources replaces whatever was kept before.
 */
@OptIn(ExperimentalCoroutinesApi::class) // UnconfinedTestDispatcher: every emission is seen
internal class PlayerRemembersReleaseTest : PlayerViewModelTestBase() {
    private val aio = addon("AIOStreams", isAiostreams = true)
    private val remux =
        stream(
            "[TB+] Dune.2021.2160p.UHD.BluRay.REMUX.TrueHD.Atmos",
            url = "https://cdn.example.net/secret/r.mkv",
            bingeGroup = "aio|remux",
            filename = "r.mkv",
        )
    private val webDl =
        stream(
            "[TB+] Dune.2021.2160p.WEB-DL.DDP5.1",
            url = "https://cdn.example.net/secret/w.mkv",
            bingeGroup = "aio|web",
            filename = "w.mkv",
        )

    private fun chooseRelease(stream: Stream, position: Int): Release =
        releaseOf(aio, position, stream, null).also { holder.set(it.toChosen("tt1", "Dune", PlaybackPreferences())) }

    private suspend fun kept() = choices.choices.first().releases["tt1"]

    @Test
    fun `a video that plays keeps the release it plays on, as its progress is saved`() = runPlayerTest {
        val chosen = chooseRelease(remux, position = 1)

        viewModel().state.observe {
            expectMostRecentItem()
            playing(positionMs = 12_000)
            expectMostRecentItem()
            assertNull(kept())

            testScheduler.advanceTimeBy(10_001)

            assertEquals(playedReleaseOf(chosen), kept())
        }
    }

    @Test
    fun `a release chosen anew for the same video replaces the one kept`() = runPlayerTest {
        choices.rememberRelease("tt1", playedReleaseOf(releaseOf(aio, 0, webDl, null)))
        val chosen = chooseRelease(remux, position = 1)

        viewModel().state.observe {
            expectMostRecentItem()
            playing(positionMs = 12_000)
            expectMostRecentItem()
            testScheduler.advanceTimeBy(10_001)

            assertEquals(playedReleaseOf(chosen), kept())
        }
    }

    @Test
    fun `a video that never played keeps nothing`() = runPlayerTest {
        chooseRelease(remux, position = 1)

        viewModel().state.observe {
            expectMostRecentItem()
            testScheduler.advanceTimeBy(30_000)

            assertNull(kept())
        }
    }
}
