package codes.afk.velvet.feature.player.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import codes.afk.velvet.core.model.PictureFit
import codes.afk.velvet.core.playback.Chapter
import codes.afk.velvet.core.playback.FittedFrame
import codes.afk.velvet.core.playback.PictureArea
import codes.afk.velvet.core.playback.PlaybackProgress
import codes.afk.velvet.core.playback.StyledRun
import codes.afk.velvet.core.playback.SubtitleCue
import codes.afk.velvet.core.playback.SubtitleCues
import codes.afk.velvet.core.playback.TrackId
import codes.afk.velvet.feature.player.ChapterJump
import codes.afk.velvet.feature.player.ChaptersUi
import codes.afk.velvet.feature.player.ControlsActions
import codes.afk.velvet.feature.player.FailureKind
import codes.afk.velvet.feature.player.GestureActions
import codes.afk.velvet.feature.player.LeaveActions
import codes.afk.velvet.feature.player.LevelKind
import codes.afk.velvet.feature.player.ListeningTestUi
import codes.afk.velvet.feature.player.LockUi
import codes.afk.velvet.feature.player.MomentActions
import codes.afk.velvet.feature.player.PlaybackUi
import codes.afk.velvet.feature.player.PlayerActions
import codes.afk.velvet.feature.player.PlayerLive
import codes.afk.velvet.feature.player.PlayerPanel
import codes.afk.velvet.feature.player.PlayerUiState
import codes.afk.velvet.feature.player.ResumePrompt
import codes.afk.velvet.feature.player.ScreenSide
import codes.afk.velvet.feature.player.SleepChoice
import codes.afk.velvet.feature.player.SoundUi
import codes.afk.velvet.feature.player.StepDownUi
import codes.afk.velvet.feature.player.TrackRowUi
import codes.afk.velvet.feature.player.TransportActions
import codes.afk.velvet.feature.player.TuningActions
import codes.afk.velvet.feature.player.WindowActions
import codes.afk.velvet.feature.player.chapterRowsOf
import codes.afk.velvet.feature.player.ui.phone.Level
import codes.afk.velvet.feature.player.ui.phone.LevelControls
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

private const val SECOND = 1_000L
private val FRAME_COLOURS = listOf(Color(0xFF1B3B4B), Color(0xFF2F5560), Color(0xFF0F1D26))

/** A sunlit frame: warm light, a peach glow and a pale sky, about as bright as a film gets. */
private val BRIGHT_FRAME_COLOURS = listOf(Color(0xFFFFF4D6), Color(0xFFFFD2B3), Color(0xFFBFE3F7))

private const val MINUTE = 60 * SECOND
private const val SAMPLE_POSITION_MS = 43 * MINUTE + 22 * SECOND
private const val SAMPLE_BUFFERED_MS = 45 * MINUTE
private const val SAMPLE_DURATION_MS = 46 * MINUTE + 12 * SECOND
private const val SAMPLE_BUFFERING_PERCENT = 42
private const val SAMPLE_BRIGHTNESS = 0.6f
private const val SAMPLE_VOLUME = 0.4f
private const val SAMPLE_CHAPTER = 4

/** Two lights in the made-up frame, so that glass over it has something to blur. */
private fun DrawScope.drawLamps() {
    Lamps.forEach { (x, y, radius) ->
        val centre = Offset(size.width * x, size.height * y)
        drawCircle(
            Brush.radialGradient(listOf(Lamp, Color.Transparent), centre, size.height * radius),
            radius = size.height * radius,
            center = centre,
        )
    }
}

private val Lamp = Color(0xFFE8F1F4).copy(alpha = .55f)
private val Lamps =
    listOf(Triple(.64f, .02f, .08f), Triple(.14f, .46f, .05f), Triple(.82f, .5f, .06f), Triple(.5f, .7f, .22f))

/**
 * A player with nothing behind it: a fixed position and a made-up frame where the video would be, with a few [lamps]
 * lit in it for the phone, whose glass blurs what is under it. With [bars] the frame is a 16:9 one with black bars
 * around its picture, laid out as the player's surface lays the video ([FittedFrame]), so Fit takes them off a screen
 * of another shape.
 */
