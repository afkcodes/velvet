package codes.afk.velvet.core.playback

/** What the viewer can do about a playback error; the player screen offers exactly these. */
public enum class Recovery {
    /** The same release may well work again: offer "Try again". */
    RETRY,

    /** This release won't play on this device or link: offer the stream picker. */
    CHOOSE_ANOTHER_RELEASE,
}

/** Why playback stopped, in terms a screen can explain. Carries no link or header, so it is safe to log. */
public sealed interface PlaybackError {
    /** What to offer the viewer. */
    public val recovery: Recovery

    /** The connection dropped, timed out or the server failed, and the retries ran out. Position is kept. */
    public data object Network : PlaybackError {
        override val recovery: Recovery = Recovery.RETRY
    }

    /** The server refused or no longer has the file: an expired or revoked link ([httpCode] 401, 403, 404, 410...). */
    public data class SourceUnavailable(val httpCode: Int?) : PlaybackError {
        override val recovery: Recovery = Recovery.CHOOSE_ANOTHER_RELEASE
    }

    /** The file or its manifest is damaged. */
    public data object CorruptMedia : PlaybackError {
        override val recovery: Recovery = Recovery.CHOOSE_ANOTHER_RELEASE
    }

    /**
     * No extractor or decoder on this device handles the stream: a DASH, Smooth Streaming or RTSP link, an exotic
     * container or codec, or a stream beyond what the decoder can do.
     */
    public data object UnsupportedFormat : PlaybackError {
        override val recovery: Recovery = Recovery.CHOOSE_ANOTHER_RELEASE
    }

    /** A decoder or the audio output failed while running; trying again often helps. */
    public data object DecoderFailure : PlaybackError {
        override val recovery: Recovery = Recovery.RETRY
    }

    /** Anything else. */
    public data object Unknown : PlaybackError {
        override val recovery: Recovery = Recovery.RETRY
    }
}
