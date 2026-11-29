package codes.afk.velvet.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.model.SubtitleEdge
import codes.afk.velvet.core.model.SubtitleStyle
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

// The viewer's lines: 48 dp in from each side, 4 dp apart.
private val SideMargin = 48.dp
private val LineGap = 4.dp

private val NoClearance: () -> Dp = { 0.dp }

/**
 * Velvet's one way to draw subtitle text, the player's and the subtitle style page's preview alike, so the preview
 * shows exactly what the film will.
 *
 * Lines without a look of their own are drawn in [style]: its size (on [formFactor]'s base, [subtitleBaseSize]), colour
 * and edge, centred at the foot, resting at its height, and never lower than [clearance] above the foot (read while
 * laying out, so the controls can lift them on a spring without recomposing anything). Lines a file styles itself
 * (ASS/SSA, [SubtitleLine.look]) keep their colours, box and place in the video's frame ([frameAspect], the picture
 * shown whole and centred), and only the viewer's size scales them.
 *
 * [scale] draws the viewer's lines smaller or larger as a whole, letters, edge and room alike: the preview's small
 * frame, and the picture-in-picture window.
 *
 * With a [beside] panel over the end (the player's menus in landscape) the viewer's lines keep to the rest of the
 * picture: they are laid out twice, as the whole picture holds them and as the picture beside the panel at rest does,
 * never at a width between, so no word moves from line to line; as the panel slides the one crossfades into the other,
 * both centred in what shows beside it (read while placing and drawing: nothing recomposes for the slide). A file's own
 * lines keep the place the file gives them.
 */
@Composable
public fun Subtitles(
    lines: ImmutableList<SubtitleLine>,
    style: SubtitleStyle,
    formFactor: FormFactor,
    modifier: Modifier = Modifier,
    scale: Float = 1f,
    clearance: () -> Dp = NoClearance,
    frameAspect: Float? = null,
    beside: PanelAtEnd? = null,
) {
    if (lines.isEmpty()) return
    val viewer = remember(lines) { lines.filter { it.look == null }.toImmutableList() }
    val own = remember(lines) { lines.filter { it.look != null }.toImmutableList() }
    val type = subtitleType(style, formFactor, scale)
    Box(modifier.fillMaxSize().testTag("subtitles")) {
        ViewerLines(viewer, style, type, scale, clearance, beside)
        FileLines(own, style, type, frameAspect, clearance)
    }
}

/** The words in the viewer's size and colour, on the player's typeface. */
@Composable
private fun subtitleType(style: SubtitleStyle, formFactor: FormFactor, scale: Float): TextStyle {
    val base = VelvetTheme.typography.player.cue
    return remember(base, style.size, style.color, formFactor, scale) {
        base.copy(
            fontSize = subtitleBaseSize(formFactor) * style.size.scale * scale,
            color = style.color.ink,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun BoxScope.ViewerLines(
    lines: ImmutableList<SubtitleLine>,
    style: SubtitleStyle,
    type: TextStyle,
    scale: Float,
    clearance: () -> Dp,
    panel: PanelAtEnd?,
) {
    if (lines.isEmpty()) return
    val edges = rememberEdges(type, scale)
    val block: @Composable (Settled, Modifier) -> Unit = { settled, modifier ->
        Column(
            Modifier.align(Alignment.BottomCenter)
                .settledBeside(panel, settled)
                .fillMaxWidth()
                .padding(horizontal = SideMargin * scale)
                .offset {
                    val resting = style.height.restingBottom * scale
                    IntOffset(0, -max(resting.roundToPx(), clearance().roundToPx()))
                }
                .then(modifier),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(LineGap * scale),
        ) {
            lines.forEach { line -> EdgedText(line.text, type, style.edge, style.boxColor, edges) }
        }
    }
    // With a panel there, the layout beside it is the one read out; the whole one stays for the slide back.
    val panelThere = panel != null && panel.restPx > 0f
    block(Settled.Whole, if (panelThere) Modifier.clearAndSetSemantics {}.testTag(WHOLE) else Modifier.testTag(WHOLE))
    if (panelThere) block(Settled.Beside, Modifier.testTag(BESIDE))
}

/** The two settled layouts' names, for a test to tell them apart. */
private const val WHOLE = "subtitles:whole"
private const val BESIDE = "subtitles:beside"

/**
 * The lines a file styles itself, each where the file puts it in the video's frame: the frame's size decides how big
 * the file's letters are, so they are measured within it.
 */
@Composable
private fun FileLines(
    lines: ImmutableList<SubtitleLine>,
    style: SubtitleStyle,
    type: TextStyle,
    frameAspect: Float?,
    clearance: () -> Dp,
) {
    if (lines.isEmpty()) return
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val frame = videoFrame(IntSize(constraints.maxWidth, constraints.maxHeight), frameAspect)
        val density = LocalDensity.current
        Layout(
            content = {
                lines.forEach { line ->
                    val look = checkNotNull(line.look)
                    FileLine(line.text, fileType(look, type, style, frame.height, density), look)
                }
            }
        ) { measurables, constraints ->
            val placeables = measurables.mapIndexed { index, measurable ->
                val room = fileLineWidth(checkNotNull(lines[index].look), frame.width).roundToInt()
                measurable.measure(Constraints(maxWidth = room.coerceAtLeast(1)))
            }
            layout(constraints.maxWidth, constraints.maxHeight) {
                val floor = constraints.maxHeight - clearance().toPx()
                placeables.forEachIndexed { index, placeable ->
                    val look = checkNotNull(lines[index].look)
                    placeable.place(placeFileLine(look, IntSize(placeable.width, placeable.height), frame, floor))
                }
            }
        }
    }
}

/** A file's own size (its letters a share of the frame's height) under the viewer's, else the viewer's own. */
private fun fileType(look: FileLook, type: TextStyle, style: SubtitleStyle, frameHeight: Float, density: Density) =
    type.copy(
        fontSize =
            look.textHeight?.let { with(density) { (it * frameHeight * style.size.againstDefault).toSp() } }
                ?: type.fontSize,
        color = VelvetColors.subtitleWhite,
        textAlign =
            when {
                look.xAnchor <= 0f -> TextAlign.Left
                look.xAnchor >= 1f -> TextAlign.Right
                else -> TextAlign.Center
            },
    )

/** A file's line: in its box when it draws one, else with a dark line around its letters, as ASS draws by default. */
@Composable
private fun FileLine(text: AnnotatedString, type: TextStyle, look: FileLook) {
    val edges = rememberEdges(type, scale = 1f)
    val box = look.box
    EdgedText(text, type, if (box != null) SubtitleEdge.Box else SubtitleEdge.Outline, box ?: Color.Transparent, edges)
}
