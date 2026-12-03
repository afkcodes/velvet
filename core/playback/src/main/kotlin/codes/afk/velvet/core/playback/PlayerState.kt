package codes.afk.velvet.core.playback

/** Where playback is. Exactly one at a time. */
public sealed interface PlaybackStatus {
    /** Nothing is prepared. */
    public data object Idle : PlaybackStatus

    /** Waiting for data: at the start, after a seek, or after the buffer ran dry. [progressPercent] is 0 to 100. */
    public data class Buffering(val progressPercent: Int) : PlaybackStatus

    /** Prepared and waiting for [PlayerController.play]. */
    public data object Ready : PlaybackStatus

    /** Showing and playing. */
    public data object Playing : PlaybackStatus

    /** Paused by the viewer, or held by the system (audio focus lost, output not suitable). */
    public data object Paused : PlaybackStatus

    /** Reached the end. */
    public data object Ended : PlaybackStatus

    /** Playback stopped; [error] says what the viewer can do. The position is kept for [PlayerController.retry]. */
    public data class Error(val error: PlaybackError) : PlaybackStatus
}

/**
 * A part of the media that its container lists: where it starts and, when the file names it, its [title] ("Opening",
 * "End credits"). A chapter without a name is still a chapter; the screens name it by its place.
 */
public data class Chapter(val startMs: Long, val title: String? = null)

/**
 * The media as one file: not a stream that adapts (HLS, DASH), and not a live one. [sizeBytes] is how large its server
 * says it is; null while unknown, and for a file the storage buffer doesn't read.
 */
public data class MediaFile(val sizeBytes: Long?)

/** Everything a screen needs to draw the player, as one immutable value. */
public data class PlayerState(
    val status: PlaybackStatus = PlaybackStatus.Idle,
    /** Length of the media, or null while unknown (and for live streams). */
    val durationMs: Long? = null,
    /** Playable audio tracks, commentary last. Empty until the media's tracks are known. */
    val audioTracks: List<AudioTrackOption> = emptyList(),
    /** Playable subtitle tracks, embedded and external. Empty until the media's tracks are known. */
    val subtitleTracks: List<SubtitleTrackOption> = emptyList(),
    /**
     * The chapters the container lists, in time order, one per start and none at or past the end; empty when it lists
     * none (Matroska and MP4 can), and again as soon as other media is prepared.
     */
    val chapters: List<Chapter> = emptyList(),
    /**
     * The media's audio formats by name ("DTS:X") when none of its audio tracks can play on this device, so the picture
     * plays without sound; empty when one can, or when the media has no audio.
     */
    val unplayableAudio: List<String> = emptyList(),
    /** The picture's width over its height as it is shown (its pixels' own shape applied); null until known. */
    val videoAspectRatio: Float? = null,
    /**
     * The sound goes to the sound system as it is, a bitstream (passthrough to a receiver), so Velvet can't shape it:
     * night mode and dialogue boost do nothing to it. False while it is decoded here, and until its output opens.
     */
    val audioPassthrough: Boolean = false,
    /** The file prepared; null for a stream that adapts or is live. */
    val file: MediaFile? = null,
)

/**
 * Position, buffered position and duration, refreshed a few times a second while collected. Not part of [PlayerState]
 * so a progress bar doesn't recompose the whole player.
 */
public data class PlaybackProgress(val positionMs: Long, val bufferedPositionMs: Long, val durationMs: Long?) {
    internal companion object {
        val Zero = PlaybackProgress(positionMs = 0, bufferedPositionMs = 0, durationMs = null)
    }
}
