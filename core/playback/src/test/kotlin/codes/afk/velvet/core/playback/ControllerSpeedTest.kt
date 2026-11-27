package codes.afk.velvet.core.playback

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.test.utils.FakeClock
import androidx.media3.test.utils.FakeDataSource
import androidx.media3.test.utils.TestExoPlayerBuilder
import codes.afk.velvet.core.model.PlaybackRequest
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * The connection's sustained speed (S1) with the storage buffer (S2): the read-ahead's downloads are measured as the
 * player's own loads are, while the player itself, its buffer full, loads nothing.
 */
@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ControllerSpeedTest {
    private val clock = FakeClock(/* isAutoAdvancing= */ false)
    private val parts = EngineParts()
    private val network = FakeDataSource()
    private val spec = DataSpec(Uri.parse("https://cdn.example/film.mkv"))

    /** The speeds the controller samples while [readAheadDownloads] is set, over 14 s of a 25 Mb/s connection. */
    private fun TestScope.samples(readAheadDownloads: Boolean, playing: String? = null): List<Long> {
        val player = TestExoPlayerBuilder(RuntimeEnvironment.getApplication()).setClock(clock).build()
        val controller =
            ExoPlayerController(
                RuntimeEnvironment.getApplication(),
                player,
                StreamHeaders(),
                ClearKeyDrmProvider(),
                backgroundScope,
                RecordingLogger(),
                PlaybackTuning(),
                parts,
            )
        playing?.let { controller.prepare(PlaybackRequest(url = it, title = "Film")) }
        val samples = mutableListOf<Long>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            controller.sustainedSpeed.collect { samples += it }
        }
        parts.readAhead.downloading(connections = if (readAheadDownloads) 1 else 0)
        repeat(SECONDS) {
            clock.advanceTime(MS_PER_SECOND)
            parts.downloads.onBytesTransferred(network, spec, true, BYTES_A_SECOND)
            advanceTimeBy(MS_PER_SECOND)
            runCurrent()
        }
        controller.release()
        return samples
    }

    @Test
    fun `what the read-ahead downloads while the player's buffer is full measures the connection`() = runTest {
        assertEquals(listOf(25_000_000L), samples(readAheadDownloads = true))
    }

    @Test
    fun `with neither the player nor the read-ahead loading, the idle connection is not measured`() = runTest {
        assertEquals(emptyList<Long>(), samples(readAheadDownloads = false))
    }

    @Test
    fun `an adaptive or live stream never measures the connection, as it downloads at its own pace`() = runTest {
        assertEquals(
            emptyList<Long>(),
            samples(readAheadDownloads = true, playing = "https://cdn.example/live/index.m3u8"),
        )
    }

    @Test
    fun `a file measures the connection`() = runTest {
        assertEquals(listOf(25_000_000L), samples(readAheadDownloads = true, playing = "https://cdn.example/film.mkv"))
    }

    private companion object {
        const val SECONDS = 14
        const val MS_PER_SECOND = 1_000L
        const val BYTES_A_SECOND = 25_000_000 / 8
    }
}
