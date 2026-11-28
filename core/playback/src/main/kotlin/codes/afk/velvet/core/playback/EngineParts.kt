package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.upstream.DefaultAllocator
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The parts of one player that its stats read: built with it ([ExoPlayers.create]) and handed to its controller. Each
 * is written where the player works (the loading threads) and read by the stats on the main thread.
 *
 * @property allocator the buffer's memory, so the stats can say how much is buffered.
 * @property downloads the bytes received from the network.
 * @property tracks the measured bitrate of each audio and video track.
 * @property conversion the frames converted from Dolby Vision profile 7.
 * @property cursor where the player reads the media the storage buffer keeps.
 * @property storage what the storage buffer holds ahead of it, as the read-ahead measured it.
 * @property readAhead whether the read-ahead is downloading now.
 * @property start how the start of the media prepared goes, step by step, to its first frame.
 * @property mix whether Velvet mixes the sound down now, and to how many channels ([MixFollowingSink]).
 * @property routes the encoding decoded sound leaves in, and the one the output was opened with ([SoundRoutes]).
 */
@OptIn(UnstableApi::class)
internal class EngineParts(
    val allocator: DefaultAllocator = DefaultAllocator(true, C.DEFAULT_BUFFER_SEGMENT_SIZE),
    val downloads: DownloadMeter = DownloadMeter(),
    val tracks: TrackMeters = TrackMeters(),
    val conversion: ConversionCounts = ConversionCounts(),
    val cursor: ReadCursor = ReadCursor(),
    val storage: StorageReadings = StorageReadings(),
    val readAhead: ReadAheadActivity = ReadAheadActivity(),
    val start: StartTrace = StartTrace(),
    val mix: MixDown = MixDown(),
    val routes: SoundRoutes = SoundRoutes(),
) {
    /**
     * Whether the network is busy for the title now: the read-ahead is downloading, or the player is loading
     * ([playerLoading]) through a network transfer. The player loading from the storage buffer is not: no byte crosses
     * the network then, so a measure of the connection taken "while loading" must not count that time.
     */
    fun networkBusy(playerLoading: Boolean): Boolean =
        readAhead.downloading.value || (playerLoading && downloads.transferring)

    /** New media: what was measured of the media before no longer applies. The downloads count on for the player. */
    fun reset() {
        tracks.clear()
        conversion.reset()
        cursor.reset()
        storage.clear()
    }
}

/**
 * Whether the read-ahead is downloading pieces of the media playing, and over how many [connections] (one a piece). Its
 * bytes count in [EngineParts.downloads] like the player's own, so anything that measures the connection while the
 * player loads counts this time as loading too: the network is busy for the title when the player is loading or this is
 * [downloading].
 */
internal class ReadAheadActivity {
    private val busy = MutableStateFlow(false)

    val downloading: StateFlow<Boolean> = busy.asStateFlow()

    private val plans = AtomicReference<Connections?>(null)

    /** The connections it downloads over now; 0 while it isn't downloading. */
    @Volatile
    var connections: Int = 0
        private set

    /** Whether it is still measuring how many connections its host serves best (parallel downloading's probe). */
    val measuring: Boolean
        get() = plans.get()?.measuring == true

    /** It follows a file over [connections]. */
    fun follows(connections: Connections) = plans.set(connections)

    /** It stopped following over [connections] (another may have started since). */
    fun stopped(connections: Connections) {
        plans.compareAndSet(connections, null)
    }

    /** It downloads over [connections] now (none: it has stopped). */
    fun downloading(connections: Int) {
        this.connections = connections
        busy.value = connections > 0
    }
}

/**
 * What the storage buffer holds for the media playing, as the read-ahead last measured it (on its own thread, so the
 * stats never touch the cache): null while it hasn't, and for media it doesn't keep.
 */
internal class StorageReadings {
    @Volatile var ahead: StorageAhead? = null

    @Volatile var buffer: StorageDiagnostics? = null

    fun clear() {
        ahead = null
        buffer = null
    }
}

/**
 * Counts the bytes the player's HTTP data sources receive from the network, its read-ahead's included; never what is
 * read back from the storage buffer. One add per read, on the loading threads.
 */
@OptIn(UnstableApi::class)
internal class DownloadMeter : TransferListener {
    private val bytes = AtomicLong()
    private val open = AtomicInteger()

    val downloadedBytes: Long
        get() = bytes.get()

    /** Whether a network transfer is open now: a request is being answered, or the player's waits to be read on. */
    val transferring: Boolean
        get() = open.get() > 0

    override fun onTransferInitializing(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) = Unit

    override fun onTransferStart(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) {
        if (isNetwork) open.incrementAndGet()
    }

    override fun onBytesTransferred(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean, bytesTransferred: Int) {
        if (isNetwork) bytes.addAndGet(bytesTransferred.toLong())
    }

    override fun onTransferEnd(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) {
        if (isNetwork) open.decrementAndGet()
    }
}
