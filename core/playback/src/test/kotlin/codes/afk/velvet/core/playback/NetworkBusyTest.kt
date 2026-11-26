package codes.afk.velvet.core.playback

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.test.utils.FakeDataSource
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * When the network is busy for a title, as the connection's sustained speed (S1) counts it: the read-ahead downloading,
 * or the player loading over the network, never the player loading from the storage buffer.
 */
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class NetworkBusyTest {
    private val parts = EngineParts()
    private val spec = DataSpec(Uri.parse("https://cdn.example/film.mkv"))
    private val network = FakeDataSource()
    private val storage = FakeDataSource()

    @Test
    fun `the player loading over the network keeps it busy, and its idle connection doesn't`() {
        parts.downloads.onTransferStart(network, spec, true)

        assertTrue(parts.networkBusy(playerLoading = true))
        assertFalse(parts.networkBusy(playerLoading = false))

        parts.downloads.onTransferEnd(network, spec, true)
        assertFalse(parts.networkBusy(playerLoading = true))
    }

    @Test
    fun `the player loading from the storage buffer doesn't`() {
        parts.downloads.onTransferStart(storage, spec, false)

        assertFalse(parts.networkBusy(playerLoading = true))
    }

    @Test
    fun `the read-ahead downloading keeps it busy while the player's buffer is full`() {
        parts.readAhead.downloading(connections = 1)

        assertTrue(parts.networkBusy(playerLoading = false))

        parts.readAhead.downloading(connections = 0)
        assertFalse(parts.networkBusy(playerLoading = false))
    }
}
