package codes.afk.velvet.feature.player

import codes.afk.velvet.core.model.PictureFit
import codes.afk.velvet.core.playback.TrackId
import codes.afk.velvet.core.ui.sources.SourceFilter

/**
 * Records what the viewer did on the player, in order. [pip]: the device has a picture-in-picture window, so the top
 * row offers it.
 */
internal class RecordingActions(pip: Boolean = true) {
    val calls = mutableListOf<String>()

    private fun note(call: String) {
        calls += call
    }

    val actions =
        PlayerActions(
            controls =
                object : ControlsActions {
                    override fun onToggleControls() = note("toggleControls")

                    override fun onInteraction() = note("interaction")

                    override fun onOpenPanel(panel: PlayerPanel) = note("open(${panel.name})")

                    override fun onPanelBack() = note("panelBack")

                    override fun onClosePanel() = note("closePanel")

                    override fun onToggleStats() = note("stats")

                    override fun onLock() = note("lock")

                    override fun onUnlockPressed() = note("unlockPressed")

                    override fun onUnlockReleased() = note("unlockReleased")

                    override fun onPictureInPicture(on: Boolean) = note("pictureInPicture($on)")
                },
            transport =
                object : TransportActions {
                    override fun onTogglePlayPause() = note("togglePlayPause")

                    override fun onSeekBy(deltaMs: Long) = note("seekBy($deltaMs)")

                    override fun onScrubStart() = note("scrubStart")

                    override fun onScrubEnd(positionMs: Long) = note("scrubEnd($positionMs)")

                    override fun onScrubCancel() = note("scrubCancel")

                    override fun onResume() = note("resume")

                    override fun onStartOver() = note("startOver")

                    override fun onRetry() = note("retry")

                    override fun onSelectAudio(id: TrackId) = note("audio(${id.groupIndex}, ${id.trackIndex})")

                    override fun onSelectSubtitle(id: TrackId?) =
                        note("subtitle(${id?.let { "${it.groupIndex}, ${it.trackIndex}" }})")

                    override fun onChapter(jump: ChapterJump) =
                        note(
                            when (jump) {
                                is ChapterJump.To -> "chapter(${jump.index})"
                                ChapterJump.Next -> "nextChapter"
                                ChapterJump.Previous -> "previousChapter"
                            }
                        )

                    override fun onSourceFilter(filter: SourceFilter) = note("sourceFilter($filter)")

                    override fun onChooseSource(key: String) = note("source($key)")

                    override fun onSourcesTouched() = note("sourcesTouched")

                    override fun onAskSourcesAgain() = note("sourcesAgain")
                },
            moments =
                object : MomentActions {
                    override fun onPlayAlternative() = note("playAlternative")

                    override fun onPlayNext() = note("playNext")

                    override fun onWatchCredits() = note("watchCredits")

                    override fun onKeepWatching() = note("keepWatching")

                    override fun onStopWatching() = note("stopWatching")

                    override fun onKeepWatchingSilent() = note("keepWatchingSilent")

                    override fun onSkip() = note("skip")

                    override fun onStepDown() = note("stepDown")

                    override fun onPlayEpisode(videoId: String) = note("playEpisode($videoId)")

                    override fun onSelectSeason(season: Int) = note("season($season)")
                },
            tuning =
                object : TuningActions {
                    override fun onSetSpeed(speed: Float) = note("speed($speed)")

                    override fun onSetFit(fit: PictureFit) = note("fit(${fit.name})")

                    override fun onSetSleep(choice: SleepChoice) = note("sleep(${choice.name})")

                    override fun onNudgeAudioDelay(steps: Int) = note("audioDelay($steps)")

                    override fun onNudgeSubtitleDelay(steps: Int) = note("subtitleDelay($steps)")

                    override fun onSetNightMode(on: Boolean) = note("nightMode($on)")

                    override fun onSetDialogueBoost(on: Boolean) = note("dialogueBoost($on)")
                },
            gestures =
                object : GestureActions {
                    override fun onTap(side: ScreenSide) = note("tap(${side.name})")

                    override fun onDoubleTap(side: ScreenSide) = note("doubleTap(${side.name})")

                    override fun onLevelChange(kind: LevelKind, level: Float) = note("level(${kind.name})")
                },
            leave =
                object : LeaveActions {
                    override fun onChooseAnother() = note("another")

                    override fun onBack() = note("back")
                },
            window =
                if (pip) {
                    object : WindowActions {
                        override fun onPictureInPicture() = note("enterPictureInPicture")
                    }
                } else {
                    null
                },
        )
}
