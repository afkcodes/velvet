package codes.afk.velvet.core.playback

import codes.afk.velvet.core.model.PictureFit

/** What a video stream says of itself beyond its size: each part null when the stream doesn't say. */
public data class VideoDetails(
    /** The codec string as the container gives it, such as "hvc1.2.4.L153.B0" or "dvhe.08.06". */
    val codecString: String? = null,
    /** The codec's profile, such as "Main 10" or "High". */
    val profile: String? = null,
    /** The codec's level, such as "5.1". */
    val level: String? = null,
    /** "High" for an HEVC or AV1 stream of the high tier; null for the main tier. */
    val tier: String? = null,
    /** Bits per sample of the picture, such as 10. */
    val bitDepth: Int? = null,
    val colour: VideoColour? = null,
    /** The HDR10 static metadata. */
    val mastering: HdrMastering? = null,
    /** The pixels' width over their height when they are not square (anamorphic video). */
    val pixelAspectRatio: Float? = null,
    /** The Dolby Vision level from the codec string, such as 6. */
    val dolbyVisionLevel: Int? = null,
)

/** The colour the picture is encoded in, by its standard names: "BT.2020", "PQ", "Limited". */
public data class VideoColour(val primaries: String?, val transfer: String?, val range: String?)

/**
 * HDR10 static metadata: the mastering display's light in cd/m² (nits), and the brightest pixel (MaxCLL) and brightest
 * frame on average (MaxFALL) of the content. Media3 keeps the mastering light in whole nits, so a black level below
 * half a nit is 0.
 */
public data class HdrMastering(
    val maxNits: Int? = null,
    val minNits: Int? = null,
    val maxContentLight: Int? = null,
    val maxFrameAverageLight: Int? = null,
)

/**
 * A track's bitrate: what the container declares, when it does (MP4 does, Matroska mostly doesn't), and what Velvet
 * measures from the samples it reads.
 */
public data class TrackBitrate(
    val declaredAverageBps: Int? = null,
    val declaredPeakBps: Int? = null,
    val measured: MeasuredBitrate? = null,
)

/**
 * A bitrate measured from a track's samples: their bytes over the media time they span, over about the last 10 s of
 * media read ([recentBps]), since the media was prepared ([averageBps]), and in the fullest whole second ([peakBps]).
 */
public data class MeasuredBitrate(val recentBps: Long?, val averageBps: Long?, val peakBps: Long?)

/** A decoder: whether it runs on hardware (null when the device doesn't say), and how long it took to start. */
public data class DecoderDetails(val hardware: Boolean?, val initMs: Long?)

/** The video decoder's counts since it was enabled. */
public data class FrameCounts(val rendered: Int, val dropped: Int, val skipped: Int, val mostDroppedInARow: Int)

/**
 * The size the picture is drawn at, in the screen's own pixels, as [fit] lays it out: only the picture, without the
 * bars a film was encoded with in its frame ([VideoDiagnostics.pictureAspect]). [barsRemoved] when Fit drew it larger
 * than the frame's own fit to take those bars off the screen.
 */
public data class ShownPicture(
    val widthPx: Int,
    val heightPx: Int,
    val fit: PictureFit,
    val barsRemoved: Boolean = false,
)

/** Where a track stands among the file's tracks of its kind: [number] of [count], from 1. */
public data class TrackPlace(val number: Int, val count: Int)

/** An audio track as the file describes it. */
public data class AudioTrackDetails(
    /** The language's name, such as "English". */
    val language: String?,
    /** The track's title in the file, such as "Surround 7.1". */
    val title: String?,
    /** The codec as the box names it, such as "Dolby Digital Plus" or "Dolby TrueHD". */
    val codecName: String?,
    /** Whether the track carries Dolby Atmos: E-AC-3 JOC, or E-AC-3 or TrueHD whose title says so. */
    val atmos: Boolean,
    /** Bits per sample, known for PCM. */
    val bitDepth: Int?,
    val place: TrackPlace?,
)

/** How the audio output was opened: [sampleRateHz], [channels], and whether it is offloaded or tunneled. */
public data class AudioOutputDetails(
    val sampleRateHz: Int,
    val channels: Int,
    val offload: Boolean,
    val tunneling: Boolean,
)

