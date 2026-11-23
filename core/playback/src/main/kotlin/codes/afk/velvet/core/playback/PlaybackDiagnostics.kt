package codes.afk.velvet.core.playback

/** What the video decoder is working with, for the stats overlay. */
public data class VideoDiagnostics(
    /** Codec name such as "HEVC" or "H.264"; a Dolby Vision stream names the codec under its layer. */
    val codec: String,
    val widthPx: Int,
    val heightPx: Int,
    val frameRate: Float?,
    /** The HDR format of the stream, or null for SDR. */
    val hdr: HdrFormat?,
    /**
     * Dolby Vision profile such as "5", "7" or "8.1", from the stream's codec string; null when it isn't Dolby Vision.
     */
    val dolbyVisionProfile: String?,
    /** The bitrate the container declares, in bits per second; null when it doesn't say. */
    val declaredBitrate: Int?,
    /** Name of the decoder in use, such as `c2.amlogic.hevc.decoder`; null before it starts. */
    val decoderName: String?,
)

/** What the audio path is doing, for the stats overlay. */
public data class AudioDiagnostics(
    /** Codec name such as "Dolby TrueHD" or "AAC". */
    val codec: String,
    val channels: Int?,
    val sampleRateHz: Int?,
    /** True when the stream goes to the receiver undecoded (the output encoding is not PCM). */
    val isPassthrough: Boolean,
    /** What the audio output was opened with, such as "E-AC-3 JOC" or "PCM 16-bit"; null before it opens. */
    val outputEncoding: String?,
    /** Name of the decoder in use; null when passing through or before it starts. */
    val decoderName: String?,
)

/** Live facts about playback, refreshed about once a second while collected. */
public data class PlaybackDiagnostics(
    val video: VideoDiagnostics?,
    val audio: AudioDiagnostics?,
    /** Download throughput estimate right now, in bits per second; null until something was downloaded. */
    val currentBitrateBps: Long?,
    /** Average download throughput since the media was prepared, in bits per second. */
    val averageBitrateBps: Long?,
    /** How much is buffered ahead of the position. */
    val bufferedDurationMs: Long,
    /** Video frames dropped since the media was prepared. */
    val droppedFrames: Int,
    /** The display mode in use right now. */
    val displayMode: DisplayModeInfo?,
    /** The HDR formats the connected screen accepts; see [hdrShownOn] for what a stream becomes on it. */
    val displayHdrFormats: Set<HdrFormat> = emptySet(),
) {
    internal companion object {
        val Empty =
            PlaybackDiagnostics(
                video = null,
                audio = null,
                currentBitrateBps = null,
                averageBitrateBps = null,
                bufferedDurationMs = 0,
                droppedFrames = 0,
                displayMode = null,
            )
    }
}
