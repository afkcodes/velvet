package codes.afk.velvet.feature.player.preview

import codes.afk.velvet.core.model.PictureFit
import codes.afk.velvet.core.playback.Chapter
import codes.afk.velvet.core.playback.PictureArea
import codes.afk.velvet.core.playback.SubtitleCue
import codes.afk.velvet.core.playback.TrackId
import codes.afk.velvet.core.ui.FileSize
import codes.afk.velvet.feature.player.AlternativeUi
import codes.afk.velvet.feature.player.ChaptersUi
import codes.afk.velvet.feature.player.EpisodeRowUi
import codes.afk.velvet.feature.player.EpisodeState
import codes.afk.velvet.feature.player.EpisodesUi
import codes.afk.velvet.feature.player.FailureKind
import codes.afk.velvet.feature.player.FailureUi
import codes.afk.velvet.feature.player.GestureUi
import codes.afk.velvet.feature.player.Headline
import codes.afk.velvet.feature.player.LevelKind
import codes.afk.velvet.feature.player.LockUi
import codes.afk.velvet.feature.player.PlaybackUi
import codes.afk.velvet.feature.player.PlayerPanel
import codes.afk.velvet.feature.player.PlayerUiState
import codes.afk.velvet.feature.player.ReleaseAboutUi
import codes.afk.velvet.feature.player.ReleaseUi
import codes.afk.velvet.feature.player.ResumePrompt
import codes.afk.velvet.feature.player.ScreenSide
import codes.afk.velvet.feature.player.SkipKind
import codes.afk.velvet.feature.player.SkipUi
import codes.afk.velvet.feature.player.SoundNoticeUi
import codes.afk.velvet.feature.player.SoundUi
import codes.afk.velvet.feature.player.StartingUi
import codes.afk.velvet.feature.player.StepDownUi
import codes.afk.velvet.feature.player.StillWatchingUi
import codes.afk.velvet.feature.player.TrackRowUi
import codes.afk.velvet.feature.player.TuningUi
import codes.afk.velvet.feature.player.UpNextUi
import codes.afk.velvet.feature.player.chapterRowsOf
import kotlinx.collections.immutable.persistentListOf

private const val SECOND = 1_000L
private const val MINUTE = 60 * SECOND

/** The mock's frame: 18:12 into an episode of 49:16 (31:04 left), 52 % of it buffered. */
private const val MOCK_POSITION_MS = 18 * MINUTE + 12 * SECOND
private const val MOCK_DURATION_MS = 49 * MINUTE + 16 * SECOND
private const val MOCK_BUFFERED_MS = MOCK_DURATION_MS * 52 / 100

/** Where the credits roll under the up-next card: 92 % of the way. */
private const val CREDITS_POSITION_MS = MOCK_DURATION_MS * 92 / 100

/**
 * The phone's made-up film, where the mock has it (or [inTheCredits]): lit, so the glass has something to blur. With
 * [bars], encoded with black bars around its picture in a 16:9 frame; [bright], a sunlit frame, nearly white.
 */
internal fun phoneLive(
    vararg cues: SubtitleCue,
    inTheCredits: Boolean = false,
    bars: PictureArea? = null,
    bright: Boolean = false,
): PreviewLive =
    PreviewLive(
        if (inTheCredits) CREDITS_POSITION_MS else MOCK_POSITION_MS,
        MOCK_BUFFERED_MS,
        MOCK_DURATION_MS,
        cues.toList(),
        lamps = true,
        bars = bars,
        bright = bright,
    )

/**
 * The phone player's states with the mock's own words and numbers (`player2-body.html`): an episode of a series, its
 * tracks, the moments. Invented for previews and screenshot tests; nothing here is a real link.
 */
internal object PhoneSamples {
    private val badges = persistentListOf("4K", "Dolby Vision", "Atmos")

    private val subtitles =
        persistentListOf(
            TrackRowUi(null, "Off", selected = false),
            TrackRowUi(TrackId(2, 0), "English · SRT", selected = true, name = "English"),
            TrackRowUi(TrackId(2, 1), "English · SDH · SRT", selected = false, name = "English", tag = "SDH"),
            TrackRowUi(TrackId(2, 2), "Español · SRT", selected = false, name = "Español"),
            TrackRowUi(TrackId(2, 3), "Français · SRT", selected = false, name = "Français"),
        )

