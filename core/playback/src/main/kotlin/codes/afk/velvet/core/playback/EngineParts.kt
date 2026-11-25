package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.upstream.DefaultAllocator
import java.util.concurrent.atomic.AtomicLong

/**
 * The parts of one player that its stats read: built with it ([ExoPlayers.create]) and handed to its controller. Each
 * is written where the player works (the loading threads) and read by the stats on the main thread.
 *
 * @property allocator the buffer's memory, so the stats can say how much is buffered.
 * @property downloads the bytes received from the network.
 * @property tracks the measured bitrate of each audio and video track.
 * @property conversion the frames converted from Dolby Vision profile 7.
 */
@OptIn(UnstableApi::class)
internal class EngineParts(
    val allocator: DefaultAllocator = DefaultAllocator(true, C.DEFAULT_BUFFER_SEGMENT_SIZE),
    val downloads: DownloadMeter = DownloadMeter(),
    val tracks: TrackMeters = TrackMeters(),
    val conversion: ConversionCounts = ConversionCounts(),
) {
    /** New media: what was measured of the media before no longer applies. The downloads count on for the player. */
    fun reset() {
        tracks.clear()
        conversion.reset()
    }
}

/**
 * Counts the bytes the player's HTTP data sources receive from the network. One add per read, on the loading thread.
 */
@OptIn(UnstableApi::class)
internal class DownloadMeter : TransferListener {
    private val bytes = AtomicLong()

    val downloadedBytes: Long
        get() = bytes.get()

    override fun onTransferInitializing(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) = Unit

    override fun onTransferStart(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) = Unit

    override fun onBytesTransferred(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean, bytesTransferred: Int) {
        if (isNetwork) bytes.addAndGet(bytesTransferred.toLong())
    }

    override fun onTransferEnd(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) = Unit
}
