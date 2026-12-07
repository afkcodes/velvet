package codes.afk.velvet.feature.player

import codes.afk.velvet.core.playback.PlaybackStatus
import codes.afk.velvet.core.playback.PlayerController
import codes.afk.velvet.core.playback.TrackId
import kotlinx.coroutines.flow.update

/**
 * The playback commands the viewer gives by touch or remote. A locked screen ignores them all. A track picked here is
 * the viewer's own pick, which [picks] remembers for the title; another release is the sources' to play.
 */
internal class TransportModel(
    private val controller: PlayerController,
    private val controls: ControlsModel,
    private val picks: PickMemory,
    sources: SourcesActions,
) : TransportActions, SourcesActions by sources, ScrubActions by ScrubModel(controller, controls) {
    private inline fun unlessLocked(action: () -> Unit) {
        if (!controls.locked) action()
    }

    override fun onTogglePlayPause() = unlessLocked {
        when (controller.state.value.status) {
            PlaybackStatus.Playing -> controller.pause()
            PlaybackStatus.Ended -> {
                controller.seekTo(0)
                controller.play()
            }
            else -> controller.play()
        }
        controls.local.update { it.answering(if (it.resume != null) StartAt.Resume else it.answered) }
    }

    override fun onSeekBy(deltaMs: Long) = unlessLocked {
        controls.touch()
        controller.seekBy(deltaMs)
    }

    override fun onResume() = unlessLocked {
        controls.local.update { it.answering(StartAt.Resume) }
        controller.play()
    }

    override fun onStartOver() = unlessLocked {
        controls.local.update { it.answering(StartAt.Beginning) }
        controller.seekTo(0)
        controller.play()
    }

    /** After an error that offers it: tries the same release again from where it stopped. */
    override fun onRetry() {
        controls.touch()
        controller.retry()
        controller.play()
    }

    override fun onSelectAudio(id: TrackId) {
        picks.audio(id)
        controller.selectAudioTrack(id)
        controls.onClosePanel()
    }

    override fun onSelectSubtitle(id: TrackId?) {
        picks.subtitles(id)
        controller.selectSubtitleTrack(id)
        controls.onClosePanel()
    }

    override fun onChapter(jump: ChapterJump) = unlessLocked {
        chapterStartFor(jump, controller.state.value.chapters, controller.currentPositionMs())?.let(controller::seekTo)
        if (jump is ChapterJump.To) controls.onClosePanel() else controls.touch()
    }
}

/**
 * The seek bar held and let go, by touch or remote: while it is held the controls stay; let go, it seeks where it was
 * held, or nowhere when the scrub was let go without one. A locked screen ignores them all.
 */
internal class ScrubModel(private val controller: PlayerController, private val controls: ControlsModel) :
    ScrubActions {
    override fun onScrubStart() {
        if (!controls.locked) controls.scrubbing(true)
    }

    override fun onScrubEnd(positionMs: Long) {
        if (controls.locked) return
        controller.seekTo(positionMs)
        controls.scrubbing(false)
    }

    override fun onScrubCancel() {
        if (!controls.locked) controls.scrubbing(false)
    }
}
