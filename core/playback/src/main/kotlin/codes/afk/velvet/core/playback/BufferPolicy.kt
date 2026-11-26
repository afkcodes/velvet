package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.upstream.DefaultAllocator

/**
 * How much the player buffers, tuned for 4K remuxes (60 to 80 Mbit/s, so every buffered second costs 8 to 10 MB) on
 * devices with little memory. Media3 keeps its buffer in the Java heap, so the heap is the limit, not time.
 *
 * - **Size cap:** a third of the app's maximum heap, between 48 and 160 MiB. A Fire TV Stick (about 192 MiB heap) gets
 *   64 MiB: roughly 7 s of a 70 Mbit/s remux, 30 s of 1080p at 15 Mbit/s. Media3's default for 4K is about 138 MiB,
 *   which is most of that heap and invites an out-of-memory kill next to Compose and artwork. Devices with a larger
 *   heap get more, up to 160 MiB (about 18 s of a remux). The cap always wins over the time limits below
 *   (`prioritizeTimeOverSizeThresholds` is false).
 * - **Time window:** load until 60 s are buffered, refill below 30 s. Low-bitrate files ride out a network drop of half
 *   a minute; remuxes are limited by the size cap instead.
 * - **Start and rebuffer:** start after 2 s are buffered (the budget is 3 s to first frame), and after running dry wait
 *   for 5 s so a thin connection doesn't stutter every second.
 * - **No back buffer:** keeping the past would take memory from the forward buffer; a seek back is one range request,
 *   read from the storage buffer when it holds it.
 * - **The storage buffer** ([ReadAhead]) keeps up to 20 minutes more on the device's storage, beyond this one: the
 *   memory buffer refills from there in a moment, so it stays the size it is, and a drop of minutes is ridden out on
 *   storage, not in the heap. The start is unchanged: the read-ahead waits while the player buffers, and the first read
 *   of a file is the same single request as before.
 */
@OptIn(UnstableApi::class)
internal object BufferPolicy {
    const val MIN_BUFFER_MS = 30_000
    const val MAX_BUFFER_MS = 60_000
    const val START_BUFFER_MS = 2_000
    const val REBUFFER_MS = 5_000

    private const val MIB = 1024L * 1024L
    private const val MIN_TARGET_BYTES = 48 * MIB
    private const val MAX_TARGET_BYTES = 160 * MIB
    private const val HEAP_DIVISOR = 3

    fun targetBytes(maxHeapBytes: Long): Int =
        (maxHeapBytes / HEAP_DIVISOR).coerceIn(MIN_TARGET_BYTES, MAX_TARGET_BYTES).toInt()

    /** The load control, keeping the buffer in [allocator] (Media3's default one, held so the stats can read it). */
    fun loadControl(
        maxHeapBytes: Long = Runtime.getRuntime().maxMemory(),
        allocator: DefaultAllocator = DefaultAllocator(true, C.DEFAULT_BUFFER_SEGMENT_SIZE),
    ): DefaultLoadControl =
        DefaultLoadControl.Builder()
            .setAllocator(allocator)
            .setBufferDurationsMs(MIN_BUFFER_MS, MAX_BUFFER_MS, START_BUFFER_MS, REBUFFER_MS)
            .setTargetBufferBytes(targetBytes(maxHeapBytes))
            .setPrioritizeTimeOverSizeThresholds(false)
            .setBackBuffer(0, false)
            .build()
}
