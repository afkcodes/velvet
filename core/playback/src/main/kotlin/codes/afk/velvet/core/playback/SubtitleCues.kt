package codes.afk.velvet.core.playback

import android.graphics.Bitmap
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * A stretch of subtitle text with the emphasis the subtitle file gave it. [color] (ARGB) is the colour a file that
 * styles its own text (ASS/SSA) gave it; other files' colours are Velvet's to choose, so it is null for them.
 */
public data class StyledRun(
    val text: String,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val color: Int? = null,
)

/** One thing to draw as a subtitle: a block of text (SRT, WebVTT, TTML, ASS) or a picture (PGS, VobSub, DVB). */
public sealed interface SubtitleCue {
    /**
     * Text, in the order it reads. The screen lays it out in the viewer's subtitle style, unless its file styles its
     * own text ([own], ASS/SSA): then it keeps the file's look and place, and only the viewer's size scales it.
     */
    public data class Text(val runs: List<StyledRun>, val own: OwnLook? = null) : SubtitleCue

    /**
     * A picture the file positions itself. [left], [top], [width] and [height] are fractions (0 to 1) of the video
     * frame, not of the screen, which may show bars around it: see [SubtitleCues.videoAspectRatio].
     */
    public class Image(
        public val bitmap: Bitmap,
        public val left: Float,
        public val top: Float,
        public val width: Float,
        public val height: Float,
    ) : SubtitleCue
}

/** Which point of a cue stands where its file puts it: its start (left, top), its middle or its end. */
public enum class CueAnchor {
    Start,
    Middle,
    End,
}

/**
 * How a subtitle file that styles its own text (ASS/SSA) sets one cue: its [xAnchor] point stands [x] across the video
 * frame and its [yAnchor] point [y] down it (fractions, 0 to 1); its lines are aligned on [xAnchor]; its letters are
 * [textHeight] of the frame's height (null when the file does not say); [box] (ARGB) is the box the file draws behind
 * it, null for none.
 */
public data class OwnLook(
    val x: Float,
    val xAnchor: CueAnchor,
    val y: Float,
    val yAnchor: CueAnchor,
    val textHeight: Float?,
    val box: Int?,
)

/**
 * The subtitles to show right now. Empty when none is selected or nothing is said at this moment.
 *
 * @property videoAspectRatio width over height of the picture as displayed, or null until it is known; a screen needs
 *   it to find the video frame inside its own bounds when it draws [SubtitleCue.Image]s and [OwnLook]s.
 */
public data class SubtitleCues(val cues: List<SubtitleCue>, val videoAspectRatio: Float?) {
    public companion object {
        public val None: SubtitleCues = SubtitleCues(emptyList(), videoAspectRatio = null)
    }
}

/**
 * Follows the player's cues, whether the subtitles showing style their own text, and the shape of its picture. Runs on
 * the main thread, where the player's events arrive.
 */
@OptIn(UnstableApi::class)
internal class CueTracker : Player.Listener {
    private val mutableState = MutableStateFlow(SubtitleCues.None)
    private var styled = false

    val state: StateFlow<SubtitleCues>
        get() = mutableState

    override fun onCues(cueGroup: CueGroup) {
        mutableState.value = mutableState.value.copy(cues = SubtitleCueMapping.map(cueGroup.cues, styled))
    }

    override fun onTracksChanged(tracks: Tracks) {
        styled = tracks.showsStyledText()
    }

    override fun onVideoSizeChanged(videoSize: VideoSize) {
        mutableState.value = mutableState.value.copy(videoAspectRatio = videoSize.displayAspect())
    }

    /** Forgets the cues and the picture of the last media. */
    fun reset() {
        mutableState.value = SubtitleCues.None
        styled = false
    }
}

/** Whether the subtitle track showing is one that styles and places its own text: ASS/SSA. */
@OptIn(UnstableApi::class)
internal fun Tracks.showsStyledText(): Boolean = groups.any { group ->
    group.type == C.TRACK_TYPE_TEXT &&
        (0 until group.length).any { index ->
            group.isTrackSelected(index) &&
                TrackLabeler.originalMimeType(group.getTrackFormat(index)) == MimeTypes.TEXT_SSA
        }
}
