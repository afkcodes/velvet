package codes.afk.velvet.feature.player

import androidx.compose.runtime.Immutable
import codes.afk.velvet.core.model.PictureFit
import codes.afk.velvet.core.model.SubtitleStyle
import codes.afk.velvet.core.playback.TrackId
import codes.afk.velvet.core.ui.sources.SourcesUi
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** Why playback stopped, in terms the screen words; each says whether trying the same release again may help. */
internal enum class FailureKind(val canRetry: Boolean) {
    /** The connection dropped and the retries ran out. */
    Network(canRetry = true),

    /** The server no longer accepts the link: a debrid link that expired or was revoked (401, 403, 410). */
    LinkExpired(canRetry = false),

    /** The server answered that the file is not there (404). */
    FileMissing(canRetry = false),

    /** The server refused the link for another reason. */
    SourceUnavailable(canRetry = false),

    /** The file is damaged. */
    CorruptMedia(canRetry = false),

    /** No decoder on this device handles it. */
    UnsupportedFormat(canRetry = false),

    /** A decoder or the audio output failed while running. */
    DecoderFailure(canRetry = true),

    /** Every release the player opened was a placeholder clip ("not available"), and it has no other to open itself. */
    OnlyPlaceholders(canRetry = false),
    Unknown(canRetry = true),
}

/** Where playback is, as the screen shows it. */
@Immutable
internal sealed interface PlaybackUi {
    /** Resolving the release and where to start; nothing is prepared yet. */
    data object Preparing : PlaybackUi

    /** The chosen release is not in memory (the process died since it was chosen): back to the stream list. */
    data object NoStream : PlaybackUi

    /** Filling the buffer before the first frame: the screen shows what is starting. [percent] is 0 to 100. */
    data class Starting(val percent: Int) : PlaybackUi

    /**
     * Waiting for data after the film has been playing: at a seek, or when the buffer ran dry. [percent] is 0 to 100.
     */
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

    /** "More": the sleep timer, the delays, the stats. */
    Menu,
    Episodes,
    Speed,
    Fit,
    Sleep,
    AudioDelay,
    SubtitleDelay,

    /** What the release playing is: its file, size, source and add-on. */
    About,

    /** The video's chapters, to jump to one: the TV's panel, and on the phone a sheet opened from More. */
    Chapters,

    /** Who is in the film or the episode: a sheet opened from More on the phone. */
    Cast,

    /** The releases of what plays, to go on in another. */
    Sources,
}

/**
 * One choice in a track picker. [id] is null for "Off" in the subtitles. [label] says all of it ("English · Dolby
 * Digital Plus 5.1 · Atmos"); a short list shows its [name] ("English") and [tag] ("Atmos").
 */
@Immutable
internal data class TrackRowUi(
    val id: TrackId?,
    val label: String,
    val selected: Boolean,
    val name: String = label,
    val tag: String? = null,
)

/**
 * One line of the stats overlay: a [label] and what it says. A value wraps where it doesn't fit; one that can run long,
 * such as a file name, wraps to [maxLines] at most.
 */
@Immutable internal data class StatRow(val label: String, val value: String, val maxLines: Int = Int.MAX_VALUE)

/** A group of the stats under its [name] ("Video", "Network"). */
@Immutable internal data class StatSection(val name: String, val rows: ImmutableList<StatRow>)

/**
 * What the display should match: the video's frame rate and size, once known (on the phone, while the film is alone).
 */
@Immutable internal data class VideoFrame(val frameRate: Float, val widthPx: Int, val heightPx: Int)

/** Where the sleep timer is. */
internal enum class SleepChoice {
    Off,
    EndOfEpisode,
    Minutes15,
    Minutes30,
    Minutes60,
}

/**
 * What the viewer has set for how the film plays and looks: kept apart from the rest so a panel can read it alone. The
 * delays are in milliseconds, in steps of [DELAY_STEP_MS].
 */
@Immutable
internal data class TuningUi(
    val speed: Float = NORMAL_SPEED,
    val fit: PictureFit = PictureFit.Fit,
    val sleep: SleepChoice = SleepChoice.Off,
    /** Minutes left of a timed sleep timer, rounded up; null for off and for the end of the episode. */
    val sleepMinutesLeft: Int? = null,
    val audioDelayMs: Int = 0,
    val subtitleDelayMs: Int = 0,
    /** Loud scenes evened out; kept for the device. */
    val nightMode: Boolean = false,
    /** Voices raised over music and effects; kept for the device. */
    val dialogueBoost: Boolean = false,
)

/**
 * The sound's two switches as the Audio panel shows them: night mode and dialogue boost as the viewer set them, and
 * whether they can do anything: not while the sound goes to the sound system as it is ([passedThrough]), which says why
 * in one line.
 */
@Immutable
internal data class SoundUi(
    val nightMode: Boolean = false,
    val dialogueBoost: Boolean = false,
    val passedThrough: Boolean = false,
)

