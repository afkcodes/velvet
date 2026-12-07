package codes.afk.velvet.feature.player.preview

import codes.afk.velvet.core.model.PictureFit
import codes.afk.velvet.core.playback.Chapter
import codes.afk.velvet.core.playback.PictureArea
import codes.afk.velvet.core.playback.StyledRun
import codes.afk.velvet.core.playback.SubtitleCue
import codes.afk.velvet.core.playback.TrackId
import codes.afk.velvet.core.ui.sources.SourceFilter
import codes.afk.velvet.feature.player.ChapterJump
import codes.afk.velvet.feature.player.ChaptersUi
import codes.afk.velvet.feature.player.ControlsActions
import codes.afk.velvet.feature.player.FailureKind
import codes.afk.velvet.feature.player.GestureActions
import codes.afk.velvet.feature.player.LeaveActions
import codes.afk.velvet.feature.player.LevelKind
import codes.afk.velvet.feature.player.LockUi
import codes.afk.velvet.feature.player.MomentActions
import codes.afk.velvet.feature.player.PlaybackUi
import codes.afk.velvet.feature.player.PlayerActions
import codes.afk.velvet.feature.player.PlayerPanel
import codes.afk.velvet.feature.player.PlayerUiState
import codes.afk.velvet.feature.player.ResumePrompt
import codes.afk.velvet.feature.player.ScreenSide
import codes.afk.velvet.feature.player.SleepChoice
import codes.afk.velvet.feature.player.SoundUi
import codes.afk.velvet.feature.player.SourcesActions
import codes.afk.velvet.feature.player.StepDownUi
import codes.afk.velvet.feature.player.TrackRowUi
import codes.afk.velvet.feature.player.TransportActions
import codes.afk.velvet.feature.player.TuningActions
import codes.afk.velvet.feature.player.WindowActions
import codes.afk.velvet.feature.player.chapterRowsOf
import codes.afk.velvet.feature.player.ui.phone.Level
import codes.afk.velvet.feature.player.ui.phone.LevelControls
import kotlinx.collections.immutable.persistentListOf

private const val SECOND = 1_000L

private const val MINUTE = 60 * SECOND
internal const val SAMPLE_POSITION_MS = 43 * MINUTE + 22 * SECOND
internal const val SAMPLE_BUFFERED_MS = 45 * MINUTE
internal const val SAMPLE_DURATION_MS = 46 * MINUTE + 12 * SECOND
private const val SAMPLE_BUFFERING_PERCENT = 42
private const val SAMPLE_BRIGHTNESS = 0.6f
private const val SAMPLE_VOLUME = 0.4f
private const val SAMPLE_CHAPTER = 4

/** A 2.39:1 film in a 16:9 frame: its picture is the middle 74 % of the frame's height. */
internal val ScopeInSixteenNine = PictureArea(0f, .128f, 1f, .872f)

private object NoControls : ControlsActions {
    override fun onToggleControls() = Unit

    override fun onInteraction() = Unit

    override fun onOpenPanel(panel: PlayerPanel) = Unit

    override fun onPanelBack() = Unit

    override fun onClosePanel() = Unit

    override fun onToggleStats() = Unit

    override fun onLock() = Unit

    override fun onUnlockPressed() = Unit

    override fun onUnlockReleased() = Unit

    override fun onPictureInPicture(on: Boolean) = Unit
}

private object NoSources : SourcesActions {
    override fun onSourceFilter(filter: SourceFilter) = Unit

    override fun onChooseSource(key: String) = Unit

    override fun onSourcesTouched() = Unit

    override fun onAskSourcesAgain() = Unit
}

private object NoTransport : TransportActions, SourcesActions by NoSources {
    override fun onTogglePlayPause() = Unit

    override fun onSeekBy(deltaMs: Long) = Unit

    override fun onScrubStart() = Unit

    override fun onScrubEnd(positionMs: Long) = Unit

    override fun onScrubCancel() = Unit

    override fun onResume() = Unit

    override fun onStartOver() = Unit

    override fun onRetry() = Unit

    override fun onSelectAudio(id: TrackId) = Unit

    override fun onSelectSubtitle(id: TrackId?) = Unit

    override fun onChapter(jump: ChapterJump) = Unit
}

private object NoMoments : MomentActions {
    override fun onPlayAlternative() = Unit

    override fun onPlayNext() = Unit

    override fun onWatchCredits() = Unit

    override fun onKeepWatching() = Unit

    override fun onStopWatching() = Unit

    override fun onKeepWatchingSilent() = Unit

    override fun onSkip() = Unit

    override fun onStepDown() = Unit

    override fun onPlayEpisode(videoId: String) = Unit

    override fun onSelectSeason(season: Int) = Unit
}

private object NoTuning : TuningActions {
    override fun onSetSpeed(speed: Float) = Unit

    override fun onSetFit(fit: PictureFit) = Unit

    override fun onSetSleep(choice: SleepChoice) = Unit

    override fun onNudgeAudioDelay(steps: Int) = Unit

    override fun onNudgeSubtitleDelay(steps: Int) = Unit

    override fun onSetNightMode(on: Boolean) = Unit

    override fun onSetDialogueBoost(on: Boolean) = Unit
}

private object NoGestures : GestureActions {
    override fun onTap(side: ScreenSide) = Unit

    override fun onDoubleTap(side: ScreenSide) = Unit

    override fun onLevelChange(kind: LevelKind, level: Float) = Unit
}

private object NoLeave : LeaveActions {
    override fun onChooseAnother() = Unit

