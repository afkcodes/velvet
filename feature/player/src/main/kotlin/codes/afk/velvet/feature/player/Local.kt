package codes.afk.velvet.feature.player

import codes.afk.velvet.core.playback.PlaybackStatus
import codes.afk.velvet.core.playback.PlayerState
import codes.afk.velvet.core.ui.sources.SourcesContent

/**
 * The parts of the screen's state the ViewModel's models own, apart from what the engine reports. Every model changes
 * its own fields through [kotlinx.coroutines.flow.MutableStateFlow.update]; the screen's state is built from this and
 * the engine's (see [uiStateOf]).
 */
internal data class Local(
    val controlsVisible: Boolean = true,
    val lock: LockUi = LockUi(),
    val panel: PlayerPanel = PlayerPanel.None,
    /** The panel [panel] was opened from, which its way back returns to; None for a panel opened by itself. */
    val panelFrom: PlayerPanel = PlayerPanel.None,
    val statsOn: Boolean = false,
    val scrubbing: Boolean = false,
    val noStream: Boolean = false,
    val episode: String? = null,
    val videoFrame: VideoFrame? = null,
    /** True once the film has played since it was started: tells "starting" from "buffering". */
    val hasPlayed: Boolean = false,
    val starting: StartingUi? = null,
    val resume: ResumePrompt? = null,
    val failure: FailureUi? = null,
    /** The viewer chose to keep watching a video whose sound can't play here: its notice stays away until the next. */
    val silentAccepted: Boolean = false,
    val upNext: UpNextUi? = null,
    val stillWatching: StillWatchingUi? = null,
    val episodes: EpisodesUi? = null,
    /** The releases of what plays, while the Sources panel is open (see [SourcesModel]). */
    val sources: SourcesContent? = null,
    val tuning: TuningUi = TuningUi(),
    val gesture: GestureUi? = null,
    /** Skip intro or recap, while the playhead is inside such a chapter. */
    val skip: SkipUi? = null,
    /** The video's chapters, and the one the playhead is in (see [ChapterModel]). */
    val chapters: ChaptersUi = ChaptersUi(),
    /** What the viewer answered the resume prompt of the video started last: from where to play it; null before. */
    val answered: StartAt? = null,
    /** What becomes of a placeholder clip the player opened (see [PlaceholderModel]). */
    val placeholder: PlaceholderStage = PlaceholderStage.None,
    /** The note that the player went past one. */
    val placeholderNote: PlaceholderNoteUi? = null,
    /** The step down's notice, or its offer (see [StepDownModel]). */
    val stepDown: StepDownUi? = null,
    /** The last step down made, for the stats. */
    val steppedDown: SteppedDown? = null,
    /** The episode after the one playing, once the series' episodes are known. */
    val next: String? = null,
    /** What the release playing is. */
    val about: ReleaseAboutUi? = null,
    /** Who is in what plays (see [CastModel]). */
    val cast: PlayerCastUi? = null,
    /** The top row's words, once the add-on has said what the video is. */
    val headline: Headline? = null,
    /** The title's picture (its backdrop), once the add-on has said: kept for as long as the player is up. */
    val art: String? = null,
    /** The phone's player is in its picture-in-picture window. */
    val pip: Boolean = false,
    /** How far a refused link has been mended by itself (see [LinkRecoveryModel]). */
    val linkStage: LinkStage = LinkStage.Fresh,
    /** Counts touches, so each one starts the hide timer again and the "still watching?" count over. */
    val interactions: Int = 0,
)

/** No panel open, and none to go back to. */
internal fun Local.closed(): Local = copy(panel = PlayerPanel.None, panelFrom = PlayerPanel.None)

/** Whether the film plays with the controls away, as [engine] reports it: a note over the film is in view then. */
internal fun Local.showsOnlyFilm(engine: PlayerState): Boolean =
    !controlsVisible && engine.status == PlaybackStatus.Playing
