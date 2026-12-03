package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import codes.afk.velvet.core.model.PickedSubtitles
import codes.afk.velvet.core.model.PlaybackRequest
import java.util.Locale

/**
 * Chooses tracks on the player: the defaults from the request's preferred languages (and the subtitles the viewer last
 * picked in the title), and the viewer's own picks. A viewer's pick stands for the rest of the media; defaults only
 * apply to a kind of track the viewer hasn't touched.
 */
@OptIn(UnstableApi::class)
internal class TrackSelection(private val player: ExoPlayer, private val locale: Locale = Locale.getDefault()) :
    TrackChoices {
    private var preferredAudioLanguages: List<String> = emptyList()
    private var preferredSubtitleLanguages: List<String> = emptyList()
    private var pickedSubtitles: PickedSubtitles? = null
    private var audioChosenByViewer = false
    private var subtitleChosenByViewer = false

    /** Starts afresh for new media. */
    fun reset(request: PlaybackRequest) {
        preferredAudioLanguages = request.preferredAudioLanguages
        preferredSubtitleLanguages = request.preferredSubtitleLanguages
        pickedSubtitles = request.pickedSubtitles
        audioChosenByViewer = false
        subtitleChosenByViewer = false
        update { clearOverrides().setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false) }
    }

    fun options(): TrackOptions = player.currentTracks.toOptions(locale)

    /** Applies the language defaults, deciding subtitles by the audio that will play. Idempotent. */
    fun applyDefaults(options: TrackOptions) {
        var audio = options.audio.firstOrNull { it.isSelected }
        if (!audioChosenByViewer) {
            val preferred = TrackDefaults.audio(options.audio, preferredAudioLanguages)
            if (preferred != null && preferred != audio?.id) {
                applyAudio(preferred)
                audio = options.audio.firstOrNull { it.id == preferred }
            }
        }
        if (!subtitleChosenByViewer) {
            val wanted =
                TrackDefaults.subtitle(
                    options.subtitles,
                    audio?.languageCode,
                    preferredSubtitleLanguages,
                    pickedSubtitles,
                )
            val shown = options.subtitles.firstOrNull { it.isSelected }?.id
            if (wanted != (shown?.let(SubtitleChoice::Track) ?: SubtitleChoice.Off)) applySubtitle(wanted)
        }
    }

    override fun selectAudioTrack(id: TrackId) {
        audioChosenByViewer = true
        applyAudio(id)
    }

    override fun selectSubtitleTrack(id: TrackId?) {
        subtitleChosenByViewer = true
        applySubtitle(id?.let(SubtitleChoice::Track) ?: SubtitleChoice.Off)
    }

    private fun applyAudio(id: TrackId) {
        val override = overrideFor(id) ?: return
        update { setOverrideForType(override) }
    }

    private fun applySubtitle(choice: SubtitleChoice) {
        when (choice) {
            SubtitleChoice.Off -> update { setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true) }
            is SubtitleChoice.Track -> {
                val override = overrideFor(choice.id) ?: return
                update { setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false).setOverrideForType(override) }
            }
        }
    }

    private fun overrideFor(id: TrackId): TrackSelectionOverride? {
        val group = player.currentTracks.groups.getOrNull(id.groupIndex) ?: return null
        return if (id.trackIndex in 0 until group.length) TrackSelectionOverride(group.mediaTrackGroup, id.trackIndex)
        else null
    }

    private fun update(change: TrackSelectionParameters.Builder.() -> TrackSelectionParameters.Builder) {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon().change().build()
    }
}