    private val audio =
        persistentListOf(
            TrackRowUi(TrackId(1, 0), "English · Dolby Digital Plus 5.1 · Atmos", true, "English", "Atmos"),
            TrackRowUi(TrackId(1, 1), "English · Dolby Digital 5.1", false, "English", "5.1"),
            TrackRowUi(TrackId(1, 2), "English · AAC 2.0", false, "English", "Stereo"),
            TrackRowUi(TrackId(1, 3), "Audio description", false, "Audio description"),
            TrackRowUi(TrackId(1, 4), "Commentary", false, "Commentary"),
        )

    val playing =
        PlayerUiState(
            title = "Severance",
            episode = "S2 · E3 · Who Is Alive?",
            headline = Headline("Who Is Alive?", "Severance · S2, E3"),
            playback = PlaybackUi.Playing,
            durationMs = MOCK_DURATION_MS,
            audioTracks = audio,
            subtitleTracks = subtitles,
            audioLabel = audio.first().label,
            subtitleLabel = "English · SRT",
            audioWord = "Atmos",
            subtitleWord = "English",
            nextEpisode = "tt11280740:2:4",
            about =
                ReleaseAboutUi(
                    badges,
                    "Severance.S02E03.2160p.ATVP.WEB-DL.DV.HDR.DDP5.1.Atmos.H.265",
                    FileSize("14.2", "GB"),
                    "RealDebrid",
                    "AIOStreams",
                ),
        )

    val paused = playing.copy(playback = PlaybackUi.Paused)

    /** The episode's file lists its chapters, one of them unnamed; the mock's 18:12 is in the fourth. */
    private val chapters =
        chapterRowsOf(
            listOf(
                Chapter(0, "Previously on Severance"),
                Chapter(MINUTE + 35 * SECOND, "Opening Titles"),
                Chapter(9 * MINUTE),
                Chapter(17 * MINUTE + 4 * SECOND, "The Break Room"),
                Chapter(31 * MINUTE + 40 * SECOND, "Woe's Hollow"),
                Chapter(46 * MINUTE + 50 * SECOND, "End Credits"),
            )
        )

    val withChapters = playing.copy(chapters = ChaptersUi(chapters, CURRENT_CHAPTER))
    val moreWithChapters = withChapters.copy(panel = PlayerPanel.Menu)

    /** The episode's chapters opened from More, in its place. */
    val chaptersSheet = withChapters.copy(panel = PlayerPanel.Chapters, panelFrom = PlayerPanel.Menu)

    /** A file with three chapters, the second (unnamed) playing, opened from More: the sheet holds them whole. */
    val fewChapters =
        playing.copy(
            panel = PlayerPanel.Chapters,
            panelFrom = PlayerPanel.Menu,
            chapters =
                ChaptersUi(
                    chapterRowsOf(
                        listOf(
                            Chapter(0, "Previously on Severance"),
                            Chapter(MINUTE + 35 * SECOND),
                            Chapter(46 * MINUTE + 50 * SECOND, "End Credits"),
                        )
                    ),
                    PLAYING_OF_FEW,
                ),
        )

