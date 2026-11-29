package codes.afk.velvet.feature.player

import codes.afk.velvet.core.model.SubtitleStyle
import codes.afk.velvet.core.playback.PlayerState
import kotlinx.collections.immutable.toImmutableList

/** Nothing has played yet and nothing is wrong or waiting for an answer: what is starting is what to show. */
private val PlaybackUi.isStarting: Boolean
    get() = this == PlaybackUi.Preparing || this is PlaybackUi.Starting

/** Sound that can't play here is always said, unless playback failed or the viewer chose to watch on without it. */
private fun Local.soundNotice(engine: PlayerState, playback: PlaybackUi): SoundNoticeUi? =
    soundNoticeOf(engine.unplayableAudio).takeIf { playback !is PlaybackUi.Failed && !silentAccepted }

/** The Audio panel's switches as the viewer set them, and whether they can act on the sound playing. */
private fun Local.sound(engine: PlayerState): SoundUi =
    SoundUi(tuning.nightMode, tuning.dialogueBoost, engine.audioPassthrough, tuning.listeningTest)

/**
 * The screen's state from what the models set ([local]), what the engine reports ([engine]) and how the viewer wants
 * subtitles to look ([subtitleStyle]). The stats are only computed while the overlay is on, so [stats] is null
 * otherwise.
 */
internal fun uiStateOf(
    title: String,
    local: Local,
    engine: PlayerState,
    stats: List<StatSection>?,
    subtitleStyle: SubtitleStyle = SubtitleStyle(),
): PlayerUiState {
    val playback =
        if (local.noStream) PlaybackUi.NoStream else engine.status.shownAt(local.linkStage).toUi(local.hasPlayed)
    return PlayerUiState(
            title = title,
            episode = local.episode,
            playback = playback,
            durationMs = engine.durationMs,
            controlsVisible = local.controlsVisible,
            panel = local.panel,
            panelFrom = local.panelFrom,
            stats = stats?.toImmutableList(),
            videoFrame = local.videoFrame,
            starting = local.starting.takeIf { !local.hasPlayed && local.resume == null && playback.isStarting },
            resume = local.resume,
            failure = local.failure.takeIf { playback is PlaybackUi.Failed },
            soundNotice = local.soundNotice(engine, playback),
            upNext = local.upNext,
            stillWatching = local.stillWatching,
            episodes = local.episodes.takeIf { local.panel == PlayerPanel.Episodes },
            tuning = local.tuning,
            sound = local.sound(engine),
            lock = local.lock,
            gesture = local.gesture,
            skip = local.skip,
            stepDown = local.stepDown,
            chapters = local.chapters,
            nextEpisode = local.next,
            about = local.about,
            headline = local.headline,
            subtitleStyle = subtitleStyle,
            videoAspect = engine.videoAspectRatio,
            pip = local.pip,
        )
        .withTracks(trackPickers(engine))
}

/** The track pickers and what their chips say. */
private fun PlayerUiState.withTracks(pickers: TrackPickers): PlayerUiState =
    copy(
        audioTracks = pickers.audio.toImmutableList(),
        subtitleTracks = pickers.subtitles.toImmutableList(),
        audioLabel = pickers.audioLabel,
        subtitleLabel = pickers.subtitleLabel,
        audioWord = pickers.audioWord,
        subtitleWord = pickers.subtitleWord,
    )