/**
 * The player, as the screen draws it. Nothing here carries a stream's link or a manifest URL: a release is named by its
 * badges, its source and its file name.
 */
@Immutable
internal data class PlayerUiState(
    val title: String,
    /** "S2 · E3 · Live Free and Die" for an episode, once the add-on's detail is known. */
    val episode: String? = null,
    val playback: PlaybackUi = PlaybackUi.Preparing,
    val durationMs: Long? = null,
    val controlsVisible: Boolean = true,
    val panel: PlayerPanel = PlayerPanel.None,
    /**
     * The panel [panel] was opened from (More for its rows, Subtitles & Audio for the delays), to which its way back
     * returns; None for a panel opened by itself.
     */
    val panelFrom: PlayerPanel = PlayerPanel.None,
    val audioTracks: ImmutableList<TrackRowUi> = persistentListOf(),
    val subtitleTracks: ImmutableList<TrackRowUi> = persistentListOf(),
    /** The selected audio track's label for the chip, or null while the tracks are unknown. */
    val audioLabel: String? = null,
    /** The selected subtitle track's label, or "Off". */
    val subtitleLabel: String = SUBTITLES_OFF,
    /** The audio playing in a word, for the phone's options bar ("Atmos", "5.1", else its language). */
    val audioWord: String? = null,
    /** The subtitles showing in a word ("English"), or "Off". */
    val subtitleWord: String = SUBTITLES_OFF,
    /** The stats overlay's sections while it is switched on, else null. */
    val stats: ImmutableList<StatSection>? = null,
    val videoFrame: VideoFrame? = null,
    /** What is starting, until the first frame; null once something has played. */
    val starting: StartingUi? = null,
    /** The saved place, offered while the film waits paused on it; null when nothing is offered. */
    val resume: ResumePrompt? = null,
    /** After a release failed: what to say and the next best release; null while playback is not failed. */
    val failure: FailureUi? = null,
    /** None of the release's audio can play here, so the film plays silent: never left unsaid. Null otherwise. */
    val soundNotice: SoundNoticeUi? = null,
    /** The next episode, offered over the credits with its countdown. */
    val upNext: UpNextUi? = null,
    /** After three episodes with no touch: the question before the next one. */
    val stillWatching: StillWatchingUi? = null,
    /** The season's episodes, while the episodes panel is open. */
    val episodes: EpisodesUi? = null,
    /** The releases of what plays, while the Sources panel is open. */
    val sources: SourcesUi? = null,
    val tuning: TuningUi = TuningUi(),
    /** Night mode and dialogue boost, for the Audio panel. */
    val sound: SoundUi = SoundUi(),
    val lock: LockUi = LockUi(),
    /** What the last gesture is changing, for its indicator; null once it fades. */
    val gesture: GestureUi? = null,
    /**
     * "Skip intro" or "Skip recap" while the playhead is inside a chapter of the container named so; null otherwise,
     * and for files without chapters (no other timing source yet).
     */
    val skip: SkipUi? = null,
    /** The notice that the player stepped down to keep playing, or the pill offering to; null otherwise. */
    val stepDown: StepDownUi? = null,
    /** The note that the player went past a placeholder clip to the next release; null otherwise. */
    val placeholderNote: PlaceholderNoteUi? = null,
    /** The video's chapters (marked on the seek bar, listed to jump to) and the one playing; none for most files. */
    val chapters: ChaptersUi = ChaptersUi(),
    /**
     * The episode after this one, by its video id, once the series' episodes are known; null for a film or the last.
     */
    val nextEpisode: String? = null,
    /** What the release playing is; null when the stream list did not say (nothing to tell). */
    val about: ReleaseAboutUi? = null,
    /** Who is in what plays; null without a TMDB token, and for a video TMDB cannot look up. */
    val cast: PlayerCastUi? = null,
    /** The phone's top row: the episode's title over "Severance · S2, E3", or the film's name; null until known. */
    val headline: Headline? = null,
    /**
     * The title's picture (its backdrop), once known, for as long as the player is up: TV focus takes the title's
     * colour from it. Null until the add-on has said, and for a title with none.
     */
    val art: String? = null,
    /** How the viewer wants subtitles to look (Settings, Subtitle style). */
    val subtitleStyle: SubtitleStyle = SubtitleStyle(),
    /** The picture's width over its height, once known: the picture-in-picture window takes its shape. */
    val videoAspect: Float? = null,
    /** The phone's player is in its picture-in-picture window: the picture and its subtitles, nothing else. */
    val pip: Boolean = false,
) {
    val isPlaying: Boolean
        get() = playback == PlaybackUi.Playing

    /** Compatibility for screens that only ask whether touches are ignored. */
    val locked: Boolean
        get() = lock.locked

    companion object {
        const val SUBTITLES_OFF = "Off"
    }
}