    /**
     * A file with fourteen chapters, one unnamed and one named at length, the eighth playing: more than the sheet holds
     * in landscape, so it scrolls, opened with that one in the middle.
     */
    val manyChapters =
        playing.copy(
            panel = PlayerPanel.Chapters,
            panelFrom = PlayerPanel.Menu,
            chapters =
                ChaptersUi(
                    chapterRowsOf(
                        listOf(
                            Chapter(0, "Previously on Severance"),
                            Chapter(MINUTE + 35 * SECOND, "Opening Titles"),
                            Chapter(3 * MINUTE + 20 * SECOND, "Morning at Lumon"),
                            Chapter(5 * MINUTE + 48 * SECOND),
                            Chapter(8 * MINUTE + 12 * SECOND, "The Perpetuity Wing"),
                            Chapter(11 * MINUTE + 5 * SECOND, "Mr. Milchick Reads the Compliance Handbook Aloud"),
                            Chapter(14 * MINUTE + 30 * SECOND, "Waffle Party Rumours"),
                            Chapter(17 * MINUTE + 4 * SECOND, "The Break Room"),
                            Chapter(20 * MINUTE + 41 * SECOND, "Helly's Choice"),
                            Chapter(24 * MINUTE + 18 * SECOND, "Outie Dinner"),
                            Chapter(28 * MINUTE + 55 * SECOND, "The Goat Room"),
                            Chapter(33 * MINUTE + 12 * SECOND, "Cold Harbor"),
                            Chapter(41 * MINUTE + 30 * SECOND, "Woe's Hollow"),
                            Chapter(46 * MINUTE + 50 * SECOND, "End Credits"),
                        )
                    ),
                    PLAYING_OF_MANY,
                ),
        )
    val bufferingWithControls = playing.copy(playback = PlaybackUi.Buffering(BUFFER))
    val tracksPanel = playing.copy(panel = PlayerPanel.Subtitles)

    /** Subtitles & Audio opened from Audio, with night mode and dialogue boost both on. */
    val soundOn = playing.copy(panel = PlayerPanel.Audio, sound = SoundUi(nightMode = true, dialogueBoost = true))

    /** The sound goes to a receiver as it is: neither switch can act, and the sheet says why. */
    val soundPassedThrough = soundOn.copy(sound = SoundUi(nightMode = true, passedThrough = true))

    /** The profile build's listening test, offered and on, under night mode and dialogue boost. */
    val soundListeningTest = soundOn.copy(sound = SoundUi(listeningTest = LISTENING_TEST))

    val episodesPanel =
        playing.copy(
            panel = PlayerPanel.Episodes,
            episodes =
                EpisodesUi(
                    persistentListOf(1, 2),
                    season = 2,
                    rows =
                        persistentListOf(
                            episode(1, "Hello, Ms. Cobel", EpisodeState.Watched, 1f, "49 min"),
                            episode(2, "Goodbye, Mrs. Selvig", EpisodeState.Watched, 1f, "49 min"),
                            episode(3, "Who Is Alive?", EpisodeState.Playing, PLAYED, "Playing · 31 min left"),
                            episode(4, "Woe’s Hollow", EpisodeState.Unwatched, 0f, "49 min"),
                            episode(5, "Trojan’s Horse", EpisodeState.Unwatched, 0f, "49 min"),
                        ),
                ),
        )

    private fun episode(number: Int, title: String, state: EpisodeState, fraction: Float, meta: String) =
        EpisodeRowUi(
            "tt11280740:2:$number",
            number,
            title,
            "https://img.example.net/sev-2-$number-still.jpg",
            state,
            fraction,
            meta,
        )

    val speed = playing.copy(panel = PlayerPanel.Speed, tuning = TuningUi(speed = FAST))
    val fit = playing.copy(panel = PlayerPanel.Fit, tuning = TuningUi(fit = PictureFit.Fit))
    val more = playing.copy(panel = PlayerPanel.Menu, tuning = TuningUi(subtitleDelayMs = SUBTITLE_DELAY))
    /** Opened from More, in its place, with the way back to it. */
    val sleep = playing.copy(panel = PlayerPanel.Sleep, panelFrom = PlayerPanel.Menu)

    /** Opened from the audio's list on Subtitles & Audio. */
    val audioDelay =
        playing.copy(
            panel = PlayerPanel.AudioDelay,
            panelFrom = PlayerPanel.Audio,
            tuning = TuningUi(audioDelayMs = AUDIO_DELAY),
        )
    val about = playing.copy(panel = PlayerPanel.About, panelFrom = PlayerPanel.Menu)

    val starting =
        playing.copy(
            playback = PlaybackUi.Starting(START),
            controlsVisible = false,
            starting =
                StartingUi(
                    what = "S2, E3 · Who Is Alive?",
                    logo = "https://img.example.net/severance-logo.png",
                    backdrop = "https://img.example.net/hero-severance.jpg",
                    release = ReleaseUi(badges, "RealDebrid"),
                ),
        )

