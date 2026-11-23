package codes.afk.velvet.core.playback

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory

/** Builds the ExoPlayer Velvet plays with. */
@OptIn(UnstableApi::class)
internal object ExoPlayers {
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 20_000
    private const val SEEK_INCREMENT_MS = 10_000L

    /**
     * - Hardware decoders come first ([HardwareFirstSelector]) and, when one fails to start, the next decoder is tried
     *   (decoder fallback). A Dolby Vision profile 8 stream on a screen without Dolby Vision plays as its HDR10 base
     *   layer: Media3 picks the HEVC decoder when the display doesn't report Dolby Vision, through this same selector.
     * - Audio is sent to the receiver as it is whenever the device reports it can take the format (Media3's default
     *   audio sink reads the device's capabilities); otherwise it is decoded. Tunneling stays off.
     * - Redirects are followed, including between http and https; debrid links redirect to a CDN.
     * - The picture's frame rate is also offered to the display on Android 11+ (Media3's default strategy, seamless
     *   switches only); [FrameRateMatcher] covers the rest.
     * - The player takes audio focus and pauses when headphones are unplugged.
     */
    fun create(context: Context, headers: StreamHeaders, tuning: PlaybackTuning = PlaybackTuning()): ExoPlayer {
        val http =
            DefaultHttpDataSource.Factory()
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(CONNECT_TIMEOUT_MS)
                .setReadTimeoutMs(READ_TIMEOUT_MS)
        val mediaSources = DefaultMediaSourceFactory(headers.wrap(http)).setLoadErrorHandlingPolicy(RetryPolicy())
        val renderers =
            TunedRenderersFactory(context, tuning)
                .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF)
                .setMediaCodecSelector(HardwareFirstSelector)
                .setEnableDecoderFallback(true)
        return ExoPlayer.Builder(context, renderers)
            .setMediaSourceFactory(mediaSources)
            .setLoadControl(BufferPolicy.loadControl())
            .setAudioAttributes(PlaybackAudio.attributes, /* handleAudioFocus= */ true)
            .setHandleAudioBecomingNoisy(true)
            .setSeekBackIncrementMs(SEEK_INCREMENT_MS)
            .setSeekForwardIncrementMs(SEEK_INCREMENT_MS)
            .build()
    }
}