/** Who mixes decoded sound down to the fewer channels its device takes. */
public enum class Downmixer {
    /** Velvet, in float before the output, to stereo with ITU-R BS.775's Lo/Ro and a limiter: nothing clips. */
    VELVET,
    /** The system, after the output, because its device takes fewer channels than the output was opened with. */
    SYSTEM,

    /**
     * The system's own sound processing, which plays what the device's own Dolby decoder gives it (a phone's Dolby
     * Atmos): it takes every channel the output was opened with, 7.1.4 from an Atmos track, and renders them for the
     * device itself, which is not a mix down to stereo.
     */
    SYSTEM_PROCESSING,
}

/** The kind of device the sound plays on. */
public enum class AudioDevice {
    SPEAKER,
    WIRED,
    BLUETOOTH,
    USB,
    HDMI,
    HDMI_ARC,
    HDMI_EARC,
}

/** The subtitle track shown. */
public data class SubtitleDiagnostics(
    /** What it is, as the subtitle picker says it: "English · SDH · SRT". */
    val label: String,
    /** Its title in the file, when it has one. */
    val title: String?,
    /** True for a file an add-on gave, false for a track inside the video's own file. */
    val external: Boolean,
    val place: TrackPlace,
)

/**
 * Where the media comes from: [host] is the stream link's host alone (its path and query carry debrid tokens and are
 * never kept), a Tailscale host as `tailnet` (it identifies the owner's network); [container] the container's name,
 * such as "Matroska".
 */
public data class SourceDiagnostics(
    val host: String? = null,
    val container: String? = null,
    /** How many tracks of each kind the media has; null until its tracks are known. */
    val tracks: TrackCounts? = null,
)

/** How many tracks of each kind the media has, playable here or not. */
public data class TrackCounts(val video: Int, val audio: Int, val subtitles: Int)

/**
 * The connection and the buffer: the download speed now and on average, the bytes downloaded by this player (its
 * read-ahead's included), the connections its read-ahead downloads over, what is buffered ahead in memory and on
 * storage, the stalls after the first frame and how long the first frame took.
 */
public data class NetworkDiagnostics(
    /**
     * What came from the network over the last few seconds, the player's loads and its read-ahead's over every
     * connection; null while nothing did, and for the first second the stats show.
     */
    val currentBps: Long? = null,
    /** The player's own loads on average, as it estimates them (its read-ahead's are not among them). */
    val averageBps: Long? = null,
    val downloadedBytes: Long = 0,
    val bufferedMs: Long = 0,
    /** The memory the buffer holds; null when it can't be read. */
    val bufferedBytes: Long? = null,
    val stalls: Int = 0,
    val stalledMs: Long = 0,
    /** From prepare to the first frame; null until it is shown. */
    val startupMs: Long? = null,
    /** The start from the viewer's tap to the first frame, step by step; null until the first frame is shown. */
    val start: StartTimeline? = null,
    /** What the storage buffer holds ahead of the player; null for media it doesn't keep, and until measured. */
    val storageAhead: StorageAhead? = null,
    /** The connections the read-ahead downloads over now (parallel downloading); 0 while it isn't downloading. */
    val connections: Int = 0,
    /**
     * Whether parallel downloading is still measuring how many connections the host serves best (its first minute of
     * reading ahead from a host it hasn't learned): the speed it reaches isn't known yet.
     */
    val measuringConnections: Boolean = false,
)

/**
 * What the storage buffer holds ahead of where the player reads: [bytes], and how long they play ([ms]; null while the
 * media's byte rate is unknown).
 */
public data class StorageAhead(val bytes: Long, val ms: Long?)

/** The storage buffer as a whole: what it holds of every film ([usedBytes]) out of its [budgetBytes]. */
public data class StorageDiagnostics(val usedBytes: Long, val budgetBytes: Long)

/** The screen: the display mode it is in, and the HDR formats it accepts (see [hdrShownOn]). */
public data class DisplayDiagnostics(val mode: DisplayModeInfo? = null, val hdrFormats: Set<HdrFormat> = emptySet())

/** The device, such as "POCO 22021211RG", its Android version, and the Media3 version Velvet plays with. */
public data class DeviceDiagnostics(val model: String, val androidVersion: String, val media3Version: String)