    /** A film: no episode line, so the release stands where the episode would. */
    val startingFilm = starting.copy(starting = starting.starting?.copy(what = null))

    val resume =
        playing.copy(
            playback = PlaybackUi.Paused,
            controlsVisible = false,
            resume = ResumePrompt("Severance · S2, E3", "Who Is Alive?", "You stopped 18 minutes in.", "18:12"),
        )

    val buffering = playing.copy(playback = PlaybackUi.Buffering(BUFFER), controlsVisible = false)

    val failed =
        playing.copy(
            playback = PlaybackUi.Failed(FailureKind.LinkExpired),
            failure =
                FailureUi(
                    FailureKind.LinkExpired,
                    "RealDebrid says the link has expired. The next best release is ready.",
                    AlternativeUi(
                        ReleaseUi(badges, "RealDebrid"),
                        "Severance.S02E03.2160p.ATVP.WEB-DL.DV.HDR.DDP5.1.Atmos.H.265",
                        FileSize("14.2", "GB"),
                    ),
                    searching = false,
                    resumeAt = "18:12",
                ),
        )

    val dropped =
        playing.copy(
            playback = PlaybackUi.Failed(FailureKind.Network),
            failure =
                FailureUi(
                    FailureKind.Network,
                    "The connection dropped and Velvet could not get it back.",
                    null,
                    searching = false,
                    resumeAt = "18:12",
                ),
        )

    /** A release whose DTS:X sound can't play on this phone: the film plays on silent under the notice. */
    val noSound = playing.copy(soundNotice = SoundNoticeUi("This release's audio (DTS:X) can't play here."))

    val upNext =
        playing.copy(
            controlsVisible = false,
            upNext =
                UpNextUi("E4", "Woe’s Hollow", "https://img.example.net/sev-2-4-still.jpg", "49 min", true, COUNTDOWN),
        )

    val stillWatching =
        playing.copy(
            playback = PlaybackUi.Paused,
            controlsVisible = false,
            stillWatching = StillWatchingUi("Severance", "Attila", episodesInARow = 3),
        )

    val skipIntro = playing.copy(controlsVisible = false, skip = SkipUi(SkipKind.Intro, targetMs = MINUTE))

    val skipRecap = playing.copy(controlsVisible = false, skip = SkipUi(SkipKind.Recap, targetMs = MINUTE))

    /** The player stepped down by itself to keep playing: the notice, in Skip's pill. */
    val steppedDown =
        playing.copy(controlsVisible = false, stepDown = StepDownUi("1080p", sameHeight = false, offered = false))

    /** The step down offered: the pill that switches. */
    val stepDownOffer =
        playing.copy(controlsVisible = false, stepDown = StepDownUi("4K", sameHeight = true, offered = true))

    /** In the picture-in-picture window: the film and its subtitles, whatever else the state holds. */
    val pictureInPicture = playing.copy(controlsVisible = false, pip = true, skip = SkipUi(SkipKind.Intro, MINUTE))

    val locked = playing.copy(controlsVisible = false, lock = LockUi(locked = true, hintVisible = true))

    val brightness = playing.copy(controlsVisible = false, gesture = GestureUi.Level(LevelKind.Brightness, LEVEL))

    val jump = playing.copy(controlsVisible = false, gesture = GestureUi.Seek(ScreenSide.Right, JUMP))

    /** Stats for nerds over the film, every fact known: more than the card holds, so it scrolls. */
    val stats = playing.copy(controlsVisible = false, stats = StatsSamples.phoneStats)

    private const val BUFFER = 43
    private const val CURRENT_CHAPTER = 3
    private const val PLAYING_OF_FEW = 1
    private const val PLAYING_OF_MANY = 7
    private const val START = 62
    private const val PLAYED = .37f
    private const val FAST = 1.25f
    private const val SUBTITLE_DELAY = 120
    private const val AUDIO_DELAY = -40
    private const val COUNTDOWN = 8
    private const val LEVEL = 64
    private const val JUMP = 20
}