internal class PreviewLive(
    positionMs: Long = SAMPLE_POSITION_MS,
    bufferedMs: Long = SAMPLE_BUFFERED_MS,
    durationMs: Long = SAMPLE_DURATION_MS,
    cues: List<SubtitleCue> = emptyList(),
    private val lamps: Boolean = false,
    private val bars: PictureArea? = null,
    bright: Boolean = false,
) : PlayerLive {
    private val frame = if (bright) BRIGHT_FRAME_COLOURS else FRAME_COLOURS

    override val progress: StateFlow<PlaybackProgress> =
        MutableStateFlow(PlaybackProgress(positionMs, bufferedMs, durationMs))

    override val cues: StateFlow<SubtitleCues> = MutableStateFlow(SubtitleCues(cues, videoAspectRatio = SAMPLE_ASPECT))

    @Composable
    override fun Video(fit: PictureFit, modifier: Modifier) {
        val picture = bars
        if (picture == null) {
            Box(modifier.background(Brush.linearGradient(frame)).drawBehind { if (lamps) drawLamps() })
        } else {
            FittedFrame(SAMPLE_FRAME, picture, fit, modifier.background(Color.Black)) {
                Spacer(Modifier.fillMaxSize().drawBehind { drawBarredFrame(picture, lamps) })
            }
        }
    }

    /** The made-up frame is drawn by the screen itself, so its copy is simply the frame again. */
    @Composable
    override fun Still(wanted: Boolean, modifier: Modifier) {
        Video(PictureFit.Fit, modifier)
    }

    override val stillReady: Boolean = true

    /** The made-up frame is always there to copy. */
    override fun prepareStill() = Unit

    private companion object {
        const val SAMPLE_ASPECT = 16f / 9f
        val SAMPLE_FRAME = Size(1920f, 1080f)
    }
}

/** A frame of black with its picture (the made-up film) inside [area], as a film with bars in its frame is encoded. */
private fun DrawScope.drawBarredFrame(area: PictureArea, lamps: Boolean) {
    drawRect(Color.Black)
    val left = size.width * area.left
    val top = size.height * area.top
    val right = size.width * area.right
    val bottom = size.height * area.bottom
    clipRect(left, top, right, bottom) {
        drawRect(Brush.linearGradient(FRAME_COLOURS, start = Offset(left, top), end = Offset(right, bottom)))
        if (lamps) drawLamps()
    }
}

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

private object NoTransport : TransportActions {
    override fun onTogglePlayPause() = Unit

    override fun onSeekBy(deltaMs: Long) = Unit

    override fun onScrubStart() = Unit

    override fun onScrubEnd(positionMs: Long) = Unit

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

    override fun onSetHandToSystem(on: Boolean) = Unit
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

    /** The profile build's listening test, offered and on, under night mode and dialogue boost. */
    val audioPanelListeningTest = audioPanel.copy(sound = SoundUi(listeningTest = LISTENING_TEST))
    val subtitlesPanel = playing.copy(panel = PlayerPanel.Subtitles)
    val menuPanel = playing.copy(panel = PlayerPanel.Menu)
    val statsOverlay = playing.copy(stats = StatsSamples.televisionStats, controlsVisible = false)

    /** The player stepped down by itself to keep playing: the notice, over the film. */
    val steppedDown = withSubtitles.copy(stepDown = StepDownUi("1080p", sameHeight = false, offered = false))

    /** The step down offered, with the controls up: Up from the buttons reaches it. */
    val stepDownOffer = playing.copy(stepDown = StepDownUi("1080p", sameHeight = false, offered = true))

    /** The stats with the controls up: Up from the buttons reaches them, to scroll them. */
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

/** The profile build's listening test as its binding words it, on (the samples' own copy; the build's is in app). */
internal val LISTENING_TEST =
    ListeningTestUi(
        "Listening test: surround to the system",
        "5.1 and 7.1 Velvet decodes go to the device as they are, for its own mix, not Velvet's. " +
            "Applies within a second",
        on = true,
    )
