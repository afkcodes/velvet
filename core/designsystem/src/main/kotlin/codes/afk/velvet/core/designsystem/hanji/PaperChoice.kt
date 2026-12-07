package codes.afk.velvet.core.designsystem.hanji

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.focus.FocusLook
import codes.afk.velvet.core.designsystem.focus.TvFocusProgress
import codes.afk.velvet.core.designsystem.motion.PressScale
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.theme.Paper
import codes.afk.velvet.core.designsystem.theme.VelvetColorScheme
import codes.afk.velvet.core.designsystem.theme.VelvetRadius
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

private val CardPadding = 10.dp
private val CardFoot = 12.dp
private val CardGap = 6.dp
private val TopGap = 4.dp
private val ChosenRing = 1.5.dp
private val Radio = 20.dp
private val RadioRing = 2.dp
private val RadioDot = 10.dp

/**
 * A paper to choose on the phone (Hanji's ChoiceCard, `.hj-choice`): a live preview of [paper] (a small Home drawn in
 * that paper with the current accent, its stage showing [picture] and its row [tiles]), its [title] and radio, and what
 * it is for ([detail]) in DM Mono. [chosen] takes the ink's ring and the accent's radio dot (the accent's ring means TV
 * focus, so chosen does not use it). A tap chooses it.
 */
@Composable
public fun PaperChoiceCard(
    paper: Paper,
    title: String,
    detail: String,
    chosen: Boolean,
    onChoose: () -> Unit,
    modifier: Modifier = Modifier,
    picture: Painter? = null,
    tiles: ImmutableList<Painter> = persistentListOf(),
) {
    val colors = VelvetTheme.colors
    PaperChoiceContent(
        paper,
        title,
        detail,
        chosen,
        PaperPreview.Phone,
        picture,
        tiles,
        modifier
            .pressable(onClick = onChoose, scale = PressScale.TILE, role = Role.RadioButton)
            .semantics { selected = chosen }
            .drawBehind { drawRoundRect(colors.surface2, cornerRadius = CornerRadius(VelvetRadius.md.toPx())) },
    )
}

/**
 * The same on TV, at the TV mock's size: OK chooses it. Settings has no picture to take a colour from, so focus is the
 * ring on a lighter surface: the card grows to 1.06, takes the accent's ring and a soft shadow.
 */
@Composable
public fun TvPaperChoiceCard(
    paper: Paper,
    title: String,
    detail: String,
    chosen: Boolean,
    onChoose: () -> Unit,
    modifier: Modifier = Modifier,
    picture: Painter? = null,
    tiles: ImmutableList<Painter> = persistentListOf(),
) {
    val colors = VelvetTheme.colors
    val progress = remember { TvFocusProgress() }
    TvFocusSurface(
        onClick = onChoose,
        look = plainLook(colors, colors.surface2, VelvetRadius.md),
        progress = progress,
        modifier = modifier.semantics { selected = chosen },
    ) {
        PaperChoiceContent(paper, title, detail, chosen, PaperPreview.Tv, picture, tiles)
    }
}

/** Focus where there is no picture: from [rest] to the lighter surface under the accent's ring, at [corner]. */
internal fun plainLook(colors: VelvetColorScheme, rest: Color, corner: Dp): FocusLook =
    FocusLook(
        rest = rest,
        restLine = Color.Transparent,
        plain = colors.focusSurface,
        ring = colors.accent,
        tint = null,
        corner = corner,
    )

@Composable
private fun PaperChoiceContent(
    paper: Paper,
    title: String,
    detail: String,
    chosen: Boolean,
    layout: PaperPreview,
    picture: Painter?,
    tiles: ImmutableList<Painter>,
    modifier: Modifier = Modifier,
) {
    val colors = VelvetTheme.colors
    val type = VelvetTheme.type
    val own = VelvetColorScheme.of(paper, colors.accentChoice)
    Column(
        modifier
            .drawBehind { drawEdge(if (chosen) colors.fg else colors.line, if (chosen) ChosenRing else HAIRLINE) }
            .padding(start = CardPadding, end = CardPadding, top = CardPadding, bottom = CardFoot),
        verticalArrangement = Arrangement.spacedBy(CardGap),
    ) {
        Spacer(Modifier.paperPreview(own, layout, picture, tiles))
        Row(
            Modifier.fillMaxWidth().padding(top = TopGap),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(title, style = type.choiceTitle, color = { colors.fg }, maxLines = 1)
            RadioMark(chosen)
        }
        BasicText(detail, style = type.choiceDetail, color = { colors.fgDim })
    }
}

/** The card's edge, inside it: a hairline, or the ink's 1.5 dp ring when chosen. */
private fun DrawScope.drawEdge(color: Color, width: Dp) {
    val half = width.toPx() / 2f
    drawRoundRect(
        color,
        topLeft = Offset(half, half),
        size = Size(size.width - 2 * half, size.height - 2 * half),
        cornerRadius = CornerRadius(VelvetRadius.md.toPx() - half),
        style = Stroke(width.toPx()),
    )
}

/** Hanji's radio (`.hj-radio`): a 2 dp ring in the quiet ink, the accent's ring and dot when chosen. */
@Composable
private fun RadioMark(chosen: Boolean) {
    val colors = VelvetTheme.colors
    Spacer(
        Modifier.size(Radio).drawBehind {
            val ring = RadioRing.toPx()
            drawCircle(
                if (chosen) colors.accent else colors.fgMute,
                radius = size.minDimension / 2f - ring / 2f,
                style = Stroke(ring),
            )
            if (chosen) drawCircle(colors.accent, radius = RadioDot.toPx() / 2f)
        }
    )
}
