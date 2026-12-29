package codes.afk.velvet.core.playback

/**
 * Live facts about playback for the stats overlay, refreshed about once a second while collected. Everything is what
 * the player knows; a fact it doesn't know is null (or left out), never guessed.
 */
public data class PlaybackDiagnostics(
    val video: VideoDiagnostics? = null,
    val audio: AudioDiagnostics? = null,
    /** The subtitle track shown; null while none is, or while the tracks are not known ([SourceDiagnostics.tracks]). */
    val subtitles: SubtitleDiagnostics? = null,
    val source: SourceDiagnostics = SourceDiagnostics(),
    val network: NetworkDiagnostics = NetworkDiagnostics(),
    val display: DisplayDiagnostics = DisplayDiagnostics(),
    /** The device and the player library; the same for every snapshot. */
    val device: DeviceDiagnostics? = null,
    /** The storage buffer's size and budget; null for media it doesn't keep, and until measured. */
    val storage: StorageDiagnostics? = null,
) {
    internal companion object {
        val Empty = PlaybackDiagnostics()
    }
}

/** What the video decoder is working with. */
public data class VideoDiagnostics(
    /** Codec name such as "HEVC" or "H.264"; a Dolby Vision stream names the codec under its layer. */
    val codec: String,
    val widthPx: Int,
    val heightPx: Int,
    /**
     * Frames per second: an MP4's as Media3 reads it, a Matroska video's from its DefaultDuration or its first samples'
     * times; null while none is known.
     */
    val frameRate: Float?,
    /** The HDR format of the stream, or null for SDR. */
    val hdr: HdrFormat?,
    /**
     * Dolby Vision profile such as "5", "7" or "8.1", from the stream's codec string; null when it isn't Dolby Vision.
     */
    val dolbyVisionProfile: String?,
    /** Name of the decoder in use, such as `c2.amlogic.hevc.decoder`; null before it starts. */
    val decoderName: String?,
    /**
     * True when a Dolby Vision stream plays through a decoder that is not a Dolby Vision one, so its HDR10 (or HLG)
     * base layer is what plays: no Dolby Vision decoder on the device plays the profile, or the screen takes none.
     */
    val baseLayerOnly: Boolean = false,
    /**
     * Set while the stream is converted as it plays so that a Dolby Vision decoder here takes it: profile 7, whose
     * every frame reaches the decoder as profile 8.1. [dolbyVisionProfile] stays the stream's own.
     */
    val dolbyVisionConversion: DolbyVisionConversion? = null,
    /** The stream's codec string, profile and level, bit depth, colour and HDR metadata, as far as it says. */
    val details: VideoDetails = VideoDetails(),
    val bitrate: TrackBitrate = TrackBitrate(),
    /** Whether [decoderName] is a hardware decoder and how long it took to start; null before it starts. */
    val decoder: DecoderDetails? = null,
    /** The decoder's frame counts; null while there is no decoder. */
    val frames: FrameCounts? = null,
    /**
     * The picture's own shape (width over height) when the film was encoded with bars in its frame, such as 2.39 for a
     * scope film stored at 16:9 ([PlayerController.pictureArea]); null when the frame has none, or while that is not
     * known.
     */
    val pictureAspect: Float? = null,
    /** How large the picture is drawn on the screen; null until the screen has laid it out. */
    val shown: ShownPicture? = null,
)

/** How a Dolby Vision stream is converted while it plays. */
public data class DolbyVisionConversion(
    /** The profile the decoder is given, such as "8.1". */
    val toProfile: String,
    /** What converts each frame, with its version, such as "libdovi 3.4.0". */
    val converter: String,
    /** Frames converted since the media was prepared. */
    val framesConverted: Long = 0,
    /** RPUs the converter could not convert since then; their frames played without one. */
    val rpusFailed: Long = 0,
)

/** How Media3's FFmpeg audio decoder names itself: "ffmpeg", the library's version and the codec. */
private const val FFMPEG_DECODER_PREFIX = "ffmpeg"

/** What the audio path is doing. */
public data class AudioDiagnostics(
    /** The stream's codec as engineers name it, such as "E-AC-3", "TrueHD" or "AAC". */
    val codec: String,
    val channels: Int?,
    val sampleRateHz: Int?,
    /** True when the stream goes to the receiver undecoded (the output encoding is not PCM). */
    val isPassthrough: Boolean,
    /** What the audio output was opened with, such as "E-AC-3 JOC" or "PCM 16-bit"; null before it opens. */
    val outputEncoding: String?,
    /**
     * Name of the decoder in use, such as `c2.android.aac.decoder` or `ffmpegLavc60.31.102-eac3`; null when passing
     * through or before it starts.
     */
    val decoderName: String?,
    /**
     * How many channels of decoded sound reach the output device (2 for stereo, 6 for 5.1): those the audio output was
     * opened with, or fewer when the device takes fewer and the system mixes them down. Null when passing through or
     * before the output opens.
     */
    val outputChannels: Int? = null,
    /**
     * Who mixed the decoded sound down to [outputChannels]; null when it reaches the device with all its channels. The
     * system's own processing ([Downmixer.SYSTEM_PROCESSING]) takes them all: [outputChannels] are those it is given.
     */
    val mixedDownBy: Downmixer? = null,
    /**
     * The speakers the decoded output was opened for, from its channel mask: "stereo", "5.1", "7.1.4". Null when
     * passing through or before the output opens.
     */
    val outputLayout: String? = null,
    /**
     * Whether the decoded output has more channels than the track: its decoder rendered more than the track's bed, as a
     * phone's own Dolby decoder renders an Atmos track's objects to 7.1.4.
     */
    val widerThanTrack: Boolean = false,
    /** The track itself: its language, title, codec in words and place among the file's audio tracks. */
    val track: AudioTrackDetails? = null,
    val bitrate: TrackBitrate = TrackBitrate(),
    /** How the audio output was opened; null before it opens. */
    val output: AudioOutputDetails? = null,
    /** The kind of device the sound plays on, when the system says (Android 13 and later). */
    val device: AudioDevice? = null,
    /** Times the audio output ran dry since the media was prepared. */
    val underruns: Int = 0,
) {
    /** True when Velvet's FFmpeg decoder plays the stream: the device has no decoder for it and can't pass it on. */
    public val isFfmpeg: Boolean
        get() = decoderName?.startsWith(FFMPEG_DECODER_PREFIX) == true

    /** True when the device's own Dolby decoder plays the stream (`c2.dolby.eac3.decoder`). */
    public val isDolbyDecoder: Boolean
        get() = isDolbyDecoder(decoderName)
}
