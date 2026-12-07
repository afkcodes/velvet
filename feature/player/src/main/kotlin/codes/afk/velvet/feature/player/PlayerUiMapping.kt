package codes.afk.velvet.feature.player

import codes.afk.velvet.core.model.SubtitleStyle
import codes.afk.velvet.core.playback.PlayerState
import codes.afk.velvet.core.ui.sources.SourcesUi
import kotlinx.collections.immutable.toImmutableList

/** Nothing has played yet and nothing is wrong or waiting for an answer: what is starting is what to show. */
private val PlaybackUi.isStarting: Boolean
    get() = this == PlaybackUi.Preparing || this is PlaybackUi.Starting

/**
 * Where playback is, as the screen shows it: the engine's own word, unless a placeholder clip was left for the next.
 */
private fun Local.playback(engine: PlayerState): PlaybackUi =
    when {
        noStream -> PlaybackUi.NoStream
        placeholder == PlaceholderStage.MovingOn -> PlaybackUi.Starting(percent = 0)
        placeholder == PlaceholderStage.NoneLeft -> PlaybackUi.Failed(FailureKind.OnlyPlaceholders)
        else -> engine.status.shownAt(linkStage).toUi(hasPlayed)
    }

/** Sound that can't play here is always said, unless playback failed or the viewer chose to watch on without it. */
private fun Local.soundNotice(engine: PlayerState, playback: PlaybackUi): SoundNoticeUi? =
    soundNoticeOf(engine.unplayableAudio).takeIf { playback !is PlaybackUi.Failed && !silentAccepted }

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
    val playback = local.playback(engine)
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
            sources = local.sources?.let { SourcesUi(local.headline?.title ?: title, it) },
            tuning = local.tuning,
            sound = SoundUi(local.tuning.nightMode, local.tuning.dialogueBoost, engine.audioPassthrough),
            lock = local.lock,
            gesture = local.gesture,
            skip = local.skip,
            stepDown = local.stepDown,
            placeholderNote = local.placeholderNote,
            chapters = local.chapters,
            nextEpisode = local.next,
            about = local.about,
            cast = local.cast,
            headline = local.headline,
            art = local.art,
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
