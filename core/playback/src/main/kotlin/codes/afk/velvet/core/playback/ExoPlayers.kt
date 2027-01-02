package codes.afk.velvet.core.playback

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.ExtractorsFactory
import codes.afk.velvet.core.common.Logger

/** Builds the ExoPlayer Velvet plays with. */
@OptIn(UnstableApi::class)
internal object ExoPlayers {
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 20_000
    private const val SEEK_INCREMENT_MS = 10_000L

    /**
     * The kinds of link (`C.CONTENT_TYPE_*`) the player has a module for: a file in any container, HLS and DASH. Media3
     * finds its modules on the classpath by name and throws when it is handed a kind it has none for (Smooth Streaming,
     * RTSP), so a link is checked with [canPlay] before the player sees it.
     */
    private val playableKinds: Set<Int> by lazy {
        DefaultMediaSourceFactory(DefaultHttpDataSource.Factory()).supportedTypes.toSet()
    }

    /** Whether the player has a module for [item]'s kind of link, as Media3 infers it from the link and its type. */
    fun canPlay(item: MediaItem): Boolean {
        val link = item.localConfiguration ?: return false
        return Util.inferContentTypeForUriAndMimeType(link.uri, link.mimeType) in playableKinds
    }

    /**
     * - Hardware decoders come first ([HardwareFirstSelector]) and, when one fails to start, the next decoder is tried
     *   (decoder fallback). A Dolby Vision profile 8 stream on a screen without Dolby Vision plays as its HDR10 base
     *   layer: Media3 picks the HEVC decoder when the display doesn't report Dolby Vision, through this same selector.
     *   A stream no Dolby Vision decoder here plays does the same, through [VideoRenderer], except profile 7 where a
     *   decoder takes profile 8: its samples are converted to 8.1 between the extractor and the player
     *   ([extractorsFactory]).
     * - Audio is sent to the receiver as it is whenever the device reports it can take the format (Media3's default
     *   audio sink reads the device's capabilities); otherwise it is decoded, by the device's decoders first and by
     *   FFmpeg for what they lack ([renderersFactory]). Tunneling stays off.
     * - Redirects are followed, including between http and https; debrid links redirect to a CDN. Where a link led is
     *   remembered for the process ([redirects]), so later opens of it go straight there.
     * - A file's media is read through the storage buffer ([storage], [StorageReads]); adaptive streams and subtitle
     *   files are not. Without a storage buffer everything comes from the network, as it did before.
     * - The picture's frame rate is also offered to the display on Android 11+ (Media3's default strategy, seamless
     *   switches only); on TV [FrameRateMatcher] covers the rest, and on a phone this vote is all Velvet asks.
     * - The player takes audio focus and pauses when headphones are unplugged.
     * - What the stats read while it plays (the buffer's memory, the bytes downloaded, each track's bitrate, the frames
     *   converted, how the start went) is kept in [parts].
     */
    fun create(
        context: Context,
        headers: StreamHeaders,
        clearKeyDrm: ClearKeyDrmProvider,
        logger: Logger,
        tuning: PlaybackTuning = PlaybackTuning(),
        parts: EngineParts = EngineParts(),
        storage: MediaStorage? = null,
        redirects: RedirectMemory = RedirectMemory(),
    ): ExoPlayer {
        val reads =
            StorageReads(upstream(headers, parts, redirects, logger), storage, parts.cursor, start = parts.start)
        val mediaSources =
            DefaultMediaSourceFactory(reads, extractorsFactory(context, logger, parts))
                .setDrmSessionManagerProvider(clearKeyDrm)
                .setLoadErrorHandlingPolicy(RetryPolicy())
        return ExoPlayer.Builder(context, renderersFactory(context, tuning, logger, parts.mix, parts.routes))
            .setMediaSourceFactory(mediaSources)
            .setLoadControl(BufferPolicy.loadControl(allocator = parts.allocator))
            .setAudioAttributes(PlaybackAudio.attributes, /* handleAudioFocus= */ true)
            .setHandleAudioBecomingNoisy(true)
            .setSeekBackIncrementMs(SEEK_INCREMENT_MS)
            .setSeekForwardIncrementMs(SEEK_INCREMENT_MS)
            .build()
    }

    /**
     * Where every read that needs the network goes, the player's and its read-ahead's: Media3's HTTP source, following
     * redirects and going straight to where a link last led ([redirects], [RedirectingSource]), with the add-on's
     * [headers], its bytes counted by [EngineParts.downloads] and its opens told to [EngineParts.start].
     */
    fun upstream(
        headers: StreamHeaders,
        parts: EngineParts,
        redirects: RedirectMemory,
        logger: Logger,
    ): DataSource.Factory =
        headers.wrap(
            RedirectingSource.Factory(
                http(CONNECT_TIMEOUT_MS, READ_TIMEOUT_MS).setTransferListener(parts.downloads),
                redirects,
                logger,
                parts.start::opened,
            )
        )

    /** Media3's HTTP source as Velvet opens links: following redirects, between http and https too. */
    fun http(connectTimeoutMs: Int, readTimeoutMs: Int): DefaultHttpDataSource.Factory =
        DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(connectTimeoutMs)
            .setReadTimeoutMs(readTimeoutMs)

    /**
     * Media3's extractors for every container, Matroska's reading its chapters Velvet's way and giving each video track
     * the frame rate it declares ([MatroskaChapterExtractor]), with each video track's samples passed through
     * [Profile7TrackOutput]: Dolby Vision profile 7 reaches the decoder as profile 8.1 where a Dolby Vision decoder
     * here takes profile 8 and libdovi (third_party/libdovi) loads. A Matroska video that declares no frame rate is
     * given the one its samples' times show ([FrameRateTrackOutput]). Every audio and video track's samples are
     * measured for the stats ([parts]); the samples themselves are left as the extractor writes them.
     */
    fun extractorsFactory(context: Context, logger: Logger, parts: EngineParts = EngineParts()): ExtractorsFactory =
        PlayerExtractorsFactory(
            ChapterReadingExtractorsFactory(),
            Profile7Conversion.of(context, logger, parts.conversion),
            parts.tracks,
        )

    /**
     * The renderers, in the order the player tries them for a track: the device's own (hardware decoders first, and for
     * audio the receiver through passthrough), then the extensions on the classpath. The one extension is Media3's
     * FFmpeg audio decoder (third_party/ffmpeg), which plays AC-3, E-AC-3, TrueHD and DTS on devices that can neither
     * decode them nor pass them through, such as phones without Dolby or DTS decoders. Every audio renderer writes to
     * the same delayed sink, so the audio delay holds whichever one plays, and Velvet mixes down for whichever one it
     * is as [mix] says, its output opened in the encoding [routes] takes.
     */
    fun renderersFactory(
        context: Context,
        tuning: PlaybackTuning,
        logger: Logger,
        mix: MixDown = MixDown(),
        routes: SoundRoutes = SoundRoutes(),
    ): DefaultRenderersFactory =
        TunedRenderersFactory(context, tuning, logger, mix, routes)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
            .setMediaCodecSelector(HardwareFirstSelector)
            .setEnableDecoderFallback(true)
}