    override fun onBack() = Unit
}

/** The phone's picture-in-picture window, as a device that has one offers it. */
private object NoWindow : WindowActions {
    override fun onPictureInPicture() = Unit
}

/** Does nothing: a preview shows a screen, it does not use it. Its device has a picture-in-picture window. */
internal val NoActions =
    PlayerActions(NoControls, NoTransport, NoMoments, NoTuning, NoGestures, NoLeave, window = NoWindow)

/** The swipe gestures' levels in a preview: a brightness and a volume that stay where they are. */
internal val SampleLevels = LevelControls(Level({ SAMPLE_BRIGHTNESS }, {}), Level({ SAMPLE_VOLUME }, {}))

/** Invented titles, tracks and numbers for previews and screenshot tests; nothing here is a real link. */
internal object PlayerSamples {
    private val audio =
        persistentListOf(
            TrackRowUi(TrackId(1, 0), "English · Dolby Digital Plus 5.1 · Atmos", selected = true),
            TrackRowUi(TrackId(1, 1), "English · AC-3 5.1", selected = false),
            TrackRowUi(TrackId(1, 2), "French · AC-3 5.1", selected = false),
        )

    private val subtitlesOff =
        persistentListOf(
            TrackRowUi(null, "Off", selected = true),
            TrackRowUi(TrackId(2, 0), "English", selected = false),
            TrackRowUi(TrackId(2, 1), "English · SDH", selected = false),
            TrackRowUi(TrackId(2, 2), "French · Forced", selected = false),
        )

    private val subtitlesEnglish =
        persistentListOf(
            TrackRowUi(null, "Off", selected = false),
            TrackRowUi(TrackId(2, 0), "English", selected = true),
            TrackRowUi(TrackId(2, 1), "English · SDH", selected = false),
            TrackRowUi(TrackId(2, 2), "French · Forced", selected = false),
        )

    val playing =
        PlayerUiState(
            title = "Slow Current",
            episode = "S6 · E4 · Lost & Found",
            playback = PlaybackUi.Playing,
            durationMs = SAMPLE_DURATION_MS,
            audioTracks = audio,
            subtitleTracks = subtitlesOff,
            audioLabel = audio.first().label,
        )

    val withSubtitles =
        playing.copy(controlsVisible = false, subtitleTracks = subtitlesEnglish, subtitleLabel = "English")

    val buffering = playing.copy(playback = PlaybackUi.Buffering(SAMPLE_BUFFERING_PERCENT))
    val bufferingHidden = buffering.copy(controlsVisible = false)
    val paused = playing.copy(playback = PlaybackUi.Paused)
    val preparing = playing.copy(playback = PlaybackUi.Preparing, controlsVisible = false)
    val network = playing.copy(playback = PlaybackUi.Failed(FailureKind.Network))
    val sourceGone = playing.copy(playback = PlaybackUi.Failed(FailureKind.SourceUnavailable))
    val audioPanel = playing.copy(panel = PlayerPanel.Audio)

    /** The audio panel with night mode and dialogue boost both on. */
    val audioPanelSoundOn = audioPanel.copy(sound = SoundUi(nightMode = true, dialogueBoost = true))

    /** The sound goes to the receiver as it is: neither switch can act, and the panel says why. */
    val audioPanelPassedThrough = audioPanel.copy(sound = SoundUi(nightMode = true, passedThrough = true))
    val subtitlesPanel = playing.copy(panel = PlayerPanel.Subtitles)
    val menuPanel = playing.copy(panel = PlayerPanel.Menu)
    val statsOverlay = playing.copy(stats = StatsSamples.televisionStats, controlsVisible = false)

    /** The player stepped down by itself to keep playing: the notice, over the film. */
    val steppedDown = withSubtitles.copy(stepDown = StepDownUi("1080p", sameHeight = false, offered = false))

    /** The step down offered, with the controls up: Up from the seek bar reaches it. */
    val stepDownOffer = playing.copy(stepDown = StepDownUi("1080p", sameHeight = false, offered = true))

    /** The stats with the controls up: Up from the seek bar reaches them, to scroll them. */
    val statsWithControls = statsOverlay.copy(controlsVisible = true)
    val locked = playing.copy(lock = LockUi(locked = true), controlsVisible = false)
    val resumed =
        playing.copy(
            controlsVisible = false,
            resume = ResumePrompt(null, "Slow Current", "You stopped 43 minutes in.", "43:22"),
        )

    /** The episode's file lists its chapters, one of them unnamed; 43:22 is in the fifth. */
    val withChapters =
        playing.copy(
            chapters =
                ChaptersUi(
                    chapterRowsOf(
                        listOf(
                            Chapter(0, "Cold Open"),
                            Chapter(2 * MINUTE + 10 * SECOND, "Opening Titles"),
                            Chapter(14 * MINUTE),
                            Chapter(27 * MINUTE + 30 * SECOND, "Slough House"),
                            Chapter(41 * MINUTE + 5 * SECOND, "The Drop"),
                            Chapter(44 * MINUTE + 50 * SECOND, "End Credits"),
                        )
                    ),
                    current = SAMPLE_CHAPTER,
                )
        )

    /** The chapters' list open on TV, the current one focused. */
    val chaptersPanel = withChapters.copy(panel = PlayerPanel.Chapters)

    /** One line of subtitle, with the emphasis of the file: the name in italics. */
    val cue = SubtitleCue.Text(listOf(StyledRun("Lamb, you were told to wait for "), StyledRun("Coe", italic = true)))
}
