package codes.afk.velvet.core.designsystem.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import kotlin.math.roundToInt

// `.topbar`: its 44 dp circles 4 dp under the status bar (the mock's 38 under its 34 dp bar) and 16 dp in. A circle
// answers in 48 dp, so the bar's padding is the mock's less the 2 dp it adds each side: the drawing is where it was.
private val TopBarCircle = 44.dp
private val TopBarBleed = (MinimumTouchTarget - TopBarCircle) / 2
private val TopBarTop = 4.dp - TopBarBleed
private val TopBarSide = 16.dp - TopBarBleed

/**
 * The top row of a page opened over another (`.topbar`): Back, a circle of frost over [backdrop] at the left, and what
 * [end] puts at the right. [backLabel] is what a screen reader calls Back. It stays where it is while the page scrolls
 * under it, so [backdrop] is the page.
 */
@Composable
public fun PageTopBar(
    backLabel: String,
    onBack: () -> Unit,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    end: @Composable () -> Unit = {},
) {
    Row(
        modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(top = TopBarTop, start = TopBarSide, end = TopBarSide),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassCircleButton(VelvetGlyph.ChevronLeft, backLabel, onBack, backdrop, diameter = TopBarCircle)
        end()
    }
}

// `.empty`: 28 dp from the sides, its middle 8 % of its height above the page's; the title 18 dp under the badge, the
// words 8 under the title, the way on 22 under the words.
private val MessageSide = 28.dp
private const val MESSAGE_RAISE = .58f
private val TitleTop = 18.dp
private val BodyTop = 8.dp
/** 22 dp to the pill; a [GlassPillButton] is laid out a dp taller than it draws, each way. */
private val ActionTop = 21.dp

/**
 * A page that has one thing to say (`.empty`): a [GlassBadge] of [icon], the [title], one calm sentence ([body]) and
 * the one way on ([action], a [GlassPillButton]), centred a little above the page's middle. Put it in a box as big as
 * the page; [backdrop] is what its glass reads.
 */
@Composable
public fun EmptyState(
    icon: VelvetGlyph,
    title: String,
    body: String,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    val typography = VelvetTheme.typography
    Column(
        modifier
            .layout { measurable, constraints ->
                val side = MessageSide.roundToPx()
                val inner = constraints.copy(minWidth = 0, minHeight = 0, maxWidth = constraints.maxWidth - side * 2)
                val message = measurable.measure(inner)
                val height = constraints.maxHeight
                layout(constraints.maxWidth, height) {
                    message.place(side, (height / 2f - message.height * MESSAGE_RAISE).roundToInt())
                }
            }
            .fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        GlassBadge(icon, backdrop)
        BasicText(
            title,
            Modifier.padding(top = TitleTop),
            style = typography.messageTitle.copy(textAlign = TextAlign.Center),
        )
        BasicText(body, Modifier.padding(top = BodyTop), style = typography.lead.copy(textAlign = TextAlign.Center))
        if (action != null) {
            Column(Modifier.padding(top = ActionTop)) { action() }
        }
    }
}

/** `.sk`: a still block where something will land; radius 6 unless its [shape] says otherwise. */
private val BlockShape = RoundedCornerShape(6.dp)

/**
 * A still block of [VelvetColors.placeholder] where something will land (`.sk`). It never moves: what arrives fades in
 * over it (`Arrives`), as Uta's data does. Size it with [modifier].
 */
@Composable
public fun Placeholder(modifier: Modifier = Modifier, shape: Shape = BlockShape) {
    Spacer(modifier.clearAndSetSemantics {}.background(VelvetColors.placeholder, shape))
}
