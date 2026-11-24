package codes.afk.velvet.feature.player

import codes.afk.velvet.core.playback.CueAnchor
import codes.afk.velvet.core.playback.OwnLook
import codes.afk.velvet.core.playback.StyledRun
import codes.afk.velvet.core.playback.SubtitleCue

/** Cues as an ASS file sets them: a sign at the top left in its own yellow, and two speakers at the foot. */
internal object AssSamples {
    private val foot = OwnLook(.5f, CueAnchor.Middle, .95f, CueAnchor.End, textHeight = .06f, box = null)

    val cues: Array<SubtitleCue> =
        arrayOf(
            SubtitleCue.Text(
                listOf(StyledRun("MACRODATA REFINEMENT", bold = true, color = 0xFFF3D84A.toInt())),
                own =
                    OwnLook(.06f, CueAnchor.Start, .08f, CueAnchor.Start, textHeight = .05f, box = 0x99000000.toInt()),
            ),
            SubtitleCue.Text(listOf(StyledRun("Who's there?")), own = foot),
            SubtitleCue.Text(listOf(StyledRun("It's me, "), StyledRun("Helly", italic = true)), own = foot),
        )
}
