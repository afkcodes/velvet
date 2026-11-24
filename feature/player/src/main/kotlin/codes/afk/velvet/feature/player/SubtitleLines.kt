package codes.afk.velvet.feature.player

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import codes.afk.velvet.core.playback.CueAnchor
import codes.afk.velvet.core.playback.OwnLook
import codes.afk.velvet.core.playback.StyledRun
import codes.afk.velvet.core.playback.SubtitleCue
import codes.afk.velvet.core.ui.FileLook
import codes.afk.velvet.core.ui.SubtitleLine
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * The text cues of [cues] as the subtitle renderer draws them: each in the viewer's style, or, from a file that styles
 * its own (ASS/SSA), with the file's colours and look. The file's cues that stand at the very same place (two speakers
 * at the foot) are one block, a line each, as ASS stacks them; pictures are drawn apart.
 */
internal fun subtitleLinesOf(cues: List<SubtitleCue>): ImmutableList<SubtitleLine> {
    val texts = cues.filterIsInstance<SubtitleCue.Text>()
    val viewer = texts.filter { it.own == null }.map { SubtitleLine(annotated(it.runs)) }
    val own =
        texts
            .mapNotNull { cue -> cue.own?.let { it to cue.runs } }
            .groupBy({ it.first }, { it.second })
            .map { (look, blocks) -> SubtitleLine(annotated(joined(blocks)), fileLookOf(look)) }
    return (viewer + own).toImmutableList()
}

/** Blocks at one place, one under the other. */
private fun joined(blocks: List<List<StyledRun>>): List<StyledRun> = blocks.flatMapIndexed { index, runs ->
    if (index == 0) runs else listOf(StyledRun("\n")) + runs
}

private fun annotated(runs: List<StyledRun>): AnnotatedString = buildAnnotatedString {
    runs.forEach { run ->
        val span =
            SpanStyle(
                color = run.color?.let(::Color) ?: Color.Unspecified,
                fontWeight = if (run.bold) FontWeight.Bold else null,
                fontStyle = if (run.italic) FontStyle.Italic else null,
            )
        withStyle(span) { append(run.text) }
    }
}

private fun fileLookOf(look: OwnLook): FileLook =
    FileLook(
        x = look.x,
        xAnchor = look.xAnchor.share,
        y = look.y,
        yAnchor = look.yAnchor.share,
        textHeight = look.textHeight,
        box = look.box?.let(::Color),
    )

/** How far along its extent an anchor is: its start, middle or end. */
private val CueAnchor.share: Float
    get() =
        when (this) {
            CueAnchor.Start -> 0f
            CueAnchor.Middle -> HALF
            CueAnchor.End -> 1f
        }

private const val HALF = .5f
