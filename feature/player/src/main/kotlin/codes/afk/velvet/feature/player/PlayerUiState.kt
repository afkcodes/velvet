package codes.afk.velvet.feature.player

import androidx.compose.runtime.Immutable
import codes.afk.velvet.core.playback.TrackId
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** Why playback stopped, in terms the screen words; each says whether trying the same release again may help. */
internal enum class FailureKind(val canRetry: Boolean) {
    /** The connection dropped and the retries ran out. */
    Network(canRetry = true),

    /** The server refused the link or no longer has the file: expired, revoked or removed. */
    SourceUnavailable(canRetry = false),

    /** The file is damaged. */
    CorruptMedia(canRetry = false),

    /** No decoder on this device handles it. */
    UnsupportedFormat(canRetry = false),

    /** A decoder or the audio output failed while running. */
    DecoderFailure(canRetry = true),
    Unknown(canRetry = true),
}

/** Where playback is, as the screen shows it. */
@Immutable
internal sealed interface PlaybackUi {
    /** Resolving the release and where to start; nothing is prepared yet. */
    data object Preparing : PlaybackUi

    /** The chosen release is not in memory (the process died since it was chosen): back to the stream list. */
    data object NoStream : PlaybackUi

    /** Waiting for data: at the start, after a seek, or when the buffer ran dry. [percent] is 0 to 100. */
    data class Buffering(val percent: Int) : PlaybackUi

    data object Playing : PlaybackUi

    data object Paused : PlaybackUi

    data object Ended : PlaybackUi

    data class Failed(val kind: FailureKind) : PlaybackUi
}

/** Which panel is open over the video. */
internal enum class PlayerPanel {
    None,
    Audio,
    Subtitles,
    Menu,
}

/** One choice in a track picker. [id] is null for "Off" in the subtitles. */
@Immutable internal data class TrackRowUi(val id: TrackId?, val label: String, val selected: Boolean)

/** One line of the stats overlay: a [label] and what it says. */
@Immutable internal data class StatRow(val label: String, val value: String)

/** "Resumed at 43:22": offered for a few seconds after playback starts from a saved position. */
@Immutable internal data class ResumeOffer(val positionLabel: String)

/** What the display should match: the video's frame rate and size, once known (TV only acts on it). */
@Immutable internal data class VideoFrame(val frameRate: Float, val widthPx: Int, val heightPx: Int)

@Immutable
internal data class PlayerUiState(
    val title: String,
    /** "S2 · E3 · Live Free and Die" for an episode, once the add-on's detail is known. */
    val episode: String? = null,
    val playback: PlaybackUi = PlaybackUi.Preparing,
    val durationMs: Long? = null,
    val controlsVisible: Boolean = true,
    /** Touches are ignored until the viewer unlocks. */
    val locked: Boolean = false,
    val panel: PlayerPanel = PlayerPanel.None,
    val audioTracks: ImmutableList<TrackRowUi> = persistentListOf(),
    val subtitleTracks: ImmutableList<TrackRowUi> = persistentListOf(),
    /** The selected audio track's label for the chip, or null while the tracks are unknown. */
    val audioLabel: String? = null,
    /** The selected subtitle track's label, or "Off". */
    val subtitleLabel: String = SUBTITLES_OFF,
    val resume: ResumeOffer? = null,
    /** The stats overlay's lines while it is switched on, else null. */
    val stats: ImmutableList<StatRow>? = null,
    val videoFrame: VideoFrame? = null,
) {
    val isPlaying: Boolean
        get() = playback == PlaybackUi.Playing

    companion object {
        const val SUBTITLES_OFF = "Off"
    }
}
